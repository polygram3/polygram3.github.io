<script setup lang="ts">
defineProps<{
  id: string
  label: string
  modelValue: string
  type?: 'email' | 'password' | 'text'
  autocomplete?: string
  disabled?: boolean
}>()
const emit = defineEmits<{ 'update:modelValue': [value: string] }>()
</script>

<template>
  <div class="field">
    <label :for="id">{{ label }}</label>
    <input
      :id="id"
      :type="type ?? 'text'"
      :value="modelValue"
      :autocomplete="autocomplete"
      :disabled="disabled"
      required
      @input="emit('update:modelValue', ($event.target as HTMLInputElement).value)"
    />
  </div>
</template>

<style scoped>
.field { display: grid; gap: 10px; }
label { color: var(--ink); font-size: 14px; font-weight: 600; }
input { width: 100%; min-height: 56px; box-sizing: border-box; border-radius: 12px; border: 1px solid var(--border); background: var(--surface); color: var(--ink); padding: 14px 16px; font: inherit; }
input:focus-visible { outline: 2px solid var(--focus); outline-offset: 1px; }
input:disabled { opacity: .6; }
</style>
