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
.stat-card { background: var(--paper); border: 1px solid var(--line); border-radius: var(--radius-card); padding: 16px; }
.stat-card-label { margin: 0 0 4px; font-size: var(--text-sm); color: var(--muted); }
.stat-card-value { margin: 0; font-size: var(--text-xl); line-height: 1.15; font-weight: 700; font-variant-numeric: tabular-nums; }
.stat-card-sub { margin: 4px 0 0; font-size: var(--text-xs); color: var(--muted); }
.tone-accent .stat-card-value { color: var(--accent); }
.tone-due .stat-card-value { color: var(--due); }
.tone-muted .stat-card-value { color: var(--muted); }
</style>
