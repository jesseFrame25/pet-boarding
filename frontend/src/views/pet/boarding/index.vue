<template>
  <PetShell title="笼位与寄养" description="查空位、办理入住，并记录离店后的笼位清洁。" :loading="loading">
    <template #action><el-button type="primary" @click="book()">新建寄养预约</el-button></template>
    <section class="pet-panel">
      <div class="pet-toolbar"><h2>笼位看板</h2><el-date-picker v-model="boardDate" type="date" value-format="YYYY-MM-DD" :clearable="false" @change="loadBoard" /></div>
      <div class="pet-grid">
        <div v-for="cage in board" :key="cage.id" class="cage-tile" :class="'cage-'+cage.display_state.toLowerCase()">
          <div><strong>{{ cage.code }}</strong><PetStatus :value="cage.display_state" /></div>
          <p>{{ cage.zone }} · {{ category[cage.category] }}</p>
          <small>{{ cage.pet_name ? cage.pet_name + ' · ' + formatDate(cage.end_date) + ' 离店' : money(cage.nightly_rate) + ' / 晚' }}</small>
          <div class="pet-row-actions"><el-button v-if="cage.display_state === 'AVAILABLE'" link type="primary" @click="book(cage)">预约</el-button>
            <el-button v-if="cage.display_state === 'CLEANING'" link type="primary" @click="clean(cage)">确认清洁</el-button></div>
        </div>
      </div>
    </section>
    <section class="pet-panel">
      <div class="pet-toolbar"><h2>寄养订单</h2><div class="pet-actions">
        <el-select v-model="status" clearable placeholder="全部状态" style="width:130px"><el-option v-for="state in statuses" :key="state" :value="state" :label="labels[state]" /></el-select>
        <el-input v-model="search" class="pet-filter" clearable placeholder="搜索宠物、笼位或单号" />
      </div></div>
      <PetTable :rows="orders" :columns="columns" :action-width="244">
        <template #actions="{ row }">
          <el-button v-if="row.status==='BOOKED'" link type="primary" @click="orderAction(row,'check-in')">入住</el-button>
          <el-button v-if="row.status==='BOOKED'" link type="danger" @click="cancel(row)">取消</el-button>
          <el-button v-if="row.status==='CHECKED_IN' && !yes(row.settled)" link @click="orderAction(row,'extend')">续住</el-button>
          <el-button v-if="row.status==='CHECKED_IN' && !yes(row.settled)" link @click="orderAction(row,'move')">换笼</el-button>
          <el-button v-if="row.status==='CHECKED_IN' && yes(row.settled)" link type="primary" @click="orderAction(row,'check-out')">离店交接</el-button>
          <el-button link type="primary" @click="go(router,'billing',{id:row.id})">账单</el-button>
        </template>
      </PetTable>
    </section>
    <PetForm v-model="dialog" :title="form.title" :fields="form.fields" :defaults="form.defaults" :save="form.save"
      :confirm-text="form.confirm" @saved="saved" />
    <PetForm v-model="booking" title="新建寄养预约" :fields="bookingFields" :defaults="bookingDefaults"
      :save="saveBooking" :confirm-text="step < 2 ? '下一步' : '确认预约'" @saved="saved">
      <template #default="{model}">
        <el-steps :active="step" simple class="booking-steps"><el-step title="选宠物" /><el-step title="日期与笼位" /><el-step title="确认费用" /></el-steps>
        <div v-if="step === 2 && quote(model)" class="booking-quote"><span>预计费用 · {{ quote(model).nights }} 晚</span><strong>{{ money(quote(model).cost) }}</strong></div>
        <el-button v-if="step > 0" link @click="step--">上一步</el-button>
      </template>
    </PetForm>
  </PetShell>
