<template>
  <section>
    <el-skeleton v-if="loading" :rows="4" animated />
    <template v-else>
      <p class="kicker">今日复习</p>
      <p class="lead keep-phrase">{{ todayLabel }}</p>
      <EmptyState v-if="overview && overview.questionTotal === 0" title="还没有错题" hint="可以先手工记一条，截图要等模型配置好。">
        <el-button type="primary" @click="$router.push('/questions/new')">录入一道错题</el-button>
      </EmptyState>
      <template v-else>
        <div class="hero-row">
          <div class="hero-copy">
            <p class="hero-num">{{ dueToday }}</p>
            <h1 class="keep-phrase">今天有 {{ dueToday }} 道题到期</h1>
            <p class="lead keep-phrase">今日到期 {{ dueToday }} 道 · 已复习 {{ reviewsToday }} 道</p>
          </div>
          <div>
            <ProgressRing :value="ringValue" :total="ringTotal" :size="112" center-label="已复习" />
            <p class="ring-caption keep-phrase">{{ ringCaption }}</p>
          </div>
        </div>
        <div class="stat-grid">
          <router-link class="stat-link" to="/questions?status=PENDING_CONFIRM">
            <StatCard label="待确认" :value="overview?.pendingConfirm ?? 0" tone="due" />
          </router-link>
          <StatCard label="已掌握" :value="overview?.mastered ?? 0" tone="accent" />
          <StatCard label="近 14 天客观正确率" :value="accuracy" />
        </div>
        <p v-if="error" class="note bad">{{ error }}</p>
        <div class="action-row">
          <el-button v-if="dueToday > 0" type="primary" @click="$router.push('/review')">开始复习</el-button>
          <el-button v-else type="primary" @click="$router.push('/questions')">去看看错题</el-button>
          <el-button @click="$router.push('/questions/new')">记错题</el-button>
        </div>
        <div v-if="masteredRecent.length > 0">
          <div class="section-head">
            <h2>最近掌握</h2>
            <router-link to="/questions?status=MASTERED">查看全部</router-link>
          </div>
          <div class="stack">
            <QuestionCard v-for="item in masteredRecent" :key="item.id" :item="item" @open="openItem" />
          </div>
        </div>
      </template>
    </template>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { api, http, messageOf } from "../api";
import EmptyState from "../components/EmptyState.vue";
import ProgressRing from "../components/ProgressRing.vue";
import QuestionCard from "../components/QuestionCard.vue";
import StatCard from "../components/StatCard.vue";
import { formatDateHeading } from "../labels";
import { useSession } from "../stores/session";

interface Overview {
  dueToday: number;
  reviewsToday: number;
  pendingConfirm: number;
  confirmed: number;
  mastered: number;
  questionTotal: number;
  objectiveAccuracy: number | null;
}

interface QuestionItem {
  id: string;
  stem: string;
  status: string;
  sceneName: string;
  questionType: string;
  demoMark: boolean;
  updatedAt?: string;
}

const router = useRouter();
const session = useSession();
const loading = ref(true);
const error = ref("");
const overview = ref<Overview | null>(null);
const masteredRecent = ref<QuestionItem[]>([]);
const todayLabel = computed(() => formatDateHeading(new Date(), session.user?.timezone || "Asia/Shanghai"));
const dueToday = computed(() => overview.value?.dueToday ?? 0);
const reviewsToday = computed(() => overview.value?.reviewsToday ?? 0);
const accuracy = computed(() => overview.value?.objectiveAccuracy == null ? "暂无" : `${Math.round(overview.value.objectiveAccuracy * 100)}%`);
const ringValue = computed(() => {
  if (dueToday.value === 0) return reviewsToday.value > 0 ? 1 : 0;
  return reviewsToday.value;
});
const ringTotal = computed(() => (dueToday.value === 0 ? 1 : dueToday.value));
const ringCaption = computed(() => {
  if (dueToday.value === 0 && reviewsToday.value === 0) return "今天没有到期题";
  if (dueToday.value === 0) return `${reviewsToday.value} / ${reviewsToday.value} 已复习`;
  return `${reviewsToday.value} / ${dueToday.value} 已复习`;
});

function openItem(id: string) {
  router.push(`/questions/${id}`);
}

onMounted(async () => {
  try {
    overview.value = await api(http.get("/api/stats/overview"));
  } catch (err) {
    error.value = messageOf(err);
  }
  try {
    const page = await api<{ items: QuestionItem[] }>(http.get("/api/questions", { params: { status: "MASTERED", page: 1, size: 3 } }));
    masteredRecent.value = page.items.slice(0, 3);
  } catch {
    masteredRecent.value = [];
  } finally {
    loading.value = false;
  }
});
</script>
