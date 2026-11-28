<template>
  <section class="focus">
    <el-skeleton v-if="loading" :rows="6" animated />
    <p v-else-if="error && items.length === 0" class="note bad">{{ error }}</p>
    <EmptyState v-else-if="!loading && items.length === 0" title="今天没有到期的题" hint="确认错题并生成计划后，会出现在这里。" />
    <EmptyState v-else-if="finished" title="今天到期的题已经复习完" hint="可以回到首页看看进度，或去错题本里继续整理。">
      <el-button type="primary" @click="$router.push('/')">返回首页</el-button>
    </EmptyState>
    <template v-else-if="current">
      <p class="kicker keep-phrase">复习中 · {{ currentIndex }} / {{ items.length }}</p>
      <p v-if="currentType" class="meta">{{ currentType }}</p>
      <h1 style="font-size:26px">{{ current.stem }}</h1>
      <div style="margin-top:18px">
        <button
          v-for="option in current.options"
          :key="option.key"
          type="button"
          class="choice"
          :class="choiceClass(option.key)"
          :disabled="Boolean(result)"
          @click="toggle(option.key)"
        ><span v-if="picked(option.key)" class="choice-check">✓</span>{{ option.key }}　{{ option.text }}</button>
      </div>
      <label v-if="!result" class="meta" style="display:flex;gap:8px;align-items:center;min-height:44px">
        <el-checkbox v-model="hintUsed">这次看过提示或讲解</el-checkbox>
      </label>
      <div v-if="result" ref="resultEl">
        <p class="note" :class="result.correct === 0 ? 'bad' : 'plain'">
          <strong>{{ resultTitle }}</strong>
          {{ resultAnswer }}
        </p>
        <p class="next-card">{{ nextReview }}</p>
        <p v-if="explanationText" class="quote">{{ explanationText }}</p>
      </div>
      <p v-if="error" class="note bad">{{ error }}</p>
    </template>
    <div v-if="current && !finished" class="dock">
      <div class="dock-inner">
        <template v-if="result">
          <div class="dock-main">
            <el-button type="primary" @click="goNext">下一题</el-button>
          </div>
        </template>
        <template v-else-if="current.hasStandardAnswer">
          <div class="dock-main">
            <el-button type="primary" :loading="submitting" @click="submitObjective('GOOD')">记得并提交</el-button>
          </div>
          <div class="dock-sub">
            <el-button :disabled="submitting" @click="submitObjective('AGAIN')">忘了</el-button>
            <el-button :disabled="submitting" @click="submitObjective('HARD')">模糊</el-button>
            <el-button :disabled="submitting" @click="submitObjective('EASY')">太简单</el-button>
          </div>
        </template>
        <template v-else>
          <div class="dock-main">
            <el-button type="primary" :loading="submitting" @click="submitSelf('GOOD')">记得</el-button>
          </div>
          <div class="dock-sub">
            <el-button :disabled="submitting" @click="submitSelf('AGAIN')">忘了</el-button>
            <el-button :disabled="submitting" @click="submitSelf('HARD')">模糊</el-button>
            <el-button :disabled="submitting" @click="submitSelf('EASY')">太简单</el-button>
          </div>
        </template>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref, watch } from "vue";
import { api, http, messageOf } from "../api";
import EmptyState from "../components/EmptyState.vue";
import { typeFullLabel } from "../labels";

