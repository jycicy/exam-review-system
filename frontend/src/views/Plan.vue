<template>
  <div v-loading="loading">
    <h1>复习计划</h1>
    <el-button type="primary" :loading="creating" @click="generate">为已确认题目生成计划</el-button>
    <el-alert v-if="error" :title="error" type="error" :closable="false" />
    <el-empty v-if="!loading && items.length === 0" description="还没有计划" />
    <div v-for="item in items" :key="item.id" class="rowline">
      <div>到期 {{ item.dueOn }} · 间隔 {{ item.intervalDays }} 天 · 简易度 {{ item.easeFactor }}</div>
      <div class="muted">状态 {{ item.status }} <span v-if="item.archived">· 已归档，记录仍保留</span></div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { api, http, messageOf } from "../api";

const loading = ref(true);
const creating = ref(false);
const error = ref("");
const items = ref<any[]>([]);

async function load() {
  items.value = await api(http.get("/api/review/plan"));
}
async function generate() {
  creating.value = true;
  error.value = "";
  try {
    await api(http.post("/api/review/plans", {}));
    await load();
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    creating.value = false;
  }
}
onMounted(async () => {
  try { await load(); } catch (err) { error.value = messageOf(err); } finally { loading.value = false; }
});
</script>
