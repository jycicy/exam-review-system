<template>
  <section>
    <p class="kicker">归档</p>
    <h1>掌握归档</h1>
    <p class="lead">归档只改变状态，不删除题目和作答。</p>
    <p v-if="error" class="note bad">{{ error }}</p>
    <el-skeleton v-if="loading" :rows="4" animated />
    <EmptyState v-else-if="items.length === 0" title="还没有掌握归档" hint="连续答对并达到归档条件后，题目会出现在这里。" />
    <div v-else class="stack" style="margin-top:16px">
      <article v-for="item in items" :key="item.id" class="card archive-card">
        <div>
          <h3>{{ item.stem }}</h3>
          <p class="meta">{{ item.sceneName || "未选择场景" }}</p>
        </div>
        <el-button @click="restore(item)">恢复到复习</el-button>
      </article>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { api, http, messageOf } from "../api";
import EmptyState from "../components/EmptyState.vue";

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
