<template>
  <section>
    <p class="kicker">计划</p>
    <h1>复习计划</h1>
    <div class="page-toolbar">
      <el-button type="primary" :loading="creating" @click="generate">为已确认题目生成计划</el-button>
    </div>
    <p v-if="error" class="note bad">{{ error }}</p>
    <el-skeleton v-if="loading" :rows="4" animated />
    <EmptyState v-else-if="items.length === 0" title="还没有计划" hint="确认错题后，可以为它们生成复习计划。" />
    <div v-else class="stack">
      <article v-for="item in items" :key="item.id" class="card plan-card">
        <div>
          <h3 class="keep-phrase">到期 {{ item.dueOn }}</h3>
          <p class="meta keep-phrase">间隔 {{ item.intervalDays }} 天 · 简易度 {{ item.easeFactor }}</p>
        </div>
        <span class="pill" :class="item.archived ? 'quiet' : ''">{{ item.archived ? "已归档，记录仍保留" : statusLabel(item.status) }}</span>
      </article>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { api, http, messageOf } from "../api";
import EmptyState from "../components/EmptyState.vue";
import { statusLabel } from "../labels";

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
