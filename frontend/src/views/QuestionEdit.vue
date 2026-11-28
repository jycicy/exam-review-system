<template>
  <section class="focus">
    <p class="kicker">{{ id ? "校正" : "录入" }}</p>
    <h1>{{ id ? "核对这道题" : "记下一道错题" }}</h1>
    <div class="steps">
      <span class="step" :class="stepClass(0)">1 填写</span>
      <span class="step" :class="stepClass(1)">2 校正</span>
      <span class="step" :class="stepClass(2)">3 确认</span>
    </div>
    <el-skeleton v-if="loading" :rows="6" animated />
    <template v-else>
      <p v-if="error" class="note bad">{{ error }}</p>
      <p v-if="id && detail?.parseNote" class="note">{{ detail.parseNote }}</p>
      <div v-if="!id" class="file-row" style="margin:16px 0">
        <template v-if="native">
          <button type="button" @click="pickImage('camera')">拍照</button>
          <button type="button" @click="pickImage('photos')">相册</button>
        </template>
        <template v-else>
          <label>拍照<input type="file" accept="image/*" capture="environment" @change="onFile" /></label>
          <label>相册<input type="file" accept="image/png,image/jpeg,image/webp" @change="onFile" /></label>
        </template>
      </div>
      <button v-if="previewUrl" type="button" class="thumb" @click="lightbox = true">
        <img :src="previewUrl" alt="题目截图" />
      </button>
      <el-form label-position="top">
        <el-form-item label="场景">
          <el-select v-model="form.sceneId" style="width:100%" @change="loadPoints">
            <el-option v-for="scene in scenes" :key="scene.id" :label="scene.name" :value="scene.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="题型">
          <el-radio-group v-model="form.questionType">
            <el-radio-button value="SINGLE">单选</el-radio-button>
            <el-radio-button value="MULTIPLE">多选</el-radio-button>
            <el-radio-button value="JUDGE">判断</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="题干"><el-input v-model="form.stem" type="textarea" :rows="4" /></el-form-item>
        <el-form-item v-if="form.questionType !== 'JUDGE'" label="选项">
          <div v-for="(option, index) in form.options" :key="index" style="display:grid;grid-template-columns:64px 1fr;gap:8px;margin-bottom:8px">
            <el-input v-model="option.key" />
            <el-input v-model="option.text" />
          </div>
        </el-form-item>
        <el-form-item label="标准答案，可留空">
          <el-input v-model="form.standardAnswer" placeholder="单选 A，多选 A,C，判断 T 或 F" />
        </el-form-item>
        <el-form-item v-if="id && detail?.answerEvidence" label="答案依据">
          <el-input :model-value="detail.answerEvidence" type="textarea" readonly />
        </el-form-item>
        <el-form-item label="我的分析"><el-input v-model="form.userAnalysis" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <div v-if="id" style="margin-top:8px">
        <h2>知识点</h2>
        <el-checkbox-group v-model="selectedKnowledge" class="tag-check">
          <el-checkbox v-for="point in points" :key="point.id" :value="point.id">{{ point.name }}</el-checkbox>
        </el-checkbox-group>
        <el-button style="margin-top:8px" @click="saveTags">保存标注</el-button>
        <h2>讲解</h2>
        <el-button :loading="explaining" @click="explain">按知识库摘录</el-button>
        <p v-if="explanation" class="quote">{{ explanation.content }}</p>
        <p v-else class="empty">还没有讲解。</p>
        <article v-for="cite in explanation?.citations || []" :key="cite.chromaId" class="cite-card">
          <div><h3>{{ cite.documentTitle || "切片" }}</h3><p class="quote">{{ cite.quote }}</p></div>
        </article>
        <el-button @click="loadSimilar">同类题</el-button>
        <p v-if="similarLoaded && similar.length === 0" class="empty">没有可推荐的同类题。</p>
        <p v-for="item in similar" :key="item.source + item.id" class="meta">{{ item.source === "BANK" ? "题库" : "我的题" }} · {{ item.stem }}</p>
      </div>
    </template>
    <div class="dock">
      <div class="dock-inner">
        <template v-if="!id">
          <div class="dock-main">
            <el-button type="primary" :loading="saving" @click="save">保存</el-button>
          </div>
        </template>
        <template v-else-if="pendingConfirm">
          <div class="dock-main">
            <el-button type="primary" :loading="saving || confirming" :disabled="!form.stem.trim()" @click="saveAndConfirm">保存并确认 → 进入复习计划</el-button>
          </div>
          <div class="dock-sub" style="grid-template-columns:1fr">
            <el-button :loading="saving" :disabled="confirming" @click="save">保存校正</el-button>
          </div>
        </template>
        <template v-else>
          <div class="dock-main">
            <el-button type="primary" :loading="saving" @click="save">保存</el-button>
          </div>
          <div class="dock-sub" style="grid-template-columns:1fr">
            <el-button @click="$router.push('/questions')">返回</el-button>
          </div>
        </template>
      </div>
    </div>
    <div v-if="lightbox && previewUrl" class="lightbox" @click="lightbox = false">
      <img :src="previewUrl" alt="题目截图预览" />
    </div>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, reactive, ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import type { UploadRequestOptions } from "element-plus";
