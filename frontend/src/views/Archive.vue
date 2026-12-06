<template>
  <div v-loading="loading">
    <h1>掌握归档</h1>
    <p class="muted">归档只改变状态，不删除题目和作答。</p>
    <el-alert v-if="error" :title="error" type="error" :closable="false" />
    <el-empty v-if="!loading && items.length === 0" description="还没有掌握归档">
      <el-button @click="$router.push('/review')">去复习</el-button>
    </el-empty>
    <div v-for="item in items" :key="item.id" class="rowline">
      <div class="row-main">{{ item.stem }}</div>
      <el-button @click="restore(item)">恢复到复习</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { api, http, messageOf } from "../api";

const loading = ref(true);
const error = ref("");
const items = ref<any[]>([]);

async function load() {
  const page = await api<{ items: any[] }>(http.get("/api/questions", { params: { status: "MASTERED", size: 50 } }));
  items.value = page.items;
}
async function restore(item: any) {
  const detail = await api<any>(http.get(`/api/questions/${item.id}`));
  try {
    await api(http.post(`/api/questions/${item.id}/restore`, { version: detail.version }));
    await load();
  } catch (err) {
    error.value = messageOf(err);
  }
}
onMounted(async () => {
  try { await load(); } catch (err) { error.value = messageOf(err); } finally { loading.value = false; }
});
</script>
