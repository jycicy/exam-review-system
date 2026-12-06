<template>
  <p v-if="text" class="note" :class="kind">
    <strong>{{ title }}</strong>
    {{ text }}
  </p>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { api, http } from "../api";
import { aiHeadline } from "../labels";

const title = ref("");
const text = ref("");
const kind = ref("");

onMounted(async () => {
  try {
    const status = await api<{ llmMode: string; embeddingMode: string; embeddingSemantic: boolean; message: string }>(http.get("/api/system/status"));
    // Healthy state stays off screen; only demo / unconfigured / degraded states announce themselves.
    if (status.llmMode === "real" && status.embeddingSemantic) return;
    title.value = aiHeadline(status);
    text.value = status.message;
    kind.value = status.llmMode === "real" ? "plain" : "";
  } catch {
    title.value = "智能服务未连接";
    text.value = "手工录入和复习仍然可用。未完成的调用不会显示成识别成功。";
  }
});
</script>