import { Camera, CameraResultType, CameraSource } from "@capacitor/camera";
import { api, http, messageOf } from "../api";
import { emptyOptions } from "../labels";
import { isNativeApp } from "../native";

const route = useRoute();
const router = useRouter();
const id = ref(typeof route.params.id === "string" ? route.params.id : "");
const loading = ref(false);
const saving = ref(false);
const confirming = ref(false);
const explaining = ref(false);
const error = ref("");
const scenes = ref<Array<{ id: string; name: string }>>([]);
const points = ref<Array<{ id: string; name: string }>>([]);
const selectedKnowledge = ref<string[]>([]);
const detail = ref<any>(null);
const explanation = ref<any>(null);
const similar = ref<any[]>([]);
const similarLoaded = ref(false);
const previewUrl = ref("");
const lightbox = ref(false);
const objectUrl = ref("");
const form = reactive({ sceneId: "2", questionType: "SINGLE", stem: "", options: emptyOptions("SINGLE"), standardAnswer: "", userAnalysis: "" });
const native = isNativeApp();
const pendingConfirm = computed(() => detail.value?.status === "PENDING_CONFIRM");
const stepIndex = computed(() => {
  if (!id.value) return 0;
  const status = detail.value?.status;
  if (!status || status === "PENDING_CONFIRM" || status === "PARSING") return 1;
  return 2;
});
function stepClass(i: number) {
  if (i < stepIndex.value) return "done";
  if (i === stepIndex.value) return "on";
  return "";
}

function clearPreview() {
  if (objectUrl.value) {
    URL.revokeObjectURL(objectUrl.value);
    objectUrl.value = "";
  }
  previewUrl.value = "";
}

function setObjectPreview(url: string) {
  clearPreview();
  objectUrl.value = url;
  previewUrl.value = url;
}

async function loadScenes() {
  scenes.value = await api(http.get("/api/scenes"));
}

async function loadPoints() {
  points.value = await api(http.get("/api/knowledge-points", { params: { sceneId: form.sceneId } }));
}

async function loadAttachment() {
  if (!id.value || !detail.value?.attachment) return;
  try {
    const response = await http.get(`/api/questions/${id.value}/attachment`, { responseType: "blob" });
    setObjectPreview(URL.createObjectURL(response.data));
  } catch {
    // 没有可读图片时不展示占位图
  }
}

async function load() {
  similar.value = [];
  similarLoaded.value = false;
  if (!id.value) {
    detail.value = null;
    explanation.value = null;
    selectedKnowledge.value = [];
    clearPreview();
    await loadScenes();
    await loadPoints();
    return;
  }
  loading.value = true;
  try {
    detail.value = await api(http.get(`/api/questions/${id.value}`));
    form.sceneId = detail.value.sceneId;
    form.questionType = detail.value.questionType;
    form.stem = detail.value.stem;
    form.options = detail.value.options?.length ? detail.value.options : emptyOptions(form.questionType);
    form.standardAnswer = detail.value.standardAnswer || "";
    form.userAnalysis = detail.value.userAnalysis || "";
    selectedKnowledge.value = (detail.value.knowledgePoints || []).map((item: { id: string }) => item.id);
    explanation.value = detail.value.latestExplanation;
    await loadScenes();
    await loadPoints();
    await loadAttachment();
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    loading.value = false;
  }
}

