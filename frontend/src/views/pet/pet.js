import request from '@/utils/request'
import useUserStore from '@/store/modules/user'
import { ElMessage } from 'element-plus'

export const api = async (path, method = 'get', data) => {
  const response = await request({ url: '/pet' + path, method, ...(method === 'get' ? { params: data } : { data }) })
  return response.data
}
export const go = (router, path, query = {}) => router.push({ path: '/pet/' + path, query })
export const allowed = permission => {
  const permissions = useUserStore().permissions
  return permissions.includes('*:*:*') || permissions.includes('pet:' + permission)
}
export const species = { CAT: '猫', DOG: '狗', RODENT: '鼠类', RABBIT: '兔', OTHER: '其他' }
export const category = { ALL: '所有宠物', SMALL: '小宠', ...species }
export const labels = {
  AVAILABLE: '空余', READY: '可用', RESERVED: '已预约', OCCUPIED: '在住', CLEANING: '待清洁', DISABLED: '已停用',
  BOOKED: '待入住', CHECKED_IN: '寄养中', CHECKED_OUT: '已离店', CANCELLED: '已取消',
  PENDING: '待处理', IN_PROGRESS: '处理中', DONE: '已完成', SKIPPED: '已结束', OPEN: '待处理', RESOLVED: '已处理',
  DEPOSIT: '押金', PAYMENT: '收款', REFUND: '退款', ADJUST_IN: '更正入账', ADJUST_OUT: '更正退款',
  CASH: '现金', WECHAT: '微信', ALIPAY: '支付宝', OTHER: '其他'
}
export const options = values => Object.entries(values).map(([value, label]) => ({ value, label }))
export const choices = (rows, key = 'name', id = 'id') => rows.map(row => ({ value: row[id], label: row[key] }))
export const methods = options({ CASH: '现金', WECHAT: '微信', ALIPAY: '支付宝', OTHER: '其他' })
export const accepts = (rule, pet) => rule === 'ALL' || rule === pet || (rule === 'SMALL' && ['RODENT', 'RABBIT', 'OTHER'].includes(pet))
export const yes = value => value === true || value === 1 || value === '1'
export const money = value => '¥' + Number(value || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
export const today = (offset = 0) => {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  return [date.getFullYear(), String(date.getMonth() + 1).padStart(2, '0'), String(date.getDate()).padStart(2, '0')].join('-')
}
export const datetime = value => value ? String(value).replace('T', ' ').slice(0, 16) : '—'
export const formatDate = value => value ? String(value).slice(0, 10) : '—'
export const imageUrl = path => (path ? import.meta.env.VITE_APP_BASE_API + path : '')
export const feedback = message => ElMessage.success(message || '已保存')
