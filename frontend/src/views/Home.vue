<template>
  <section>
    <el-skeleton v-if="loading" :rows="4" animated />
    <template v-else>
      <p class="kicker">今日</p>
      <div class="hero-row">
        <div>
          <p class="hero-num">{{ overview?.dueToday ?? 0 }}</p>
          <h1>道题到期</h1>
          <p class="lead">待确认 {{ overview?.pendingConfirm ?? 0 }} · 已确认 {{ overview?.confirmed ?? 0 }}</p>
        </div>
        <ProgressRing :value="overview?.mastered ?? 0" :total="overview?.questionTotal ?? 0" :size="112" />
      </div>
      <div class="stat-grid">
        <StatCard label="待确认" :value="overview?.pendingConfirm ?? 0" tone="muted" />
        <StatCard label="已掌握" :value="overview?.mastered ?? 0" tone="accent" />
        <StatCard label="客观正确率" :value="accuracy" sub="客观作答" />
      </div>
      <p v-if="error" class="note bad">{{ error }}</p>
      <EmptyState v-if="overview && overview.questionTotal === 0" title="还没有错题" hint="可以先手工记一条，截图要等模型配置好。">
        <el-button type="primary" @click="$router.push('/questions/new')">录入一道错题</el-button>
      </EmptyState>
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
import EmptyState from "../components/EmptyState.vue";
import ProgressRing from "../components/ProgressRing.vue";
import StatCard from "../components/StatCard.vue";

const loading = ref(true);
const error = ref("");
const overview = ref<{ dueToday: number; pendingConfirm: number; confirmed: number; mastered: number; questionTotal: number; objectiveAccuracy: number | null } | null>(null);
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
