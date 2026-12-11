<template>
  <BrandAuth title="工作台已锁定">
    <p class="lock-meta">{{ userStore.nickName }} · {{ currentTime }}</p>
    <el-form label-position="top" @submit.prevent="handleUnlock">
      <el-form-item label="登录密码">
        <el-input ref="passwordInput" v-model="password" type="password" size="large" autocomplete="current-password" show-password />
      </el-form-item>
      <el-alert v-if="error" :title="error" type="error" :closable="false" class="lock-error" />
      <el-button type="primary" native-type="submit" class="auth-submit" :loading="loading">解锁</el-button>
      <el-button link type="primary" class="auth-link" @click="goLogin">退出并重新登录</el-button>
    </el-form>
  </BrandAuth>
</template>

<script setup>
import { useRouter } from 'vue-router'
import BrandAuth from '@/components/BrandAuth.vue'
import useUserStore from '@/store/modules/user'
import useLockStore from '@/store/modules/lock'
import { unlockScreen } from '@/api/login'

const router = useRouter()
const userStore = useUserStore()
const lockStore = useLockStore()
const password = ref('')
const loading = ref(false)
const error = ref('')
const currentTime = ref('')
const passwordInput = ref(null)
const formatter = new Intl.DateTimeFormat('zh-CN', { timeStyle: 'medium', hour12: false })
let timer

function updateTime() {
  currentTime.value = formatter.format(new Date())
}
async function handleUnlock() {
  if (loading.value) return
  if (!password.value) {
    error.value = '请输入登录密码'
    return
  }
  loading.value = true
  error.value = ''
  try {
    await unlockScreen(password.value)
    const destination = lockStore.lockPath
    lockStore.unlockScreen()
    await router.replace(destination)
  } catch (failure) {
    error.value = failure?.message || String(failure)
    password.value = ''
    nextTick(() => passwordInput.value?.focus())
  } finally {
    loading.value = false
  }
}
async function goLogin() {
  lockStore.unlockScreen()
  await userStore.logOut()
  await router.push('/login')
}
onMounted(() => {
  updateTime()
  timer = setInterval(updateTime, 1000)
  passwordInput.value?.focus()
})
onBeforeUnmount(() => clearInterval(timer))
</script>

<style scoped>
.lock-meta { color: var(--brand-muted); margin: -10px 0 25px; }
.lock-error { margin-bottom: 15px; }
</style>
