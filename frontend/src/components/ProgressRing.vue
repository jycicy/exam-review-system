<template>
  <div class="ring" :style="{ width: size + 'px', height: size + 'px' }">
    <svg :width="size" :height="size" :viewBox="`0 0 ${size} ${size}`">
      <circle :cx="size / 2" :cy="size / 2" :r="radius" fill="none" stroke="#ece8e1" :stroke-width="stroke" />
      <circle :cx="size / 2" :cy="size / 2" :r="radius" fill="none" :stroke="color" :stroke-width="stroke" stroke-linecap="round" :stroke-dasharray="circumference" :stroke-dashoffset="offset" :transform="`rotate(-90 ${size / 2} ${size / 2})`" />
    </svg>
    <div class="ring-center">
      <strong>{{ percent }}%</strong>
      <small>{{ centerLabel }}</small>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed } from "vue";

const props = withDefaults(defineProps<{ value: number; total: number; size?: number; stroke?: number; centerLabel?: string; color?: string }>(), { size: 120, stroke: 10, centerLabel: "已掌握", color: "#1f5c49" });
const radius = computed(() => props.size / 2 - props.stroke / 2);
const circumference = computed(() => 2 * Math.PI * radius.value);
const percent = computed(() => (props.total > 0 ? Math.round((props.value / props.total) * 100) : 0));
const offset = computed(() => circumference.value * (1 - percent.value / 100));
</script>

<style scoped>
.ring { position: relative; flex: none; }
.ring-center { position: absolute; inset: 0; display: flex; flex-direction: column; align-items: center; justify-content: center; }
.ring-center strong { font-size: 22px; font-weight: 620; line-height: 1; }
.ring-center small { margin-top: 4px; font-size: 12px; color: var(--muted); }
</style>
