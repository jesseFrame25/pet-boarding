<template>
  <PetShell title="门店工作台" :description="dateLabel" :loading="loading">
    <template #action><el-button @click="refresh">刷新数据</el-button></template>
    <section class="desk-hero">
      <div class="desk-summary">
        <p>当前在店</p>
        <h2><strong>{{ data.inStore || 0 }}</strong> 只宠物</h2>
        <p>{{ freeCages }} 个空余笼位<span v-if="dirtyCages"> · {{ dirtyCages }} 个待清洁</span></p>
        <div class="pet-actions hero-actions">
          <el-button type="primary" @click="go(router, 'boarding', { create: 1 })">新建寄养预约 <el-icon class="el-icon--right"><ArrowRight /></el-icon></el-button>
          <el-button @click="go(router, 'profiles', { create: 'member' })">办理会员</el-button>
        </div>
      </div>
      <div class="hero-emblem" aria-hidden="true"><img :src="brandIcon" alt="" width="128" height="128"></div>
    </section>
    <div class="pet-grid metrics">
      <button v-for="item in metrics" :key="item.label" class="metric" @click="go(router, item.path, item.query)">
        <span class="metric-icon"><el-icon><component :is="item.icon" /></el-icon></span>
        <span>{{ item.label }}</span><strong>{{ item.value }}</strong>
      </button>
    </div>
    <div class="pet-two">
      <section class="pet-panel"><div class="pet-toolbar"><h2>待到店</h2><el-button text @click="go(router, 'boarding', { status: 'BOOKED' })">寄养订单</el-button></div>
        <PetTable :rows="data.arrivals || []" :columns="arrivalColumns" empty="今天暂无待到店预约">
          <template #actions="{ row }"><el-button link type="primary" @click="go(router,'boarding',{ id: row.id })">办理入住</el-button></template>
        </PetTable>
      </section>
      <section class="pet-panel"><div class="pet-toolbar"><h2>待离店</h2><el-button text @click="go(router, 'billing')">结算台</el-button></div>
        <PetTable :rows="data.departures || []" :columns="departColumns" empty="今天暂无待离店订单">
          <template #actions="{ row }"><el-button link type="primary" @click="go(router,'billing',{ id: row.id })">核对结算</el-button></template>
        </PetTable>
      </section>
    </div>
    <section class="pet-panel">
      <div class="pet-toolbar"><h2>笼位概览</h2><el-button text @click="go(router,'boarding')">打开笼位看板</el-button></div>
      <div class="pet-grid">
        <div class="cage-mini" v-for="c in data.cages || []" :key="c.id">
          <strong>{{ c.code }}</strong><PetStatus :value="c.display_state" />
          <small>{{ c.zone }} <span v-if="c.pet_name">· {{ c.pet_name }}</span></small>
        </div>
      </div>
    </section>
  </PetShell>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Bell, Calendar, Coin, House, List, Scissor } from '@element-plus/icons-vue'
import PetShell from '../PetShell.vue'
import PetTable from '../PetTable.vue'
import PetStatus from '../PetStatus.vue'
import { api, go, money, formatDate } from '../pet'

const router = useRouter()
const data = ref({})
const brandIcon = import.meta.env.BASE_URL + 'chongban-icon.png'
const freeCages = computed(() => (data.value.cages || []).filter(c => c.display_state === 'AVAILABLE').length)
const dirtyCages = computed(() => (data.value.cages || []).filter(c => c.display_state === 'CLEANING').length)
const loading = ref(false)
const dateLabel = new Intl.DateTimeFormat('zh-CN', { month: 'long', day: 'numeric', weekday: 'long' }).format(new Date())
const metrics = computed(() => [
  { label: '今日待到店', value: data.value.arrivals?.length || 0, path: 'boarding', query: { status: 'BOOKED' }, icon: Calendar },
  { label: '今日待离店', value: data.value.departures?.length || 0, path: 'boarding', query: { status: 'CHECKED_IN' }, icon: House },
  { label: '待做洗护', value: data.value.pendingServices || 0, path: 'services', icon: Scissor },
  { label: '待做照护', value: data.value.pendingCare || 0, path: 'care', icon: List },
  { label: '待处理异常', value: data.value.openIncidents || 0, path: 'care', query: { tab: 'incidents' }, icon: Bell },
  { label: '今日净实收', value: money((data.value.received || 0) - (data.value.refunded || 0)), path: 'billing', query: { tab: 'ledger' }, icon: Coin }
])
const common = [{ key: 'pet_name', label: '宠物' }, { key: 'cage_code', label: '笼位', width: 65 }]
const arrivalColumns = [...common, { key: 'start_date', label: '到店日期', format: formatDate }]
const departColumns = [...common, { key: 'end_date', label: '离店日期', format: formatDate }]
async function refresh() {
  loading.value = true
  try { data.value = await api('/dashboard') } finally { loading.value = false }
}
onMounted(refresh)
</script>

<style scoped>
.desk-hero {
  display: grid;
  grid-template-columns: 1fr auto;
  align-items: center;
  gap: 24px;
  padding: clamp(23px, 3.5vw, 40px);
  margin-bottom: 19px;
  background: radial-gradient(ellipse at 90% -20%, #fff2de 0%, transparent 59%), linear-gradient(111deg, #ffead5, #ffd8ad);
  color: #552913;
  border: 1px solid #f2d6b6;
  border-radius: 22px;
  overflow: hidden;
}
.desk-summary p { margin: 0; color: #79482d; font-size: 14px; }
.desk-summary h2 { margin: 4px 0 5px; font-size: clamp(21px, 3vw, 30px); font-weight: 700; }
.desk-summary h2 strong { font-size: clamp(39px, 5vw, 57px); letter-spacing: -.06em; }
.hero-actions { margin-top: 18px; }
.hero-emblem { width: 176px; height: 176px; display: grid; place-items: center; border-radius: 50%; background: #fff0da; border: 1px solid #f2d6b6; box-shadow: 0 0 0 12px #ffebd36b; margin-right: clamp(0px, 3vw, 37px); }
.hero-emblem img { object-fit: contain; width: 126px; height: 126px; }
.metrics {margin-bottom:18px;grid-template-columns:repeat(auto-fit,minmax(125px,1fr))}
.metric {display:grid;gap:8px;text-align:left;padding:14px;border-radius:14px;border:1px solid var(--pet-line);background:var(--brand-surface);color:var(--pet-muted);cursor:pointer;font:inherit;box-shadow:var(--brand-shadow)}
.metric:hover {border-color:var(--brand-orange);background:var(--brand-heading-surface)}
.metric strong {color:var(--pet-ink);font-size:clamp(18px,2.3vw,24px)}
.metric-icon {background:var(--brand-tint);border-radius:9px;color:var(--pet-accent);width:32px;height:32px;display:grid;place-items:center}
.cage-mini {padding:12px 13px;background:var(--brand-heading-surface);border:1px solid var(--brand-line);border-radius:12px;display:grid;gap:5px;grid-template-columns:1fr auto;align-items:center}
.cage-mini small {grid-column:1/-1;color:var(--pet-muted)}
@media (max-width: 650px) {
  .desk-hero { gap: 13px; }
  .hero-emblem { width: 85px; height: 85px; margin-right: 0; }
  .hero-emblem img { width: 69px; height: 69px; }
}
@media (max-width: 390px) {
  .desk-hero {grid-template-columns:1fr}
  .hero-emblem {display:none}
}
</style>
