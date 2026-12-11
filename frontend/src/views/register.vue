<template>
  <BrandAuth title="注册员工账号">
    <el-form ref="registerRef" :model="registerForm" :rules="registerRules" label-position="top" @submit.prevent="handleRegister">
      <el-form-item label="账号" prop="username"><el-input v-model="registerForm.username" size="large" autocomplete="username" placeholder="输入账号" /></el-form-item>
      <el-form-item label="密码" prop="password" :rules="registerPwdValidator"><el-input v-model="registerForm.password" size="large" type="password" autocomplete="new-password" show-password /></el-form-item>
      <el-form-item label="确认密码" prop="confirmPassword"><el-input v-model="registerForm.confirmPassword" size="large" type="password" autocomplete="new-password" show-password /></el-form-item>
      <el-form-item v-if="captchaEnabled" label="验证码" prop="code">
        <div class="auth-code"><el-input v-model="registerForm.code" size="large" autocomplete="off" /><img :src="codeUrl" alt="刷新验证码" role="button" tabindex="0" @click="getCode" @keyup.enter="getCode"></div>
      </el-form-item>
      <el-button :loading="loading" native-type="submit" size="large" type="primary" class="auth-submit">注册</el-button>
      <p class="auth-link"><router-link to="/login">使用已有账户登录</router-link></p>
    </el-form>
  </BrandAuth>
</template>

<script setup>
import { ElMessageBox } from "element-plus"
import { getCodeImg, register } from "@/api/login"
import BrandAuth from '@/components/BrandAuth.vue'
import { usePasswordRule } from "@/utils/passwordRule"

const router = useRouter()
const { proxy } = getCurrentInstance()
const { registerPwdValidator } = usePasswordRule()

const registerForm = ref({
  username: "",
  password: "",
  confirmPassword: "",
  code: "",
  uuid: ""
})

const equalToPassword = (rule, value, callback) => {
  if (registerForm.value.password !== value) {
    callback(new Error("两次输入的密码不一致"))
  } else {
    callback()
  }
}

const registerRules = {
  username: [
    { required: true, trigger: "blur", message: "请输入您的账号" },
    { min: 2, max: 20, message: "用户账号长度必须介于 2 和 20 之间", trigger: "blur" }
  ],
  confirmPassword: [
    { required: true, trigger: "blur", message: "请再次输入您的密码" },
    { required: true, validator: equalToPassword, trigger: "blur" }
  ],
  code: [{ required: true, trigger: "change", message: "请输入验证码" }]
}

const codeUrl = ref("")
const loading = ref(false)
const captchaEnabled = ref(true)

function handleRegister() {
  proxy.$refs.registerRef.validate(valid => {
    if (valid) {
      loading.value = true
      register(registerForm.value).then(res => {
        const username = registerForm.value.username
        ElMessageBox.alert("<font color='red'>恭喜你，您的账号 " + username + " 注册成功！</font>", "系统提示", {
          dangerouslyUseHTMLString: true,
          type: "success",
        }).then(() => {
          router.push("/login")
        }).catch(() => {})
      }).catch(() => {
        loading.value = false
        if (captchaEnabled) {
          getCode()
        }
      })
    }
  })
}

function getCode() {
  getCodeImg().then(res => {
    captchaEnabled.value = res.captchaEnabled === undefined ? true : res.captchaEnabled
    if (captchaEnabled.value) {
      codeUrl.value = "data:image/gif;base64," + res.img
      registerForm.value.uuid = res.uuid
    }
  })
}

getCode()
</script>

