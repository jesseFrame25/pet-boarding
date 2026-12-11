<template>
  <header class="navbar" :class="'nav' + settingsStore.navType">
    <button v-if="settingsStore.navType !== 3" class="nav-icon sidebar-toggle" type="button"
      :aria-expanded="appStore.sidebar.opened" :aria-label="appStore.sidebar.opened ? '收起侧栏' : '展开侧栏'"
      @click="appStore.toggleSideBar()">
      <el-icon><component :is="appStore.sidebar.opened ? Fold : Expand" /></el-icon>
    </button>
    <Breadcrumb v-if="settingsStore.navType === 1" class="breadcrumb-container" />
    <TopNav v-else-if="settingsStore.navType === 2" id="topmenu-container" class="topmenu-container" />
    <template v-else>
      <Logo v-if="settingsStore.sidebarLogo" :collapse="false" />
      <TopBar id="topbar-container" class="topbar-container" />
    </template>

    <div class="right-menu">
      <HeaderSearch v-if="appStore.device !== 'mobile'" class="nav-search" />
      <HeaderNotice v-if="appStore.device !== 'mobile'" class="nav-icon" />
      <el-dropdown @command="handleCommand" trigger="click">
        <button type="button" class="account" aria-label="账号菜单">
          <el-avatar :size="32" :src="accountAvatar" class="account-avatar">{{ accountName.slice(0, 1) }}</el-avatar>
          <span class="account-name">{{ accountName }}</span>
          <el-icon class="account-chevron"><ArrowDown /></el-icon>
        </button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="profile">个人中心</el-dropdown-item>
            <el-dropdown-item v-if="settingsStore.showSettings" command="layout">布局设置</el-dropdown-item>
            <el-dropdown-item command="theme">{{ settingsStore.isDark ? '浅色模式' : '深色模式' }}</el-dropdown-item>
            <el-dropdown-item command="lock">锁定屏幕</el-dropdown-item>
            <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
    </div>
  </header>
</template>

<script setup>
import { ArrowDown, Expand, Fold } from '@element-plus/icons-vue'
import { ElMessageBox } from 'element-plus'
import Breadcrumb from '@/components/Breadcrumb'
import HeaderSearch from '@/components/HeaderSearch'
import TopNav from './TopNav'
import TopBar from './TopBar'
import Logo from './Sidebar/Logo'
import HeaderNotice from './HeaderNotice'
import defaultAvatar from '@/assets/images/profile.jpg'
import useAppStore from '@/store/modules/app'
import useUserStore from '@/store/modules/user'
import useLockStore from '@/store/modules/lock'
import useSettingsStore from '@/store/modules/settings'

const route = useRoute()
const router = useRouter()
const appStore = useAppStore()
const userStore = useUserStore()
const lockStore = useLockStore()
const settingsStore = useSettingsStore()
const emit = defineEmits(['setLayout'])
const accountName = computed(() => userStore.name === 'admin' && userStore.nickName === '若依'
  ? '门店管理员' : userStore.nickName || userStore.name || '员工')
const accountAvatar = computed(() => userStore.avatar === defaultAvatar ? '' : userStore.avatar)

async function handleCommand(command) {
  switch (command) {
    case 'profile':
      await router.push('/user/profile')
      break
    case 'layout':
      emit('setLayout')
      break
    case 'theme':
      settingsStore.toggleTheme()
      break
    case 'lock':
      lockStore.lockScreen(route.fullPath)
      await router.push('/lock')
      break
    case 'logout':
      try {
        await ElMessageBox.confirm('确定退出宠伴寄养吗？', '退出登录', {
          confirmButtonText: '退出', cancelButtonText: '取消', type: 'warning'
        })
      } catch {
        return
      }
      await userStore.logOut()
      location.href = '/index'
      break
  }
}
</script>

<style scoped>
.navbar {
  display: flex;
  align-items: center;
  gap: 14px;
  box-sizing: border-box;
  height: var(--brand-header-height);
  background: var(--brand-surface);
  color: var(--brand-ink);
  border-bottom: 1px solid var(--brand-line);
  padding: 0 clamp(13px, 2.2vw, 28px);
  position: relative;
}
.nav-icon, .account {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: none;
  border: 0;
  cursor: pointer;
  background: transparent;
  color: var(--brand-ink);
  font: inherit;
}
.nav-icon { width: 36px; height: 36px; border-radius: 9px; font-size: 17px; }
.nav-icon:hover, .account:hover { background: var(--brand-tint); }
.account { gap: 9px; padding: 4px 7px; border-radius: 10px; font-weight: 620; font-size: 13px; }
.account-avatar { background: var(--brand-tint); color: var(--brand-orange-deep); font-weight: 700; }
.account-name { max-width: 10em; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.account-chevron { color: var(--brand-muted); }
.right-menu { display: flex; align-items: center; gap: 10px; margin-left: auto; }
.nav-search { font-size: 17px; }
.breadcrumb-container { min-width: 0; }
.topmenu-container, .topbar-container { min-width: 0; flex: 1; }
.nav3 :deep(.sidebar-logo-container) { height: var(--brand-header-height); padding: 0; }
@media (max-width: 580px) {
  .navbar { gap: 7px; }
  .account-name { display: none; }
  .right-menu { gap: 4px; }
}
</style>
