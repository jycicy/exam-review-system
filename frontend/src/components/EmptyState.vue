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
.empty-state { text-align: center; padding: 36px 16px; color: var(--muted); }
.empty-icon { color: var(--accent); opacity: 0.7; margin-bottom: 10px; }
.empty-title { margin: 0; font-size: 15px; color: var(--ink); }
.empty-hint { margin: 6px 0 0; font-size: 13px; }
.empty-action { margin-top: 16px; }
</style>
