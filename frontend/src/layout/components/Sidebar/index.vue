<template>
  <nav :class="['sidebar-theme-wrapper', { 'has-logo': showLogo }, sideTheme]" class="sidebar-container" :style="{ backgroundColor: menuBackground }" aria-label="后台导航">
    <Logo v-if="showLogo" :collapse="isCollapse" />
    <el-scrollbar wrap-class="scrollbar-wrapper">
      <el-menu
        :default-active="activeMenu"
        :collapse="isCollapse"
        :background-color="menuBackground"
        :text-color="menuText"
        :active-text-color="theme"
        :collapse-transition="false"
        :class="sideTheme"
        unique-opened
        mode="vertical"
      >
        <template v-if="businessLinks.length">
          <p v-if="!isCollapse" class="nav-heading">门店业务</p>
          <SidebarItem v-for="item in businessLinks" :key="item.path" :item="item" :base-path="item.path" />
        </template>
        <p v-if="businessLinks.length && utilityRoutes.length && !isCollapse" class="nav-heading tools-heading">后台管理</p>
        <SidebarItem v-for="item in utilityRoutes" :key="item.path" :item="item" :base-path="item.path" />
      </el-menu>
    </el-scrollbar>
  </nav>
</template>

<script setup>
import Logo from './Logo.vue'
import SidebarItem from './SidebarItem.vue'
import variables from '@/assets/styles/variables.module.scss'
import useAppStore from '@/store/modules/app'
import useSettingsStore from '@/store/modules/settings'
import usePermissionStore from '@/store/modules/permission'
import { getNormalPath } from '@/utils/ruoyi'

const route = useRoute()
const appStore = useAppStore()
const settingsStore = useSettingsStore()
const permissionStore = usePermissionStore()
const routes = computed(() => permissionStore.sidebarRouters.filter(item => !item.hidden))
const business = computed(() => settingsStore.navType === 1 ? routes.value.find(item => item.path === '/pet') : null)
const businessLinks = computed(() => (business.value?.children || []).filter(item => !item.hidden).map(item => ({
  ...item, path: getNormalPath('/pet/' + item.path)
})))
const utilityRoutes = computed(() => routes.value.filter(item => item !== business.value && (item.path || !business.value)))
const showLogo = computed(() => settingsStore.sidebarLogo)
const sideTheme = computed(() => settingsStore.sideTheme)
const theme = computed(() => settingsStore.theme)
const isCollapse = computed(() => !appStore.sidebar.opened)
const isLight = computed(() => !settingsStore.isDark && sideTheme.value === 'theme-light')
const menuBackground = computed(() => isLight.value ? 'var(--brand-surface)' : 'var(--sidebar-bg)')
const menuText = computed(() => isLight.value ? 'var(--brand-ink)' : settingsStore.isDark ? 'var(--sidebar-text)' : variables.menuText)
const activeMenu = computed(() => route.meta.activeMenu || route.path)
</script>

<style scoped>
#app .sidebar-container.theme-light {
  border-right: 1px solid var(--brand-line);
  box-shadow: none;
}
#app .sidebar-container.has-logo :deep(.el-scrollbar) {
  height: calc(100% - 76px);
}
#app .sidebar-container :deep(.el-menu) {
  height: auto;
  padding: 6px 10px 20px;
  box-sizing: border-box;
}
#app .sidebar-container :deep(.el-menu--collapse) {
  padding-inline: 0;
}
.nav-heading {
  color: var(--brand-muted);
  font-weight: 620;
  font-size: 11px;
  letter-spacing: .11em;
  padding: 8px 12px;
  margin: 0;
}
.tools-heading { margin-top: 13px; }
#app .sidebar-container.theme-light :deep(.el-menu-item),
#app .sidebar-container.theme-light :deep(.el-sub-menu__title) {
  border-radius: 9px;
  margin-block: 2px;
  color: var(--brand-ink);
  font-size: 13px;
  font-weight: 530;
  height: 42px !important;
  line-height: 42px !important;
}
#app .sidebar-container.theme-light :deep(.el-menu-item),
#app .sidebar-container.theme-light :deep(.el-sub-menu .el-menu-item) {
  min-width: 0 !important;
  background: transparent !important;
}
#app .sidebar-container.theme-light :deep(.el-menu-item:not(.is-active):hover),
#app .sidebar-container.theme-light :deep(.el-sub-menu__title:hover) {
  background: var(--brand-canvas) !important;
  color: var(--brand-ink) !important;
}
#app .sidebar-container.theme-light :deep(.el-menu-item.is-active) {
  color: var(--brand-orange-deep) !important;
  background: var(--brand-tint) !important;
  font-weight: 700;
}
#app .sidebar-container.theme-light :deep(.el-menu-item.is-active::before) { background: transparent; }
#app .sidebar-container :deep(.el-sub-menu .el-menu) { padding: 0; }
#app .sidebar-container :deep(.svg-icon) { font-size: 15px; }
html.dark .sidebar-logo-container { background: transparent; }
</style>
