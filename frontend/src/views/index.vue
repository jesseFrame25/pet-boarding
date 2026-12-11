<template>
  <div v-if="unassigned" class="app-container"><el-empty description="请联系管理员分配宠物寄养岗位权限" /></div>
</template>
<script setup name="Index">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { allowed, go } from './pet/pet'
const router=useRouter()
const unassigned=ref(false)
onMounted(()=>{
  if(allowed('desk'))go(router,'dashboard')
  else if(allowed('work'))go(router,'services')
  else unassigned.value=true
})
</script>
