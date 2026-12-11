<template>
  <el-dialog v-model="visible" :title="title" width="min(580px, 94vw)" destroy-on-close :close-on-click-modal="false">
    <el-form v-if="model" :model="model" label-position="top" @submit.prevent="submit">
      <div class="fields">
        <el-form-item v-for="field in fields" :key="field.key" :label="field.label" :required="field.required" :class="{ wide: field.wide || field.type === 'textarea' }">
          <el-select v-if="field.type === 'select'" v-model="model[field.key]" :clearable="!field.required" filterable :placeholder="field.placeholder || '请选择'" style="width: 100%">
            <el-option v-for="choice in optionsFor(field)" :key="choice.value" :label="choice.label" :value="choice.value" />
          </el-select>
          <el-date-picker v-else-if="field.type === 'date'" v-model="model[field.key]" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
          <el-date-picker v-else-if="field.type === 'datetime'" v-model="model[field.key]" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
          <el-input-number v-else-if="field.type === 'number'" v-model="model[field.key]" :min="field.min ?? 0" :max="field.max ?? 999999" :precision="field.precision ?? 2" controls-position="right" style="width: 100%" />
          <el-switch v-else-if="field.type === 'switch'" v-model="model[field.key]" />
          <div v-else-if="field.type === 'photo'" class="upload">
            <el-image v-if="model[field.key]" :src="imageUrl(model[field.key])" fit="cover" class="preview" />
            <el-upload :show-file-list="false" :http-request="file => upload(file, field.key)" accept="image/png,image/jpeg,image/webp,image/gif">
              <el-button :loading="uploading">选择照片</el-button>
            </el-upload>
            <el-button v-if="model[field.key]" text type="danger" @click="model[field.key] = ''">移除</el-button>
          </div>
          <el-input v-else v-model="model[field.key]" :type="field.type || 'text'" :maxlength="field.max || 500" :placeholder="field.placeholder" />
        </el-form-item>
      </div>
      <slot :model="model" />
    </el-form>
    <template #footer>
      <el-button @click="visible = false">取消</el-button>
      <el-button type="primary" :loading="saving" :disabled="uploading" @click="submit">{{ confirmText }}</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import { imageUrl } from './pet'

const props = defineProps({
  title: String, fields: Array, defaults: Object, save: Function,
  confirmText: { type: String, default: '保存' }
})
const visible = defineModel({ default: false })
const emit = defineEmits(['saved'])
const model = ref(null)
const saving = ref(false)
const uploading = ref(false)
watch(visible, opened => {
  if (opened) model.value = { ...props.defaults }
})
function optionsFor(field) {
  return typeof field.options === 'function' ? field.options(model.value) : field.options || []
}
async function submit() {
  if (saving.value || uploading.value) return
  const missing = props.fields.find(field => field.required && [undefined, null, ''].includes(model.value[field.key]))
  if (missing) return ElMessage.warning('请填写或选择' + missing.label)
  saving.value = true
  try {
    const data = await props.save(model.value)
    if (data === false) return
    visible.value = false
    emit('saved', data)
  } finally {
    saving.value = false
  }
}
async function upload({ file, onSuccess, onError }, key) {
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.warning('照片请控制在 10 MB 以内')
    return onError(new Error('文件过大'))
  }
  uploading.value = true
  try {
    const data = new FormData()
    data.append('file', file)
    const response = await request({ url: '/pet/image', method: 'post', data,
      headers: { 'Content-Type': 'multipart/form-data', repeatSubmit: false } })
    model.value[key] = response.data.path
    onSuccess(response)
  } catch (error) {
    onError(error)
  } finally {
    uploading.value = false
  }
}
</script>

<style scoped>
.fields{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:0 16px}
.wide{grid-column:1/-1}.upload{display:flex;align-items:center;gap:10px}.preview{width:42px;height:42px;border-radius:9px}
@media(max-width:550px){.fields{grid-template-columns:1fr}}
</style>
