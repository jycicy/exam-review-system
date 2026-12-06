<template>
  <section>
    <div class="page-head">
      <h1>全部记录</h1>
    </div>
    <el-input v-model="keyword" placeholder="搜索题干" clearable />
    <div class="chip-row">
      <button v-for="opt in statusOptions" :key="opt.value" type="button" class="chip" :class="{ on: statusFilter === opt.value }" @click="statusFilter = opt.value">{{ opt.label }}</button>
    </div>
    <el-skeleton v-if="loading" animated>
      <template #template>
        <el-skeleton-item variant="rect" class="skel-qcard" />
        <el-skeleton-item variant="rect" class="skel-qcard" />
        <el-skeleton-item variant="rect" class="skel-qcard" />
      </template>
    </el-skeleton>
    <p v-else-if="error" class="note bad">{{ error }}</p>
    <EmptyState v-else-if="filtered.length === 0" :title="emptyTitle" :hint="emptyHint">
      <el-button v-if="items.length === 0" type="primary" @click="$router.push('/questions/new')">录入一道错题</el-button>
      <el-button v-else @click="keyword = ''; statusFilter = 'ALL'">清除筛选</el-button>
    </EmptyState>
    <div v-else class="stack">
      <QuestionCard v-for="item in filtered" :key="item.id" :item="item" @open="openItem" />
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { api, http, messageOf } from "../api";
import EmptyState from "../components/EmptyState.vue";
import QuestionCard from "../components/QuestionCard.vue";

const router = useRouter();
const loading = ref(true);
const error = ref("");
const items = ref<Array<{ id: string; stem: string; status: string; sceneName: string; questionType: string; demoMark: boolean }>>([]);
const keyword = ref("");
const statusFilter = ref("ALL");
const statusOptions = [
  { value: "ALL", label: "全部" },
  { value: "PENDING_CONFIRM", label: "待确认" },
  { value: "CONFIRMED", label: "已确认" },
  { value: "MASTERED", label: "已掌握" },
  { value: "ARCHIVED", label: "已归档" }
];
const filtered = computed(() => {
  const kw = keyword.value.trim();
  return items.value.filter((item) => {
    if (statusFilter.value !== "ALL" && item.status !== statusFilter.value) return false;
    if (kw && !item.stem.includes(kw)) return false;
    return true;
  });
});
const emptyTitle = computed(() => (items.value.length === 0 ? "这个列表还是空的" : "没有符合条件的错题"));
const emptyHint = computed(() => (items.value.length === 0 ? "录入第一道错题，它会出现在这里。" : "换个关键词或筛选条件试试。"));

function openItem(id: string) {
  router.push(`/questions/${id}`);
}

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
