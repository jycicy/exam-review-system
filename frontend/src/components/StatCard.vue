<template>
  <div class="stat-card" :class="tone ? `tone-${tone}` : ''">
    <p class="stat-card-label">{{ label }}</p>
    <p class="stat-card-value">{{ value }}</p>
    <p v-if="sub" class="stat-card-sub">{{ sub }}</p>
  </div>
</template>

<script setup lang="ts">
defineProps<{ label: string; value: string | number; sub?: string; tone?: "accent" | "due" | "muted" }>();
</script>

<style scoped>
.stat-card { background: var(--paper); border: 1px solid var(--line); border-radius: var(--radius); padding: 14px; box-shadow: var(--shadow); }
.stat-card-label { margin: 0 0 4px; font-size: 12px; color: var(--muted); }
.stat-card-value { margin: 0; font-size: 26px; line-height: 1.1; font-weight: 620; }
.stat-card-sub { margin: 4px 0 0; font-size: 12px; color: var(--muted); }
.tone-accent .stat-card-value { color: var(--accent); }
.tone-due .stat-card-value { color: var(--due); }
.tone-muted .stat-card-value { color: var(--muted); }
</style>
