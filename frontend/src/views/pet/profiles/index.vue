<template>
  <PetShell title="会员与宠物" description="登记主人，管理每只宠物的档案、照护要求与到店历史。" :loading="loading">
    <template #action><el-button @click="editMember()">办理会员</el-button><el-button type="primary" @click="editPet()">新建宠物档案</el-button></template>
    <section class="pet-panel">
      <div class="pet-toolbar"><el-segmented v-model="tab" :options="[{label:'宠物档案',value:'pets'},{label:'主人会员',value:'members'}]" />
        <el-input v-model="query" class="pet-filter" clearable placeholder="搜索宠物、主人、手机号或编号" /></div>
      <template v-if="tab === 'pets'">
        <el-tabs v-model="filter"><el-tab-pane label="全部宠物" name="" /><el-tab-pane v-for="(label,key) in species" :key="key" :label="label" :name="key" /></el-tabs>
        <el-empty v-if="!visiblePets.length" description="当前没有匹配的宠物档案" />
        <div v-else class="pet-grid">
          <article v-for="pet in visiblePets" :key="pet.id" class="profile">
            <div class="profile-top"><el-image v-if="pet.photo" :src="imageUrl(pet.photo)" fit="cover" class="pet-avatar" />
              <div v-else class="pet-avatar"><el-icon><Sunny /></el-icon></div>
              <div><h3>{{ pet.name }}</h3><span class="pet-soft">{{ species[pet.category] }} {{ pet.breed }}</span></div>
              <PetStatus v-if="yes(pet.in_store)" value="CHECKED_IN" />
            </div>
            <p class="pet-soft">{{ pet.member_name }} · {{ pet.phone }}</p>
            <p class="pet-code">{{ pet.id }}</p>
            <div class="pet-row-actions"><el-button link type="primary" @click="openHistory(pet)">查看档案</el-button><el-button link @click="editPet(pet)">编辑</el-button>
              <el-button v-if="yes(pet.member_active)" link @click="go(router,'boarding',{ create: 1, pet: pet.id })">预约寄养</el-button></div>
          </article>
        </div>
      </template>
      <PetTable v-else :rows="visibleMembers" :columns="memberColumns" :action-width="185">
        <template #actions="{ row }"><el-button link type="primary" @click="editPet({member_id:row.id})">添加宠物</el-button>
          <el-button link @click="editMember(row)">编辑</el-button>
          <el-button v-if="allowed('manage')" link :type="yes(row.active) ? 'danger' : 'primary'" @click="toggleMember(row)">{{ yes(row.active) ? '停用' : '启用' }}</el-button>
        </template>
      </PetTable>
    </section>
    <PetForm v-model="dialog" :title="definition.title" :fields="definition.fields" :defaults="definition.defaults" :save="definition.save" @saved="saved" />
    <el-drawer v-model="drawer" title="宠物档案" size="min(820px, 95vw)">
      <div v-if="history">
        <div class="pet-profile-summary"><h2>{{ history.profile.name }}</h2><p>{{ species[history.profile.category] }} · {{ history.profile.member_name }} · {{ history.profile.phone }}</p><p class="pet-code">{{ history.profile.id }}</p></div>
        <el-descriptions border :column="2"><el-descriptions-item label="喂食">{{ history.profile.feeding || '—' }}</el-descriptions-item>
          <el-descriptions-item label="过敏">{{ history.profile.allergies || '—' }}</el-descriptions-item>
          <el-descriptions-item label="性格">{{ history.profile.temperament || '—' }}</el-descriptions-item>
          <el-descriptions-item label="照护要求">{{ history.profile.instructions || '—' }}</el-descriptions-item></el-descriptions>
        <el-tabs class="history-tabs"><el-tab-pane label="寄养"><PetTable :rows="history.stays" :columns="historyColumns.stays" /></el-tab-pane>
          <el-tab-pane label="洗护"><PetTable :rows="history.services" :columns="historyColumns.services" /></el-tab-pane>
          <el-tab-pane label="照护"><PetTable :rows="history.care" :columns="historyColumns.care" /></el-tab-pane>
          <el-tab-pane label="异常"><PetTable :rows="history.incidents" :columns="historyColumns.incidents" /></el-tab-pane></el-tabs>
      </div>
    </el-drawer>
  </PetShell>
</template>
<script setup>
import { computed, onMounted, ref, shallowRef } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Sunny } from '@element-plus/icons-vue'
import PetShell from '../PetShell.vue'
import PetForm from '../PetForm.vue'
import PetTable from '../PetTable.vue'
import PetStatus from '../PetStatus.vue'
import { allowed, api, choices, datetime, feedback, formatDate, go, imageUrl, labels, money, options, species, yes } from '../pet'

