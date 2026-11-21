<template>
  <section>
    <div class="rowline" style="border:0;padding-top:0">
      <div>
        <p class="kicker">错题</p>
        <h1>全部记录</h1>
      </div>
    </div>
    <el-skeleton v-if="loading" :rows="5" animated />
    <p v-else-if="error" class="note bad">{{ error }}</p>
    <p v-else-if="items.length === 0" class="empty">这个列表还是空的。</p>
    <article v-for="item in items" :key="item.id" class="rowline" @click="$router.push(`/questions/${item.id}`)">
      <div>
        <h3>{{ item.stem }}</h3>
        <p class="meta">{{ item.sceneName }} · {{ typeLabel(item.questionType) }}<span v-if="item.demoMark"> · 演示数据</span></p>
      </div>
      <span class="pill" :class="{ quiet: item.status !== 'PENDING_CONFIRM' }">{{ statusLabel(item.status) }}</span>
    </article>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { api, http, messageOf } from "../api";
import { statusLabel, typeLabel } from "../labels";

const loading = ref(true);
const error = ref("");
const items = ref<Array<{ id: string; stem: string; status: string; sceneName: string; questionType: string; demoMark: boolean }>>([]);

onMounted(async () => {
  try {
    const page = await api<{ items: typeof items.value }>(http.get("/api/questions", { params: { page: 1, size: 50 } }));
    items.value = page.items;
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    loading.value = false;
  }
});
</script>
