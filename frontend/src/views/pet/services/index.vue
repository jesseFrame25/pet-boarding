<template>
  <PetShell title="洗护服务" description="安排洗澡、修毛和美容，记录执行过程和服务结果。" :loading="loading">
    <template #action><el-button v-if="desk" type="primary" @click="open()">新建洗护单</el-button></template>
    <section class="pet-panel">
      <div class="pet-toolbar"><h2>服务订单</h2><el-input v-model="search" clearable class="pet-filter" placeholder="搜索宠物或服务项目" /></div>
      <PetTable :rows="visible" :columns="columns" :action-width="225">
        <template #actions="{row}">
          <el-button v-if="desk && row.status==='PENDING'" link @click="open(row,'assign')">分派</el-button>
          <el-button v-if="row.status==='PENDING' && row.assignee" link type="primary" @click="quick(row,'start')">开始</el-button>
          <el-button v-if="row.status==='IN_PROGRESS'" link type="primary" @click="open(row,'complete')">完成</el-button>
          <el-button v-if="desk && ['PENDING','IN_PROGRESS'].includes(row.status)" link type="danger" @click="open(row,'cancel')">取消</el-button>
          <el-button link @click="details=row; showDetails=true">查看</el-button>
          <el-button v-if="desk" link @click="go(router,'billing',{id:row.stay_id || row.id})">账单</el-button>
        </template>
      </PetTable>
    </section>
    <PetForm v-model="dialog" :title="form.title" :fields="form.fields" :defaults="form.defaults" :save="form.save" @saved="saved">
      <template #default="{model}">
        <p v-if="!form.existing && selected(model)" class="pet-soft">标准价 {{ money(selected(model).price) }} · 约 {{ selected(model).minutes }} 分钟</p>
      </template>
    </PetForm>
    <el-dialog v-model="showDetails" title="洗护记录" width="min(530px, 93vw)">
      <el-descriptions v-if="details" :column="1" border>
        <el-descriptions-item label="项目">{{ details.name }} · {{ details.pet_name }}</el-descriptions-item>
        <el-descriptions-item label="服务单号"><span class="pet-code">{{ details.id }}</span></el-descriptions-item>
        <el-descriptions-item label="照护注意">{{ [details.allergies,details.temperament,details.instructions].filter(Boolean).join(' · ') || '—' }}</el-descriptions-item>
        <el-descriptions-item label="服务记录">{{ details.note || '—' }}</el-descriptions-item>
        <el-descriptions-item v-if="details.photo" label="照片"><el-image :src="imageUrl(details.photo)" fit="cover" :preview-src-list="[imageUrl(details.photo)]" style="width:112px;height:80px" /></el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </PetShell>
</template>
<script setup>
import { computed, onMounted, ref, shallowRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import PetShell from '../PetShell.vue'
import PetForm from '../PetForm.vue'
import PetTable from '../PetTable.vue'
import { accepts, allowed, api, choices, feedback, go, imageUrl, money, yes } from '../pet'
const router=useRouter(), route=useRoute()
const desk=allowed('desk')
const rows=ref([]), pets=ref([]), catalog=ref([]), workers=ref([]), stays=ref([])
const loading=ref(false), search=ref(''), dialog=ref(false), form=shallowRef({})
const showDetails=ref(false), details=ref(null)
const statuses={PENDING:'待服务',IN_PROGRESS:'服务中',DONE:'已完成',CANCELLED:'已取消'}
const visible=computed(()=>rows.value.filter(row=>[row.pet_name,row.name,row.id].join(' ').includes(search.value.trim())))
const columns=[{key:'pet_name',label:'宠物',width:85},{key:'name',label:'服务项目'},{key:'price',label:'单价',format:money},
  {key:'assignee_name',label:'经办店员'},{key:'status',label:'状态',status:statuses},
  {key:'stay_id',label:'结算方式',format:value=>value?'寄养挂单':'独立结算'},{key:'id',label:'服务单号',width:200,code:true}]
const field=(key,label,type='text',required=false,options=[])=>({key,label,type,required,options})
const selected=model=>catalog.value.find(item=>item.id===model.catalog_id)
function open(row,action) {
  const assignee=field('assignee','执行店员','select',false,choices(workers.value,'nick_name','user_id'))
  if (!row) {
    const stay=stays.value.find(item=>item.id===route.query.stay)
    form.value={title:'新建洗护服务单',defaults:{pet_id:stay?.pet_id,stay_id:stay?.id},fields:[
      field('pet_id','宠物','select',true,choices(pets.value.filter(x=>yes(x.member_active)).map(x=>({...x,name:x.name+' · '+x.member_name})))),
      field('catalog_id','服务项目','select',true,model=>choices(catalog.value.filter(x=>yes(x.active)&&accepts(x.category,pets.value.find(p=>p.id===model.pet_id)?.category)))),
      {...field('stay_id','关联寄养（可选）','select',false,model=>choices(stays.value.filter(x=>x.pet_id===model.pet_id&&x.status==='CHECKED_IN'&&!yes(x.settled)).map(x=>({...x,name:x.pet_name+' · '+x.cage_code})))),wide:true},
      assignee,field('note','服务备注','textarea')],save:data=>api('/services','post',data)}
  } else {
    const setup={
      assign:['分派店员',[assignee]],
      complete:['完成服务',[field('note','服务记录','textarea'),field('photo','完成照片','photo')]],
      cancel:['取消服务',[field('note','取消原因','textarea',row.status==='IN_PROGRESS')]]
    }[action]
    form.value={title:setup[0],fields:setup[1],defaults:row,existing:true,save:data=>api('/services/'+row.id+'/'+action,'post',data)}
  }
  dialog.value=true
}
async function quick(row,action) { await api('/services/'+row.id+'/'+action,'post',{}); await saved() }
async function load() {
  loading.value=true
  try {
    if (desk) [rows.value,pets.value,catalog.value,workers.value,stays.value]=await Promise.all([api('/services'),api('/profiles'),api('/catalog'),api('/workers'),api('/stays')])
    else rows.value=await api('/services')
  } finally { loading.value=false }
}
async function saved(){feedback();await load()}
onMounted(async()=>{await load();if(desk&&route.query.stay)open()})
</script>
