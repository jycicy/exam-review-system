<template>
  <div class="empty-state">
    <div class="empty-icon">
      <slot name="icon"><el-icon :size="28"><Document /></el-icon></slot>
    </div>
    <p class="empty-title">{{ title }}</p>
    <p v-if="hint" class="empty-hint">{{ hint }}</p>
    <div v-if="$slots.default" class="empty-action"><slot /></div>
  </div>
</template>

<script setup lang="ts">
import { Document } from "@element-plus/icons-vue";

defineProps<{ title: string; hint?: string }>();
</script>

<style scoped>
.empty-state { text-align: center; padding: 40px 16px; color: var(--muted); }
.empty-icon { color: var(--muted); margin-bottom: 12px; }
.empty-title { margin: 0; font-size: var(--text-md); font-weight: 600; color: var(--ink); }
.empty-hint { margin: 8px 0 0; font-size: var(--text-sm); line-height: 1.6; }
.empty-action { margin-top: 16px; }
</style>