async function save(): Promise<boolean> {
  saving.value = true;
  error.value = "";
  try {
    const payload = { ...form, demoMark: form.stem.includes("演示数据") };
    if (!id.value) {
      const created = await api<any>(http.post("/api/questions", payload));
      id.value = created.id;
      detail.value = created;
      await router.replace(`/questions/${created.id}`);
    } else {
      detail.value = await api(http.put(`/api/questions/${id.value}`, { ...payload, version: detail.value.version }));
    }
    return true;
  } catch (err) {
    error.value = `保存失败：${messageOf(err)}`;
    return false;
  } finally {
    saving.value = false;
  }
}

async function confirmQuestion(): Promise<boolean> {
  confirming.value = true;
  try {
    detail.value = await api(http.post(`/api/questions/${id.value}/confirm`, { version: detail.value.version }));
    error.value = "";
    return true;
  } catch (err) {
    error.value = `题目已保存，但确认失败：${messageOf(err)}`;
    return false;
  } finally {
    confirming.value = false;
  }
}

async function saveAndConfirm() {
  if (!form.stem.trim()) {
    error.value = "请先填写题干，再确认题目";
    return;
  }
  const saved = await save();
  if (!saved) return;
  const confirmed = await confirmQuestion();
  if (confirmed) router.push("/plan");
}

async function saveTags() {
  try {
    detail.value = await api(http.put(`/api/questions/${id.value}/knowledge`, { version: detail.value.version, knowledgePointIds: selectedKnowledge.value }));
  } catch (err) {
    error.value = messageOf(err);
  }
}

async function explain() {
  explaining.value = true;
  try {
    explanation.value = await api(http.post(`/api/questions/${id.value}/explain`));
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    explaining.value = false;
  }
}

async function loadSimilar() {
  try {
    similar.value = await api(http.get(`/api/questions/${id.value}/similar`));
    similarLoaded.value = true;
  } catch (err) {
    error.value = messageOf(err);
  }
}

async function pickImage(source: "camera" | "photos") {
  try {
    const photo = await Camera.getPhoto({
      source: source === "camera" ? CameraSource.Camera : CameraSource.Photos,
      resultType: CameraResultType.Base64,
      quality: 80,
      width: 1600,
      correctOrientation: true,
      allowEditing: false
    });
    if (!photo.base64String) return;
    const mime = photo.format === "png" ? "image/png" : photo.format === "webp" ? "image/webp" : "image/jpeg";
    const binary = atob(photo.base64String);
    const bytes = new Uint8Array(binary.length);
    for (let i = 0; i < binary.length; i += 1) bytes[i] = binary.charCodeAt(i);
    if (bytes.byteLength > 5 * 1024 * 1024) {
      error.value = "图片超过 5MB，请换一张较小的照片";
      return;
    }
    const file = new File([bytes], `capture.${photo.format || "jpeg"}`, { type: mime });
    setObjectPreview(URL.createObjectURL(file));
    await upload({ file } as UploadRequestOptions);
  } catch (err) {
    const text = err instanceof Error ? err.message : "";
    if (/cancel/i.test(text)) return;
    if (/denied|permission/i.test(text)) {
      error.value = "没有相机或相册权限。可以到系统设置里打开，也可以改为手工填写。";
      return;
    }
    error.value = "没有读到图片。可以重试，或改为手工填写。未配置模型时不会假装识别成功。";
  }
}
function onFile(event: Event) {
  const file = (event.target as HTMLInputElement).files?.[0];
  if (!file) return;
  setObjectPreview(URL.createObjectURL(file));
  upload({ file } as UploadRequestOptions);
}
async function upload(options: UploadRequestOptions) {
  const body = new FormData();
  body.append("file", options.file);
  try {
    const created = await api<any>(http.post(`/api/questions/screenshot?sceneId=${form.sceneId}`, body));
    id.value = created.id;
    await router.replace(`/questions/${created.id}`);
    await load();
  } catch (err) {
    error.value = messageOf(err);
  }
}

watch(() => route.params.id, (value) => {
  const next = typeof value === "string" ? value : "";
  if (next === id.value) return;
  id.value = next;
  void load();
});

onMounted(load);
onUnmounted(clearPreview);
</script>

<style scoped>
.thumb {
  display: block;
  width: 100%;
  padding: 0;
  border: 0;
  background: transparent;
  text-align: left;
}
</style>
