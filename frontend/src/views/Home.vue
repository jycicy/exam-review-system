<template>
  <section>
    <el-skeleton v-if="loading" animated>
      <template #template>
        <div class="skel-hero">
          <div class="skel-hero-main">
            <el-skeleton-item variant="rect" class="skel-num" />
            <el-skeleton-item variant="text" class="skel-line" />
          </div>
          <el-skeleton-item variant="circle" class="skel-ring" />
        </div>
        <div class="stat-grid">
          <el-skeleton-item variant="rect" class="skel-card" />
          <el-skeleton-item variant="rect" class="skel-card" />
        </div>
        <el-skeleton-item variant="rect" class="skel-action" />
      </template>
    </el-skeleton>
    <template v-else>
      <div class="hero-row">
        <div class="hero-main">
          <p class="hero-num">{{ overview?.dueToday ?? 0 }}</p>
          <h1>道题到期</h1>
          <p class="meta meta-row">
            <span>待确认 <strong>{{ overview?.pendingConfirm ?? 0 }}</strong></span>
            <span>已确认 <strong>{{ overview?.confirmed ?? 0 }}</strong></span>
          </p>
        </div>
        <ProgressRing :value="overview?.mastered ?? 0" :total="overview?.questionTotal ?? 0" :size="112" />
      </div>
      <div class="stat-grid">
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
