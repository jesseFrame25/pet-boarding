<template>
  <PetShell title="门店目录" description="维护笼位规格、适用分类和服务价格。" :loading="loading">
    <template #action><el-button type="primary" @click="edit()">新增{{ tab==='cages'?'笼位':'服务项目' }}</el-button></template>
    <section class="pet-panel">
      <div class="pet-toolbar"><el-segmented v-model="tab" :options="[{label:'笼位档案',value:'cages'},{label:'服务目录',value:'catalog'}]" />
        <el-button text @click="router.push('/system/user')">店员管理</el-button>
      </div>
      <PetTable :rows="tab==='cages'?cages:catalog" :columns="tab==='cages'?cageColumns:serviceColumns">
        <template #actions="{row}"><el-button link type="primary" @click="edit(row)">编辑</el-button></template>
      </PetTable>
    </section>
    <PetForm v-model="dialog" :title="form.title" :fields="form.fields" :defaults="form.defaults" :save="form.save" @saved="saved" />
  </PetShell>
</template>
<script setup>
import { onMounted, ref, shallowRef } from 'vue'
import { useRouter } from 'vue-router'
import PetShell from '../PetShell.vue'
import PetForm from '../PetForm.vue'
import PetTable from '../PetTable.vue'
import { api, category, feedback, labels, money, options, yes } from '../pet'
const router=useRouter()
const tab=ref('cages'),cages=ref([]),catalog=ref([]),loading=ref(false),dialog=ref(false),form=shallowRef({})
const cageColumns=[{key:'code',label:'笼位编号'},{key:'zone',label:'区域'},{key:'category',label:'适用分类',format:value=>category[value]},
  {key:'size_label',label:'规格'},{key:'nightly_rate',label:'每晚价格',format:money},{key:'state',label:'状态',status:labels}]
const serviceColumns=[{key:'name',label:'服务项目'},{key:'category',label:'适用分类',format:value=>category[value]},
  {key:'price',label:'标准价',format:money},{key:'minutes',label:'预计分钟'},{key:'active',label:'状态',format:value=>yes(value)?'已启用':'已停用'}]
const field=(key,label,type='text',required=false,options=[])=>({key,label,type,required,options})
function edit(row={}) {
  const cagesTab=tab.value==='cages'
  const inclusion=field('category','适用分类','select',true,options(category))
  const fields=cagesTab?[field('code','编号','text',true),field('zone','区域','text',true),inclusion,field('size_label','规格'),
    field('nightly_rate','每晚价格','number',true),field('state','状态','select',true,options({READY:'可用',CLEANING:'待清洁',DISABLED:'停用或维修'}))]
    :[field('name','项目名称','text',true),inclusion,field('price','标准价','number',true),{...field('minutes','预计时长（分钟）','number',true),precision:0,min:1,max:1440},field('active','启用','switch')]
  const path='/'+tab.value+(row.id?'/'+row.id:'')
  form.value={title:(row.id?'编辑':'新增')+(cagesTab?'笼位':'服务项目'),fields,
    defaults:{...row,category:row.category||'ALL',state:row.state||'READY',active:row.id?yes(row.active):true},
    save:data=>api(path,row.id?'put':'post',data)}
  dialog.value=true
}
async function load(){loading.value=true;try{[cages.value,catalog.value]=await Promise.all([api('/cages'),api('/catalog')])}finally{loading.value=false}}
async function saved(){feedback();await load()}
onMounted(load)
</script>
