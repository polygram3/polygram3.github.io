<script setup lang="ts">
withDefaults(defineProps<{ tone?: 'info' | 'error' | 'success'; role?: 'status' | 'alert' }>(), {
  tone: 'info',
  role: 'status',
})
</script>

<template>
  <p :class="['notice', tone]" :role="role"><slot /></p>
</template>

<style scoped>
.notice { border-radius: 12px; padding: 14px 16px; margin: 0; font-size: 14px; line-height: 1.5; }
.info { color: #285d82; background: #e9f1f7; }
.error { color: #a83e38; background: #fceae8; }
.success { color: #27735a; background: #e9f0ec; }
</style>
