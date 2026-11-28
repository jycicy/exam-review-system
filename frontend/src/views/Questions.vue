<template>
  <section>
    <div class="rowline" style="border:0;padding-top:0">
      <div>
        <p class="kicker">错题</p>
        <h1>我的错题</h1>
        <p class="lead">共 {{ total }} 道</p>
      </div>
    </div>
    <el-input v-model="keyword" placeholder="搜索题干关键词…" clearable style="margin-bottom:4px" />
    <div class="chip-row">
      <button v-for="opt in statusOptions" :key="opt.value" type="button" class="chip" :class="{ on: statusFilter === opt.value }" @click="selectStatus(opt.value)">{{ opt.label }}</button>
    </div>
    <el-skeleton v-if="loading && items.length === 0" :rows="5" animated />
    <p v-else-if="error" class="note bad">{{ error }}</p>
    <EmptyState v-else-if="items.length === 0" :title="emptyTitle" :hint="emptyHint" />
    <div v-else class="stack">
      <QuestionCard v-for="item in items" :key="item.id" :item="item" @open="openItem" />
    </div>
    <div v-if="hasMore" class="list-more">
      <el-button :loading="loading" @click="loadMore">加载更多</el-button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { api, http, messageOf } from "../api";
import EmptyState from "../components/EmptyState.vue";
import QuestionCard from "../components/QuestionCard.vue";

const router = useRouter();
const route = useRoute();
const loading = ref(true);
const error = ref("");
const items = ref<Array<{ id: string; stem: string; status: string; sceneName: string; questionType: string; demoMark: boolean }>>([]);
const keyword = ref("");
const statusFilter = ref("ALL");
const page = ref(1);
const total = ref(0);
const pageSize = 50;
const statusOptions = [
  { value: "ALL", label: "全部" },
  { value: "PENDING_CONFIRM", label: "待确认" },
  { value: "CONFIRMED", label: "已确认" },
  { value: "MASTERED", label: "已掌握" },
  { value: "ARCHIVED", label: "已归档" }
];
const hasMore = computed(() => items.value.length < total.value);
const emptyTitle = computed(() => (statusFilter.value === "ALL" && !keyword.value.trim() ? "这个列表还是空的" : "没有符合条件的错题"));
const emptyHint = computed(() => (statusFilter.value === "ALL" && !keyword.value.trim() ? "录入第一道错题，它会出现在这里。" : "换个关键词或筛选条件试试。"));

function readStatusFromQuery(): string {
  const raw = Array.isArray(route.query.status) ? route.query.status[0] : route.query.status;
  if (typeof raw === "string" && statusOptions.some((opt) => opt.value === raw)) return raw;
  return "ALL";
}

function selectStatus(value: string) {
  if (value === statusFilter.value) return;
  statusFilter.value = value;
  const query = { ...route.query };
  if (value === "ALL") delete query.status;
  else query.status = value;
  router.replace({ path: "/questions", query });
  void fetchPage(true);
}

function openItem(id: string) {
  router.push(`/questions/${id}`);
}

async function fetchPage(reset: boolean) {
  if (reset) {
    page.value = 1;
    items.value = [];
  }
  loading.value = true;
  error.value = "";
  try {
    const params: Record<string, string | number> = { page: page.value, size: pageSize };
    if (statusFilter.value !== "ALL") params.status = statusFilter.value;
    const word = keyword.value.trim();
    if (word) params.keyword = word;
    const result = await api<{ items: typeof items.value; total: number }>(http.get("/api/questions", { params }));
    total.value = result.total;
    items.value = reset ? result.items : [...items.value, ...result.items];
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    loading.value = false;
  }
}

function loadMore() {
  page.value += 1;
  void fetchPage(false);
}

let keywordTimer: ReturnType<typeof setTimeout> | undefined;
watch(keyword, () => {
  clearTimeout(keywordTimer);
  keywordTimer = setTimeout(() => { void fetchPage(true); }, 300);
});

watch(() => route.query.status, () => {
  const next = readStatusFromQuery();
  if (next === statusFilter.value) return;
  statusFilter.value = next;
  void fetchPage(true);
});

onMounted(() => {
  statusFilter.value = readStatusFromQuery();
  void fetchPage(true);
});
</script>
