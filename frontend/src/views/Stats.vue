<template>
  <section>
    <p class="kicker">统计</p>
    <h1>最近的学习</h1>
    <el-skeleton v-if="loading" :rows="5" animated />
    <p v-else-if="error" class="note bad">{{ error }}</p>
    <template v-else>
      <div class="stat-line"><span>题目</span><strong>{{ overview?.questionTotal ?? 0 }}</strong></div>
      <div class="stat-line"><span>已掌握</span><strong>{{ overview?.mastered ?? 0 }}</strong></div>
      <div class="stat-line"><span>客观作答</span><strong>{{ overview?.objectiveCorrect ?? 0 }} / {{ overview?.objectiveAttempts ?? 0 }}</strong></div>
      <h2>十四个学习日</h2>
      <p v-if="trend.length === 0" class="empty">还没有作答。</p>
      <div v-for="point in trend" :key="point.date" class="stat-line">
        <span>{{ point.date.slice(5) }}</span>
        <div style="width:42%">
          <div class="bar"><span :style="{ width: bar(point) }"></span></div>
        </div>
        <strong>{{ point.objectiveCorrect }}/{{ point.objectiveAttempts }}</strong>
      </div>
      <h2>知识点</h2>
      <p v-if="knowledge.length === 0" class="empty">标注知识点并完成客观作答后，这里才有分布。</p>
      <div v-for="item in knowledge" :key="item.knowledgePointId" class="stat-line">
        <span>{{ item.name }}</span>
        <strong>{{ item.objectiveCorrect }}/{{ item.objectiveAttempts }}</strong>
      </div>
    </template>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { api, http, messageOf } from "../api";

const loading = ref(true);
const error = ref("");
const overview = ref<any>(null);
const trend = ref<any[]>([]);
const knowledge = ref<any[]>([]);
function bar(point: { objectiveAttempts: number }) {
  const max = Math.max(1, ...trend.value.map((item) => item.objectiveAttempts || 0));
  return `${Math.round(((point.objectiveAttempts || 0) / max) * 100)}%`;
}
onMounted(async () => {
  try {
    overview.value = await api(http.get("/api/stats/overview"));
    trend.value = await api(http.get("/api/stats/trend", { params: { days: 14 } }));
    knowledge.value = await api(http.get("/api/stats/knowledge"));
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    loading.value = false;
  }
});
</script>
