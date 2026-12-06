<template>
  <div class="ring" :style="{ width: size + 'px', height: size + 'px' }">
    <svg :width="size" :height="size" :viewBox="`0 0 ${size} ${size}`" aria-hidden="true">
      <circle class="ring-track" :cx="size / 2" :cy="size / 2" :r="radius" fill="none" :stroke-width="stroke" />
      <circle :cx="size / 2" :cy="size / 2" :r="radius" fill="none" :style="{ stroke: color }" :stroke-width="stroke" stroke-linecap="round" :stroke-dasharray="circumference" :stroke-dashoffset="offset" :transform="`rotate(-90 ${size / 2} ${size / 2})`" />
    </svg>
    <div class="ring-center">
      <strong>{{ percent }}%</strong>
      <small>{{ centerLabel }}</small>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from "vue";

const props = withDefaults(defineProps<{ value: number; total: number; size?: number; stroke?: number; centerLabel?: string; color?: string }>(), { size: 120, stroke: 10, centerLabel: "已掌握", color: "var(--accent)" });
const radius = computed(() => props.size / 2 - props.stroke / 2);
const circumference = computed(() => 2 * Math.PI * radius.value);
const percent = computed(() => (props.total > 0 ? Math.round((props.value / props.total) * 100) : 0));
const offset = computed(() => circumference.value * (1 - percent.value / 100));
</script>

<style scoped>
.ring { position: relative; flex: none; }
.ring-track { stroke: var(--well); }
.ring-center { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; }
.ring-center strong { font-size: var(--text-lg); font-weight: 700; line-height: 1; font-variant-numeric: tabular-nums; }
.ring-center small { margin-top: 4px; font-size: var(--text-xs); color: var(--muted); }
</style>
