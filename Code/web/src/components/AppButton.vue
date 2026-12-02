<script setup lang="ts">
withDefaults(defineProps<{ disabled?: boolean; type?: 'button' | 'submit'; variant?: 'primary' | 'text' }>(), {
  disabled: false,
  type: 'button',
  variant: 'primary',
})
</script>

<template>
  <button :type="type" :disabled="disabled" :class="['app-button', variant]">
    <slot />
  </button>
</template>

<style scoped>
.app-button { min-height: 56px; border-radius: 16px; padding: 0 22px; font-family: inherit; font-size: 15px; font-weight: 600; line-height: 1.3; cursor: pointer; }
.primary { background: var(--action); color: var(--on-action); border: 1px solid var(--action); }
.primary:hover:not(:disabled) { background: #0c3432; }
.text { background: transparent; color: var(--action); border: 0; min-height: 48px; padding-inline: 0; text-align: left; }
.app-button:disabled { cursor: not-allowed; opacity: .52; }
.app-button:focus-visible { outline: 3px solid var(--focus); outline-offset: 3px; }
</style>
