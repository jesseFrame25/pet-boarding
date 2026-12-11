<template><span class="pet-chip" :class="tone[value]">{{ label || labels[value] || value || '—' }}</span></template>
<script setup>
import { labels } from './pet'
defineProps({ value: String, label: String })
const tone = {
  AVAILABLE: 'is-green', READY: 'is-green', DONE: 'is-green', RESOLVED: 'is-green', CHECKED_OUT: 'is-green',
  BOOKED: 'is-blue', OCCUPIED: 'is-blue', RESERVED: 'is-blue', CHECKED_IN: 'is-blue', IN_PROGRESS: 'is-blue',
  CLEANING: 'is-amber', PENDING: 'is-amber', DISABLED: 'is-red', OPEN: 'is-red', CANCELLED: 'is-red'
}
</script>
