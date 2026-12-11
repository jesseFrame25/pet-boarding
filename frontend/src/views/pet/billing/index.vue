<template>
  <PetShell title="结算台" description="登记线下实收、押金和退款，按日回查流水。" :loading="loading">
    <section class="pet-panel">
      <div class="pet-toolbar"><el-segmented v-model="tab" :options="[{label:'订单账单',value:'orders'},{label:'收退款流水',value:'ledger'}]" />
        <el-date-picker v-if="tab==='ledger'" v-model="day" type="date" :clearable="false" value-format="YYYY-MM-DD" @change="loadLedger" />
        <el-input v-else v-model="search" clearable class="pet-filter" placeholder="搜索宠物或单号" /></div>
      <PetTable v-if="tab==='orders'" :rows="orders" :columns="columns">
        <template #actions="{row}"><el-button link type="primary" @click="view(row.id)">{{ yes(row.settled)?'查看凭据':'查看账单' }}</el-button></template>
      </PetTable>
      <PetTable v-else :rows="ledger" :columns="ledgerColumns">
        <template #actions="{row}"><el-button link type="primary" @click="view(row.reference_id)">关联账单</el-button></template>
      </PetTable>
    </section>
    <el-drawer v-model="drawer" title="账单明细" size="min(760px, 96vw)" append-to-body>
      <div v-if="bill" class="bill">
        <div class="bill-title"><div><h2>{{ bill.receipt ? '结算凭据' : '待核对账单' }}</h2><p class="pet-code">{{ reference }}</p></div>
          <div><span class="pet-soft">{{ bill.receipt?'结算总额':'应收合计' }}</span><strong>{{ money(total) }}</strong></div></div>
        <el-descriptions border :column="2">
          <el-descriptions-item v-if="bill.boarding" label="寄养费">{{ money(bill.room) }} · {{ bill.nights }} 晚</el-descriptions-item>
          <el-descriptions-item label="已完成服务">{{ money(bill.servicesAmount) }}</el-descriptions-item>
          <el-descriptions-item label="押金实收">{{ money(bill.deposit) }}</el-descriptions-item>
          <el-descriptions-item label="收款登记">{{ money(bill.payments) }}</el-descriptions-item>
          <el-descriptions-item label="已退款">{{ money(bill.refunds) }}</el-descriptions-item>
          <el-descriptions-item label="净实收">{{ money(bill.netPaid) }}</el-descriptions-item>
          <el-descriptions-item v-if="bill.receipt" label="结算单号"><span class="pet-code">{{ bill.receipt.id }}</span></el-descriptions-item>
          <el-descriptions-item v-if="bill.receipt" label="结算日期">{{ datetime(bill.receipt.closed_at) }}</el-descriptions-item>
          <el-descriptions-item v-if="bill.receipt" label="优惠">{{ money(bill.discount) }}</el-descriptions-item>
        </el-descriptions>
        <div class="bill-actions">
          <el-button v-if="!bill.receipt && bill.boarding && ['BOOKED','CHECKED_IN'].includes(bill.order.status)" @click="open('deposit')">登记押金</el-button>
          <el-button v-if="!bill.receipt" type="primary" :disabled="!bill.canClose" @click="open('settle')">办理结算</el-button>
          <el-button v-if="bill.receipt && bill.boarding && bill.order.status==='CHECKED_IN'" type="primary" @click="open('checkout')">办理离店交接</el-button>
          <el-button v-if="bill.receipt && allowed('manage')" @click="open('correction')">更正流水</el-button>
        </div>
        <el-alert v-if="!bill.receipt&&!bill.canClose" type="info" title="入住或完成所有服务后，即可办理结算。" :closable="false" />
        <h3>关联服务</h3>
        <PetTable :rows="bill.services" :columns="[{key:'name',label:'项目'},{key:'price',label:'单价',format:money},{key:'status',label:'状态',status:labels}]" />
        <h3>收退款流水</h3><PetTable :rows="bill.ledger" :columns="ledgerColumns.filter(column => column.key!=='reference_id')" />
      </div>
    </el-drawer>
    <PetForm v-model="dialog" :title="form.title" :fields="form.fields" :defaults="form.defaults" :save="form.save" @saved="saved">
      <template #default="{model}">
        <div v-if="form.mode==='settle' && bill" class="bill-preview">
          <span>{{ balance(model.discount) < 0 ? '本次应退' : '本次应补' }}</span><strong>{{ money(Math.abs(balance(model.discount))) }}</strong>
          <el-button link type="primary" @click="model.amount=Math.abs(balance(model.discount))">填入金额</el-button>
        </div>
        <p v-if="form.mode==='settle'" class="pet-soft">可分次登记，余额为零后生成结算凭据。</p>
      </template>
    </PetForm>
  </PetShell>
