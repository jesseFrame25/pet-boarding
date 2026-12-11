<template>
  <el-table :data="rows" stripe :empty-text="empty || '暂无记录'" :row-key="row => row.id || row.code">
    <el-table-column v-for="column in columns" :key="column.key" :prop="column.key" :label="column.label" :min-width="column.width || 100">
      <template #default="{ row }">
        <PetStatus v-if="column.status" :value="row[column.key]" :label="column.status[row[column.key]]" />
        <span v-else :class="{ 'pet-code': column.code }">{{ column.format ? column.format(row[column.key], row) : (row[column.key] ?? '—') }}</span>
      </template>
    </el-table-column>
    <el-table-column v-if="$slots.actions" label="操作" :min-width="actionWidth || 145">
      <template #default="{ row }"><div class="pet-row-actions"><slot name="actions" :row="row" /></div></template>
    </el-table-column>
  </el-table>
</template>
<script setup>
import PetStatus from './PetStatus.vue'
defineProps({ rows: Array, columns: Array, actionWidth: Number, empty: String })
</script>
