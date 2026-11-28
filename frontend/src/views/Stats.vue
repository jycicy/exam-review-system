<template>
  <section>
    <p class="kicker">统计</p>
    <h1>学情统计</h1>
    <p class="lead">数据来自真实作答记录</p>
    <el-skeleton v-if="loading" :rows="5" animated />
    <p v-else-if="error" class="note bad">{{ error }}</p>
    <template v-else>
      <div class="stat-grid">
        <StatCard label="题目总数" :value="overview?.questionTotal ?? 0" />
        <StatCard label="已掌握" :value="overview?.mastered ?? 0" tone="accent" />
        <StatCard label="客观作答" :value="objectiveText" sub="正确 / 次数" />
      </div>
      <h2>正确率趋势</h2>
      <div v-if="trend.length > 0" ref="trendChartEl" class="chart"></div>
      <EmptyState v-else title="还没有作答" hint="完成客观作答后，这里会画出 14 天正确率趋势。" />
      <h2>知识点</h2>
      <div v-if="knowledge.length > 0" ref="knowledgeChartEl" class="chart"></div>
      <EmptyState v-else title="还没有知识点分布" hint="标注知识点并完成客观作答后，这里才有分布。" />
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from "vue";
import * as echarts from "echarts/core";
import { BarChart, LineChart } from "echarts/charts";
import { GridComponent, TooltipComponent } from "echarts/components";
import { CanvasRenderer } from "echarts/renderers";
import { api, http, messageOf } from "../api";
import EmptyState from "../components/EmptyState.vue";
import StatCard from "../components/StatCard.vue";

echarts.use([LineChart, BarChart, GridComponent, TooltipComponent, CanvasRenderer]);

const loading = ref(true);
const error = ref("");
const overview = ref<any>(null);
const trend = ref<any[]>([]);
const knowledge = ref<any[]>([]);
const trendChartEl = ref<HTMLDivElement | null>(null);
const knowledgeChartEl = ref<HTMLDivElement | null>(null);
const objectiveText = computed(() => `${overview.value?.objectiveCorrect ?? 0} / ${overview.value?.objectiveAttempts ?? 0}`);
let trendChart: ReturnType<typeof echarts.init> | null = null;
let knowledgeChart: ReturnType<typeof echarts.init> | null = null;

function accuracyRate(item: { objectiveCorrect: number; objectiveAttempts: number }): number | null {
  if (!item.objectiveAttempts) return null;
  return Math.round((item.objectiveCorrect / item.objectiveAttempts) * 100);
}

function initCharts() {
  if (trendChartEl.value && trend.value.length > 0) {
    trendChart = echarts.init(trendChartEl.value);
    const dates = trend.value.map((item) => String(item.date).slice(5));
    const rates = trend.value.map((item) => accuracyRate(item));
    const trendOption: any = {
      grid: { left: 36, right: 12, top: 12, bottom: 24 },
      tooltip: { trigger: "axis", valueFormatter: (v: any) => (v == null ? "无作答" : `${v}%`) },
      xAxis: { type: "category", data: dates, axisLabel: { color: "#6f6a63", fontSize: 11 }, axisLine: { lineStyle: { color: "#e6e2da" } }, axisTick: { show: false } },
      yAxis: { type: "value", min: 0, max: 100, axisLabel: { color: "#6f6a63", fontSize: 11, formatter: "{value}%" }, splitLine: { lineStyle: { color: "#ece8e1" } } },
      series: [{
        name: "正确率",
        type: "line",
        data: rates,
        smooth: true,
        symbol: "circle",
        symbolSize: 6,
        connectNulls: false,
        lineStyle: { color: "#1f5c49", width: 2 },
        itemStyle: { color: "#1f5c49" },
        areaStyle: { color: { type: "linear", x: 0, y: 0, x2: 0, y2: 1, colorStops: [{ offset: 0, color: "rgba(31,92,73,0.25)" }, { offset: 1, color: "rgba(31,92,73,0.02)" }] } }
      }]
    };
    trendChart.setOption(trendOption);
  }
  if (knowledgeChartEl.value && knowledge.value.length > 0) {
    knowledgeChart = echarts.init(knowledgeChartEl.value);
    const top = [...knowledge.value]
      .map((item) => ({ name: item.name, rate: accuracyRate(item) ?? 0, attempts: item.objectiveAttempts || 0 }))
      .sort((a, b) => b.attempts - a.attempts)
      .slice(0, 8)
      .reverse();
    const knowledgeOption: any = {
      grid: { left: 8, right: 44, top: 8, bottom: 8, containLabel: true },
      tooltip: { trigger: "item", formatter: (p: any) => `${p.name}：${p.value}%` },
      xAxis: { type: "value", min: 0, max: 100, axisLabel: { color: "#6f6a63", fontSize: 11, formatter: "{value}%" }, splitLine: { lineStyle: { color: "#ece8e1" } } },
      yAxis: { type: "category", data: top.map((item) => item.name), axisLabel: { color: "#1c1b19", fontSize: 12 }, axisLine: { show: false }, axisTick: { show: false } },
      series: [{
        type: "bar",
        data: top.map((item) => item.rate),
        barWidth: 12,
        itemStyle: {
          borderRadius: [0, 6, 6, 0],
          color: (params: any) => (params.value >= 80 ? "#1f5c49" : params.value >= 50 ? "#b4552d" : "#8d3b34")
        },
        label: { show: true, position: "right", formatter: "{c}%", color: "#6f6a63", fontSize: 11 }
      }]
    };
    knowledgeChart.setOption(knowledgeOption);
  }
}

function onResize() {
  trendChart?.resize();
  knowledgeChart?.resize();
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
  await nextTick();
  initCharts();
  window.addEventListener("resize", onResize);
});

onBeforeUnmount(() => {
  window.removeEventListener("resize", onResize);
  trendChart?.dispose();
  knowledgeChart?.dispose();
});
</script>