const router = useRouter()
const route = useRoute()
const members = ref([])
const pets = ref([])
const loading = ref(false)
const tab = ref('pets')
const filter = ref('')
const query = ref('')
const dialog = ref(false)
const definition = shallowRef({})
const drawer = ref(false)
const history = ref(null)
const match = (row, keys) => keys.map(key => row[key] || '').join(' ').toLowerCase().includes(query.value.trim().toLowerCase())
const visiblePets = computed(() => pets.value.filter(p => (!filter.value || p.category === filter.value) && match(p, ['name','member_name','phone','id'])))
const visibleMembers = computed(() => members.value.filter(m => match(m, ['name','phone','id'])))
const memberColumns = [{key:'name',label:'主人姓名'},{key:'phone',label:'手机号',width:130},
  {key:'id',label:'会员号',width:218,code:true},{key:'active',label:'状态',format:value=>yes(value)?'有效':'已停用'}]
const historyColumns = {
  stays: [{key:'id',label:'寄养单号',code:true,width:200},{key:'code',label:'笼位',width:65},{key:'start_date',label:'入住日',format:formatDate},{key:'status',label:'状态',status:labels}],
  services: [{key:'name',label:'项目'},{key:'price',label:'单价',format:money},{key:'status',label:'状态',status:labels},{key:'created_at',label:'时间',format:datetime}],
  care: [{key:'name',label:'任务'},{key:'due_at',label:'计划时间',format:datetime},{key:'status',label:'状态',status:labels},{key:'note',label:'结果',width:170}],
  incidents: [{key:'description',label:'现象',width:155},{key:'happened_at',label:'时间',format:datetime},{key:'status',label:'状态',status:labels},{key:'handling',label:'处理情况',width:150}]
}
async function load() {
  loading.value = true
  try { [members.value,pets.value] = await Promise.all([api('/members'),api('/profiles')]) }
  finally { loading.value = false }
}
const field = (key,label,required=false,type='text') => ({key,label,required,type})
function editMember(row = {}) {
  definition.value = { title: row.id ? '编辑主人资料' : '办理门店会员', defaults: row,
    fields: [field('name','主人姓名',true),field('phone','联系电话',true),field('backup_contact','备用联系人'),field('note','备注',false,'textarea')],
    save: data => api(row.id ? '/members/'+row.id : '/members',row.id?'put':'post',data) }
  dialog.value = true
}
function editPet(row = {}) {
  if (!members.value.length) return editMember()
  definition.value = { title: row.id ? '编辑宠物' : '新建宠物档案', defaults: { ...row, birth_date: row.birth_date ? formatDate(row.birth_date) : '' },
    fields: [{...field('member_id','主人会员',true,'select'),options:choices(members.value.map(m=>({...m,name:m.name+' · '+m.phone})))},
      field('name','宠物昵称',true),{...field('category','分类',true,'select'),options:options(species)},field('breed','品种'),
      {...field('sex','性别',false,'select'),options:options({ MALE:'公', FEMALE:'母', UNKNOWN:'未知' })},field('birth_date','生日',false,'date'),
      field('weight','体重（kg）',false,'number'),field('photo','宠物照片',false,'photo'),field('feeding','喂食习惯'),field('allergies','过敏'),
      field('temperament','性格'),field('instructions','特殊照护要求',false,'textarea')],
    save: data => api(row.id?'/profiles/'+row.id:'/profiles',row.id?'put':'post',data) }
  dialog.value = true
}
async function toggleMember(row) {
  await api('/members/'+row.id+'/status','put',{active:!yes(row.active)})
  await saved()
}
async function openHistory(row) { history.value = await api('/profiles/'+row.id+'/history'); drawer.value = true }
async function saved() { feedback(); await load() }
onMounted(async () => {
  await load()
  if (route.query.create === 'member') editMember()
})
</script>
<style scoped>
.profile{background:var(--brand-heading-surface);border:1px solid var(--brand-line);border-radius:15px;padding:15px;min-width:0}
.profile-top{display:flex;align-items:center;gap:9px}.profile-top h3{margin:0 0 3px}.profile-top .pet-chip{margin-left:auto}
.pet-avatar{width:46px;height:46px;flex:none;display:grid;place-items:center;background:var(--brand-tint);color:var(--brand-orange-deep);border-radius:12px}
.history-tabs{margin-top:15px}.pet-profile-summary{margin:0 0 17px}.pet-profile-summary h2{margin-top:0}
</style>
