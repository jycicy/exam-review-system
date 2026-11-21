<template>
  <section>
    <el-skeleton v-if="loading" :rows="4" animated />
    <template v-else>
      <p class="kicker">今日</p>
      <p class="hero-num">{{ overview?.dueToday ?? 0 }}</p>
      <h1>道题到期</h1>
      <p class="lead">待确认 {{ overview?.pendingConfirm ?? 0 }} · 已确认 {{ overview?.confirmed ?? 0 }} · 客观正确率 {{ accuracy }}</p>
      <p v-if="error" class="note bad">{{ error }}</p>
      <p v-if="overview && overview.questionTotal === 0" class="empty">还没有错题。可以先手工记一条，截图要等模型配置好。</p>
      <div class="actions">
        <el-button type="primary" @click="$router.push('/review')">开始今日复习</el-button>
        <el-button @click="$router.push('/questions/new')">录入一道错题</el-button>
      </div>
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { api, http, messageOf } from "../api";

const loading = ref(true);
const error = ref("");
const overview = ref<{ dueToday: number; pendingConfirm: number; confirmed: number; questionTotal: number; objectiveAccuracy: number | null } | null>(null);
const accuracy = computed(() => overview.value?.objectiveAccuracy == null ? "暂无" : `${Math.round(overview.value.objectiveAccuracy * 100)}%`);

onMounted(async () => {
  try {
    overview.value = await api(http.get("/api/stats/overview"));
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    loading.value = false;
  }
});
</script>