</template>

<script setup>
import { computed, onMounted, ref, shallowRef, watch } from 'vue'
import { useRoute } from 'vue-router'
import PetShell from '../PetShell.vue'
import PetForm from '../PetForm.vue'
import PetTable from '../PetTable.vue'
import { allowed, api, datetime, feedback, labels, methods, money, options, today, yes } from '../pet'
const route=useRoute()
const tab=ref(route.query.tab==='ledger'?'ledger':'orders'),day=ref(today()),search=ref('')
const stays=ref([]),services=ref([]),ledger=ref([]),bill=ref(null),reference=ref('')
const drawer=ref(false),dialog=ref(false),form=shallowRef({}),loading=ref(false)
const orders=computed(()=>[...stays.value.map(r=>({...r,kind:'寄养'})),...services.value.filter(r=>!r.stay_id).map(r=>({...r,kind:'洗护'}))]
  .filter(r=>[r.id,r.pet_name,r.kind].join(' ').includes(search.value.trim())))
const total=computed(()=>Number(bill.value?.receipt?.total ?? (Number(bill.value?.gross || 0)-Number(bill.value?.discount || 0))))
const columns=[{key:'pet_name',label:'宠物'},{key:'kind',label:'类型',width:70},{key:'id',label:'业务单号',code:true,width:220},
  {key:'status',label:'状态',status:labels},{key:'settled',label:'结算情况',format:value=>yes(value)?'已结清':'待结算'}]
const ledgerColumns=[{key:'created_at',label:'登记时间',format:datetime,width:135},{key:'kind',label:'类型',status:labels},
  {key:'amount',label:'金额',format:money},{key:'method',label:'方式',format:value=>labels[value]},
  {key:'reference_id',label:'关联单号',width:200,code:true},{key:'operator',label:'经办人'}]
function balance(discount){return Math.round((Number(bill.value.gross)-Number(discount||0)-Number(bill.value.netPaid))*100)/100}
const field=(key,label,type='text',required=false,options=[])=>({key,label,type,required,options})
async function view(id){ bill.value=await api('/billing/'+id);reference.value=id;drawer.value=true }
function open(mode) {
  const referenceId=reference.value
  const method=field('method','收退款方式','select',true,methods)
  const amount=field('amount','实际登记金额','number',true)
  const note=field('note','备注','textarea')
  const specs = {
    deposit:['登记押金',[amount,method,note],{method:'WECHAT'},'/billing/'+referenceId+'/deposit'],
    settle:['结算订单',[field('discount','优惠金额','number'),amount,method,note],{method:'WECHAT',discount:Number(bill.value.discount),amount:Math.abs(balance(bill.value.discount))},'/billing/'+referenceId+'/settle'],
    checkout:['确认接宠交接',[field('pickup_contact','接宠人','text',true),field('handoff','随身物品、照护与异常交接','textarea')],{},'/stays/'+referenceId+'/check-out'],
    correction:['登记账目更正',[field('kind','更正方向','select',true,options({ADJUST_IN:'补记收入',ADJUST_OUT:'退回款项'})),amount,method,{...note,label:'更正原因',required:true}],{method:'WECHAT'},'/billing/'+referenceId+'/correction']
  }
  const [title,fields,defaults,path]=specs[mode]
  form.value={title,fields,defaults,mode,save:data=>api(path,'post',data)}
  dialog.value=true
}
async function loadLedger(){ledger.value=await api('/ledger','get',{date:day.value})}
async function load() {
  loading.value=true
  try { [stays.value,services.value]=await Promise.all([api('/stays'),api('/services')]);if(tab.value==='ledger')await loadLedger() }
  finally {loading.value=false}
}
async function saved(){feedback();await Promise.all([load(),view(reference.value)])}
watch(tab,value=>{if(value==='ledger')loadLedger()})
onMounted(async()=>{await load();if(route.query.id) await view(route.query.id)})
</script>
<style scoped>
.bill-title{display:flex;justify-content:space-between;align-items:center;gap:12px;background:var(--brand-tint);color:var(--brand-ink);padding:16px;border-radius:13px;margin-bottom:14px}
.bill-title h2{margin:0;font-size:22px}.bill-title p{margin:6px 0 0}.bill-title strong{display:block;font-size:25px}
.bill-actions{display:flex;flex-wrap:wrap;gap:8px;margin:14px 0}.bill-actions .el-button{margin-left:0}.bill-preview{display:flex;align-items:center;gap:10px;background:var(--brand-tint);padding:12px;border-radius:10px}
</style>
