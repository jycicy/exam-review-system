<template>
  <section>
    <div class="page-toolbar" style="align-items:flex-start">
      <div>
        <p class="kicker">通知</p>
        <h1>通知</h1>
      </div>
      <el-button @click="readAll">全部已读</el-button>
    </div>
    <p v-if="error" class="note bad">{{ error }}</p>
    <el-skeleton v-if="loading" :rows="4" animated />
    <EmptyState v-else-if="items.length === 0" title="没有通知" hint="系统提醒和公告会显示在这里。" />
    <div v-else class="stack">
      <article v-for="item in items" :key="item.id" class="card notice-card" @click="read(item)">
        <div class="notice-top">
          <h3>{{ item.title }}</h3>
          <span class="pill" :class="item.read ? 'quiet' : 'due'">{{ item.read ? "已读" : "未读" }}</span>
        </div>
        <p>{{ item.body }}</p>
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
  const page = await api<{ items: any[] }>(http.get("/api/notifications"));
  items.value = page.items;
}
async function read(item: any) {
  if (item.read) return;
  await api(http.post(`/api/notifications/${item.id}/read`));
  item.read = true;
}
async function readAll() {
  try { await api(http.post("/api/notifications/read-all")); await load(); } catch (err) { error.value = messageOf(err); }
}
onMounted(async () => { try { await load(); } catch (err) { error.value = messageOf(err); } finally { loading.value = false; } });
</script>