const loading = ref(true);
const submitting = ref(false);
const error = ref("");
const items = ref<any[]>([]);
const cursor = ref(0);
const finished = ref(false);
const answer = ref("");
const multi = ref<string[]>([]);
const hintUsed = ref(false);
const result = ref<any>(null);
const detail = ref<any>(null);
const resultEl = ref<HTMLElement | null>(null);
const current = computed(() => items.value[cursor.value]);
const currentIndex = computed(() => cursor.value + 1);
const currentType = computed(() => current.value?.questionType ? typeFullLabel(current.value.questionType) : "");
const resultTitle = computed(() => result.value?.replay ? "重复提交，没有再次计分" : result.value?.archived ? "已归档，记录仍保留" : result.value?.correct === 0 ? "答错了" : "已记下");
const resultAnswer = computed(() => {
  if (!result.value) return "";
  return result.value.standardAnswer ? `标准答案 ${result.value.standardAnswer}。` : "本题没有标准答案。";
});
const nextReview = computed(() => {
  if (!result.value) return "";
  return result.value.dueOn ? `下次复习：${result.value.dueOn} · 间隔 ${result.value.intervalDays} 天` : "这次之后不再排期";
});
const explanationText = computed(() => {
  const analysis = typeof detail.value?.userAnalysis === "string" ? detail.value.userAnalysis.trim() : "";
  const explain = typeof detail.value?.latestExplanation?.content === "string" ? detail.value.latestExplanation.content.trim() : "";
  return analysis || explain || "";
});

function standardKeys(): string[] {
  if (!result.value?.standardAnswer) return [];
  return String(result.value.standardAnswer).split(/[,，]/).map((item: string) => item.trim()).filter(Boolean);
}

function picked(key: string) {
  return current.value?.questionType === "MULTIPLE" ? multi.value.includes(key) : answer.value === key;
}

function choiceClass(key: string) {
  if (!result.value) return picked(key) ? "on" : "";
  const keys = standardKeys();
  if (keys.length > 0) {
    if (keys.includes(key)) return "correct";
    if (picked(key)) return "wrong";
    return "";
  }
  return picked(key) ? "on" : "";
}

function toggle(key: string) {
  if (result.value) return;
  if (current.value?.questionType === "MULTIPLE") {
    multi.value = multi.value.includes(key) ? multi.value.filter((item) => item !== key) : [...multi.value, key];
  } else {
    answer.value = key;
  }
}

function resetAnswer() {
  answer.value = "";
  multi.value = [];
  hintUsed.value = false;
  result.value = null;
  error.value = "";
}

async function loadDetail(questionId?: string) {
  detail.value = null;
  if (!questionId) return;
  try {
    detail.value = await api(http.get(`/api/questions/${questionId}`));
  } catch {
    detail.value = null;
  }
}

async function load() {
  loading.value = true;
  try {
    items.value = await api(http.get("/api/review/today"));
    cursor.value = 0;
    finished.value = false;
    resetAnswer();
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    loading.value = false;
  }
}

async function submit(mode: string, submitted?: string, selfRating?: string) {
  error.value = "";
  submitting.value = true;
  try {
    result.value = await api(http.post("/api/review/submit", {
      scheduleId: current.value.scheduleId,
      sessionId: current.value.sessionId,
      version: current.value.version,
      idempotencyKey: `web-${current.value.scheduleId}-${Date.now()}`,
      mode,
      answer: submitted,
      selfRating,
      hintUsed: hintUsed.value
    }));
    current.value.version = result.value.version;
    await nextTick();
    resultEl.value?.scrollIntoView({ behavior: "smooth", block: "nearest" });
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    submitting.value = false;
  }
}

function submitObjective(rating: string) {
  const value = current.value.questionType === "MULTIPLE" ? [...multi.value].sort().join(",") : answer.value;
  if (!value) {
    error.value = "先选择一个选项";
    return;
  }
  submit("OBJECTIVE", value, rating);
}

function submitSelf(rating: string) { submit("SELF", undefined, rating); }

function goNext() {
  if (cursor.value + 1 >= items.value.length) {
    finished.value = true;
    resetAnswer();
    return;
  }
  cursor.value += 1;
  resetAnswer();
}

watch(current, (item) => {
  if (item?.questionId) void loadDetail(item.questionId);
}, { immediate: true });

onMounted(load);
</script>

<style scoped>
.choice-check { color: var(--accent); font-weight: 700; }
.choice[disabled] { cursor: default; }
</style>
