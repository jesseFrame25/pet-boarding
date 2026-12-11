<template>
  <PetShell title="照护与异常" description="每日待办、照护执行记录和异常跟进集中管理。" :loading="loading">
    <template #action>
      <el-button v-if="desk" @click="open('incident')">登记异常</el-button><el-button v-if="desk" type="primary" @click="open('create')">新增照护任务</el-button>
    </template>
    <section class="pet-panel">
      <div class="pet-toolbar"><el-segmented v-model="tab" :options="[{label:'照护待办',value:'tasks'},{label:'异常登记',value:'incidents'}]" />
        <el-input v-model="query" class="pet-filter" clearable placeholder="搜索宠物、任务或异常" /></div>
      <PetTable v-if="tab==='tasks'" :rows="visibleTasks" :columns="taskColumns" :action-width="205">
        <template #actions="{row}">
          <el-button v-if="desk&&row.status==='PENDING'&&row.stay_status==='CHECKED_IN'" link @click="open('assign', row)">安排</el-button>
          <el-button v-if="row.status==='PENDING'&&row.stay_status==='CHECKED_IN'" link type="primary" @click="open('complete', row)">完成</el-button>
          <el-button v-if="row.stay_status==='CHECKED_IN'" link type="danger" @click="open('incident', row)">上报异常</el-button>
          <el-button link @click="details=row; detailType='task';showDetail=true">查看</el-button>
        </template>
      </PetTable>
      <PetTable v-else :rows="visibleIncidents" :columns="incidentColumns" :action-width="140">
        <template #actions="{row}"><el-button v-if="row.status!=='RESOLVED'" link type="primary" @click="open('track',row)">更新处理</el-button>
          <el-button link @click="details=row; detailType='incident'; showDetail=true">查看</el-button></template>
      </PetTable>
    </section>
    <PetForm v-model="dialog" :title="form.title" :fields="form.fields" :defaults="form.defaults" :save="form.save" @saved="saved" />
    <el-dialog v-model="showDetail" :title="detailType==='task'?'照护详情':'异常详情'" width="min(540px,94vw)">
      <el-descriptions v-if="details" :column="1" border>
        <el-descriptions-item label="宠物">{{ details.pet_name }}</el-descriptions-item>
        <el-descriptions-item label="寄养单号"><span class="pet-code">{{ details.stay_id }}</span></el-descriptions-item>
        <template v-if="detailType==='task'">
          <el-descriptions-item label="照护须知">{{ [details.feeding,details.allergies,details.instructions].filter(Boolean).join(' · ') || '—' }}</el-descriptions-item>
          <el-descriptions-item label="完成记录">{{ [details.operator,datetime(details.completed_at),details.note].filter(Boolean).join(' · ') }}</el-descriptions-item>
        </template>
        <template v-else><el-descriptions-item label="异常详情">{{ details.description }}</el-descriptions-item>
          <el-descriptions-item label="联系主人">{{ details.owner_contact || '—' }}</el-descriptions-item>
          <el-descriptions-item label="处理情况">{{ details.handling || '—' }}</el-descriptions-item>
        </template>
        <el-descriptions-item v-if="details.photo" label="照片"><el-image :src="imageUrl(details.photo)" :preview-src-list="[imageUrl(details.photo)]" fit="cover" style="width:112px;height:80px" /></el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </PetShell>
</template>
<script setup>
import { computed, onMounted, ref, shallowRef } from 'vue'
import { useRoute } from 'vue-router'
import PetShell from '../PetShell.vue'
import PetForm from '../PetForm.vue'
import PetTable from '../PetTable.vue'
import { allowed, api, choices, datetime, feedback, imageUrl, labels, options } from '../pet'
const route=useRoute(), desk=allowed('desk')
const tab=ref(route.query.tab==='incidents'?'incidents':'tasks'), query=ref('')
const tasks=ref([]),incidents=ref([]),workers=ref([]),stays=ref([])
const dialog=ref(false),form=shallowRef({}),loading=ref(false),showDetail=ref(false),details=ref(null),detailType=ref('')
const matches=(r)=>[r.pet_name,r.name,r.description].join(' ').includes(query.value.trim())
const visibleTasks=computed(()=>tasks.value.filter(matches))
const visibleIncidents=computed(()=>incidents.value.filter(matches))
const taskColumns=[{key:'pet_name',label:'宠物',width:85},{key:'name',label:'照护项目'},{key:'due_at',label:'计划时间',format:datetime,width:135},
  {key:'assignee_name',label:'执行店员'},{key:'status',label:'进度',format:(value,row)=>row.overdue?'逾期待办':labels[value]},
  {key:'completed_at',label:'完成时间',format:datetime,width:135}]
const incidentColumns=[{key:'pet_name',label:'宠物'},{key:'description',label:'异常现象',width:175},{key:'happened_at',label:'发生时间',format:datetime,width:135},
  {key:'status',label:'状态',status:labels},{key:'assignee_name',label:'处理人'}]
const f=(key,label,type='text',required=false,options=[])=>({key,label,type,required,options})
function open(action,row={}) {
  const assignee=f('assignee','负责店员','select',false,choices(workers.value,'nick_name','user_id'))
  const stay=f('stay_id','在店宠物','select',true,choices(stays.value.filter(x=>x.status==='CHECKED_IN').map(x=>({...x,name:x.pet_name+' · '+x.cage_code}))))
  const descriptions = {
    create:['新增照护任务',[stay,f('name','任务名称','text',true),f('due_at','计划时间','datetime',true),assignee,f('note','注意事项','textarea')],'/tasks','post',{}],
    assign:['安排照护任务',[assignee,f('due_at','调整计划时间','datetime')],'/tasks/'+row.id+'/assign','put',{...row,due_at:datetime(row.due_at).replace(' ','T')+':00'}],
    complete:['完成照护任务',[f('completed_at','实际完成时间（补录时填写）','datetime'),f('photo','照护照片','photo'),f('note','执行结果或补录原因','textarea')],'/tasks/'+row.id+'/complete','post',{}],
    incident:['登记异常',[...(!row.id?[stay]:[]),f('description','异常现象','textarea',true),f('happened_at','发生时间','datetime'),...(desk?[assignee]:[]),f('owner_contact','联系主人情况'),f('handling','处理情况','textarea'),f('photo','照片','photo')],'/incidents','post',{stay_id:row.stay_id,task_id:row.id}],
    track:['更新异常处理',[f('status','处理状态','select',true,options({OPEN:'待处理',IN_PROGRESS:'处理中',RESOLVED:'已处理'})),...(desk?[assignee]:[]),f('owner_contact','联系主人情况'),f('handling','处理经过或结果','textarea')],'/incidents/'+row.id,'put',row]
  }
  const [title,fields,path,method,defaults]=descriptions[action]
  form.value={title,fields,defaults,save:data=>api(path,method,data)}
  dialog.value=true
}
async function load() {
  loading.value=true
  try {
    if(desk) [tasks.value,incidents.value,workers.value,stays.value]=await Promise.all([api('/tasks'),api('/incidents'),api('/workers'),api('/stays')])
    else [tasks.value,incidents.value]=await Promise.all([api('/tasks'),api('/incidents')])
  } finally {loading.value=false}
}
async function saved(){feedback();await load()}
onMounted(load)
</script>
