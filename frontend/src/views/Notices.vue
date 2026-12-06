<template>
  <div v-loading="loading">
    <div class="page-head"><h1>通知</h1><el-button @click="readAll">全部已读</el-button></div>
    <el-alert v-if="error" :title="error" type="error" :closable="false" />
    <el-empty v-if="!loading && items.length === 0" description="没有通知" />
    <div v-for="item in items" :key="item.id" class="rowline" tabindex="0" @click="read(item)" @keydown.enter="read(item)">
      <strong class="row-title">{{ item.title }}</strong>
      <span v-if="!item.read" class="pill">未读</span>
      <p class="notice-body">{{ item.body }}</p>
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
  const page = await api<{ items: any[] }>(http.get("/api/notifications"));
  items.value = page.items;
}
async function read(item: any) {
  await api(http.post(`/api/notifications/${item.id}/read`));
  item.read = true;
}
async function readAll() {
  try { await api(http.post("/api/notifications/read-all")); await load(); } catch (err) { error.value = messageOf(err); }
}
onMounted(async () => { try { await load(); } catch (err) { error.value = messageOf(err); } finally { loading.value = false; } });
</script>
