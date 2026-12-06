<template>
  <article class="qcard" tabindex="0" @click="$emit('open', item.id)" @keydown.enter="$emit('open', item.id)">
    <div class="qcard-main">
      <h3>{{ item.stem }}</h3>
      <p class="meta meta-row">
        <span>{{ item.sceneName || "未选择场景" }}</span>
        <span>{{ typeLabel(item.questionType) }}</span>
        <span v-if="item.demoMark">演示数据</span>
      </p>
    </div>
    <span class="pill" :class="pillClass">{{ statusLabel(item.status) }}</span>
  </article>
</template>

<script setup lang="ts">
import { computed } from "vue";
import { statusLabel, typeLabel } from "../labels";

const props = defineProps<{ item: { id: string; stem: string; status: string; sceneName?: string; questionType: string; demoMark?: boolean } }>();
defineEmits<{ open: [id: string] }>();

const pillClass = computed(() => {
  if (props.item.status === "MASTERED") return "good";
  if (props.item.status === "CONFIRMED") return "";
  return "quiet";
});
</script>

<style scoped>
.qcard { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; background: var(--paper); border: 1px solid var(--line); border-radius: var(--radius-card); padding: 16px; cursor: pointer; }
.qcard:hover { border-color: var(--line-strong); }
.qcard h3 { margin: 0 0 4px; font-size: var(--text-md); font-weight: 600; line-height: 1.45; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; overflow-wrap: break-word; }
.qcard-main { min-width: 0; }
</style>