</template>
<script setup>
import { computed, onMounted, ref, shallowRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import PetShell from '../PetShell.vue'
import PetForm from '../PetForm.vue'
import PetTable from '../PetTable.vue'
import PetStatus from '../PetStatus.vue'
import { accepts, api, category, choices, feedback, formatDate, go, labels, money, today, yes } from '../pet'

const route = useRoute(), router = useRouter()
const loading = ref(false), boardDate = ref(today()), board = ref([]), search = ref(route.query.id || ''), status = ref(route.query.status || '')
const stays = ref([]), pets = ref([]), cages = ref([])
const statuses = ['BOOKED','CHECKED_IN','CHECKED_OUT','CANCELLED']
const orders = computed(() => stays.value.filter(s => (!status.value || status.value===s.status) && [s.pet_name,s.member_name,s.id,s.cage_code].join(' ').toLowerCase().includes(search.value.toLowerCase())))
const columns = [{key:'pet_name',label:'宠物',width:85},{key:'member_name',label:'主人',width:90},{key:'cage_code',label:'笼位',width:65},
  {key:'start_date',label:'入住日',format:formatDate},{key:'end_date',label:'离店日',format:formatDate},
  {key:'status',label:'订单状态',status:labels},{key:'id',label:'寄养单号',code:true,width:200}]
const dialog = ref(false), form = shallowRef({})
const booking = ref(false), bookingDefaults = ref({}), step = ref(0)
const cageLabel = c => ({...c,name:c.code+' · '+c.zone+' · '+money(c.nightly_rate)+'/晚'})
function suitableCages(model) {
  const pet = pets.value.find(p => p.id === model.pet_id)
  if (!pet) return []
  return choices(cages.value.filter(c => c.state !== 'DISABLED' && accepts(c.category, pet.category)
    && !stays.value.some(stay => c.id === stay.cage_id && ['BOOKED','CHECKED_IN'].includes(stay.status)
      && formatDate(stay.start_date) < model.end_date && formatDate(stay.end_date) > model.start_date)).map(cageLabel))
}
const field = (key,label,type='text',required=false,options=[]) => ({key,label,type,required,options})
const bookingFields = computed(() => [
  [field('pet_id','宠物','select',true,choices(pets.value.filter(p=>yes(p.member_active)).map(p=>({...p,name:p.name+' · '+p.member_name}))))],
  [field('start_date','入住日期','date',true),field('end_date','离店日期','date',true),field('cage_id','笼位','select',true,suitableCages)],
  [field('belongings','随身物品','textarea'),field('instructions','本次照护要求','textarea')]
][step.value])
function book(cage) {
  if (!pets.value.some(p => yes(p.member_active))) {
    ElMessage.warning('请先为宠物办理会员和档案')
    return go(router,'profiles')
  }
  const start = cage ? boardDate.value : today()
  const next = new Date(start+'T12:00:00'); next.setDate(next.getDate()+1)
  bookingDefaults.value = { pet_id:route.query.pet || '', cage_id:cage?.id || '', start_date:start, end_date:formatDate(next.toISOString()) }
  step.value = 0; booking.value = true
}
function quote(model) {
  const cage = cages.value.find(c=>c.id===model.cage_id)
  if (!cage || !model.start_date || !model.end_date) return null
  const nights = (Date.parse(model.end_date)-Date.parse(model.start_date))/86400000
  return { nights, cost:nights*cage.nightly_rate }
}
async function saveBooking(model) {
  if (step.value===1 && (!quote(model) || quote(model).nights <= 0)) {
    ElMessage.warning('离店日期须晚于入住日期')
    return false
  }
  if (step.value===1 && !suitableCages(model).some(cage=>cage.value===model.cage_id)) {
    ElMessage.warning('请重新选择可用且适合宠物的笼位')
    return false
  }
  if (step.value<2) { step.value++; return false }
  return api('/stays','post',model)
}
function orderAction(row,action) {
  const spec = {
    'check-in': ['办理入住',[field('belongings','随身物品','textarea'),field('instructions','照护要求','textarea')]],
    extend: ['续住',[field('end_date','新离店日期','date',true)]],
    move: ['更换笼位',[field('cage_id','目标笼位','select',true,choices(cages.value.filter(c=>c.id!==row.cage_id&&c.state==='READY'&&accepts(c.category,row.category)).map(cageLabel)))]],
    'check-out': ['离店交接',[field('pickup_contact','接宠人', 'text',true),field('handoff','物品、照护与异常交接','textarea')]]
  }[action]
  form.value = {title:spec[0],fields:spec[1],defaults:{...row,end_date:formatDate(row.end_date),cage_id:''},
    save:data=>api('/stays/'+row.id+'/'+action,'post',data)}
  dialog.value = true
}
async function cancel(row) {
  await ElMessageBox.confirm('取消后将释放预约时段，如有押金请在账单中登记退款。','取消预约',{type:'warning'})
  await api('/stays/'+row.id+'/cancel','post',{}); await saved()
}
async function clean(cage) { await api('/cages/'+cage.id+'/clean','post',{}); await saved() }
async function loadBoard() { board.value = await api('/cages/board','get',{date:boardDate.value}) }
async function load() {
  loading.value = true
  try { [stays.value,pets.value,cages.value] = await Promise.all([api('/stays'),api('/profiles'),api('/cages'),loadBoard()]) }
  finally { loading.value = false }
}
async function saved() { feedback(); await load() }
onMounted(async()=>{ await load(); if (route.query.create) book(); else if (route.query.id) { const row=stays.value.find(x=>x.id===route.query.id); if(row?.status==='BOOKED') orderAction(row,'check-in') } })
</script>
<style scoped>
.cage-tile{padding:14px;border:1px solid #e9ded3;background:#fffaf5;border-radius:15px}
.cage-tile>div:first-child{display:flex;align-items:center;justify-content:space-between;gap:8px}.cage-tile strong{font-size:19px}
.cage-tile p{margin:7px 0;color:var(--brand-ink);font-size:13px}.cage-tile small{color:var(--brand-muted)}
.cage-reserved,.cage-occupied{background:#fff1e3;border-color:#f0d6c1}.cage-cleaning{background:#fff8eb;border-color:#f2e3cc}.cage-disabled{background:#f5f3f2;border-color:#e9e5df}
.booking-steps{margin:0 0 10px}.booking-quote{display:flex;justify-content:space-between;background:var(--brand-tint);padding:12px;margin:0 0 8px;border-radius:10px}.booking-quote strong{color:var(--brand-orange-deep)}
</style>
