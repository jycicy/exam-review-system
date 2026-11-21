<template>
  <section class="focus">
    <el-skeleton v-if="loading" :rows="6" animated />
    <p v-else-if="error" class="note bad">{{ error }}</p>
    <p v-else-if="items.length === 0" class="empty">今天没有到期的题。确认错题并生成计划后，会出现在这里。</p>
    <template v-else-if="current">
      <p class="kicker">答题</p>
      <h1 style="font-size:26px">{{ current.stem }}</h1>
      <div style="margin-top:18px">
        <button
          v-for="option in current.options"
          :key="option.key"
          type="button"
          class="choice"
          :class="{ on: picked(option.key) }"
          @click="toggle(option.key)"
        >{{ option.key }}　{{ option.text }}</button>
      </div>
      <label class="meta" style="display:flex;gap:8px;align-items:center;min-height:44px">
        <el-checkbox v-model="hintUsed">这次看过提示或讲解</el-checkbox>
      </label>
      <p v-if="result" class="note" :class="result.correct === 0 ? 'bad' : 'plain'">
        <strong>{{ resultTitle }}</strong>
        {{ resultText }}
      </p>
    </template>
    <div v-if="current" class="dock">
      <div class="dock-grid" v-if="current.hasStandardAnswer">
        <el-button @click="submitObjective('AGAIN')">不会</el-button>
        <el-button @click="submitObjective('HARD')">困难</el-button>
        <el-button type="primary" @click="submitObjective('GOOD')">记得并提交</el-button>
        <el-button @click="submitObjective('EASY')">很容易</el-button>
      </div>
      <div v-else class="dock-grid">
        <el-button @click="submitSelf('AGAIN')">完全不会</el-button>
        <el-button @click="submitSelf('HARD')">困难</el-button>
        <el-button type="primary" @click="submitSelf('GOOD')">记得</el-button>
        <el-button @click="submitSelf('EASY')">很容易</el-button>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { api, http, messageOf } from "../api";

const loading = ref(true);
const error = ref("");
const items = ref<any[]>([]);
const answer = ref("");
const multi = ref<string[]>([]);
const hintUsed = ref(false);
const result = ref<any>(null);
const current = computed(() => items.value[0]);
const resultTitle = computed(() => result.value?.replay ? "重复提交，没有再次计分" : result.value?.archived ? "已归档，记录仍保留" : result.value?.correct === 0 ? "答错了" : "已记下");
const resultText = computed(() => {
  if (!result.value) return "";
  const due = result.value.dueOn ? `下次 ${result.value.dueOn}，间隔 ${result.value.intervalDays} 天。` : "这次之后不再排期。";
  const answerText = result.value.standardAnswer ? `标准答案 ${result.value.standardAnswer}。` : "本题没有标准答案。";
  return due + answerText;
});

function picked(key: string) {
  return current.value?.questionType === "MULTIPLE" ? multi.value.includes(key) : answer.value === key;
}
function toggle(key: string) {
  if (current.value?.questionType === "MULTIPLE") {
    multi.value = multi.value.includes(key) ? multi.value.filter((item) => item !== key) : [...multi.value, key];
  } else {
    answer.value = key;
  }
}

async function load() {
  loading.value = true;
  try {
    items.value = await api(http.get("/api/review/today"));
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    loading.value = false;
  }
}

async function submit(mode: string, submitted?: string, selfRating?: string) {
  error.value = "";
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
  } catch (err) {
    error.value = messageOf(err);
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
onMounted(load);
</script>
