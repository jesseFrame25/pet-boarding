<template>
  <div class="sidebar-logo-container" :class="{ collapsed: collapse }">
    <router-link to="/" class="brand-link" aria-label="宠伴寄养首页">
      <img class="brand-icon" :src="logo" alt="" width="43" height="43">
      <span v-if="!collapse" class="brand-name">宠伴寄养</span>
    </router-link>
  </div>
</template>

<script setup>
const logo = import.meta.env.BASE_URL + 'chongban-icon.png'
defineProps({
  collapse: { type: Boolean, required: true }
})
</script>

<style scoped>
.sidebar-logo-container {
  display: flex;
  align-items: center;
  height: 76px;
  padding: 0 17px;
  flex: none;
}
#app .sidebar-container .brand-link, .brand-link {
  display: flex;
  align-items: center;
  gap: 10px;
  width: auto;
  color: var(--brand-ink);
}
.brand-icon { display: block; flex: none; object-fit: contain; }
.brand-name { white-space: nowrap; font-size: 19px; letter-spacing: .015em; font-weight: 760; }
.collapsed { justify-content: center; padding: 0; }
.collapsed .brand-icon { width: 36px; height: 36px; }
</style>
