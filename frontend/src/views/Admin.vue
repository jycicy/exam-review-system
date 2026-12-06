<template>
  <div class="admin-wrap">
    <h1>内容与审计</h1>
    <p v-if="error" class="note bad">{{ error }}</p>
    <el-skeleton v-if="loading" :rows="6" animated />
    <template v-else>
    <el-tabs v-model="tab">
      <el-tab-pane label="场景" name="scene">
        <p v-if="scenes.length === 0" class="empty">没有场景</p>
        <div v-for="scene in scenes" :key="scene.id" class="rowline">
          <span class="row-title">{{ scene.name }}</span>
          <span class="meta">{{ scene.code }}</span>
          <span class="pill" :class="scene.enabled ? 'good' : 'quiet'">{{ scene.enabled ? "启用" : "停用" }}</span>
        </div>
      </el-tab-pane>
      <el-tab-pane label="知识点" name="kp">
        <p v-if="points.length === 0" class="empty">没有知识点</p>
        <div v-for="point in points" :key="point.id" class="rowline">
          <span class="row-title">{{ point.name }}</span>
          <span class="meta">{{ point.code }}</span>
        </div>
      </el-tab-pane>
      <el-tab-pane label="题库" name="bank">
        <el-form label-position="top">
          <el-input v-model="bank.stem" type="textarea" placeholder="自拟题干，请标注演示数据" />
          <el-input v-model="bank.answer" placeholder="标准答案，例如 B" class="mt-8" />
          <el-button class="mt-8" @click="saveBank">加入可信题库</el-button>
        </el-form>
        <div v-for="item in banks" :key="item.id" class="rowline">
          <span class="row-main">{{ item.stem }}</span>
          <span class="meta">答案 <strong>{{ item.standardAnswer }}</strong></span>
        </div>
      </el-tab-pane>
      <el-tab-pane label="知识文档" name="doc">
        <el-input v-model="docTitle" placeholder="文档标题" />
        <el-upload :show-file-list="false" :http-request="uploadDoc" accept=".txt,.md" class="my-8">
          <el-button>上传 txt / md 并排队索引</el-button>
        </el-upload>
        <p v-if="docs.length === 0" class="empty">还没有授权文档。扫描版 PDF 不支持。</p>
        <div v-for="doc in docs" :key="doc.id" class="rowline items-start">
          <div class="row-main">
            <p class="meta meta-row">
              <span class="row-title">{{ doc.title }}</span>
              <span>{{ doc.status }}</span>
              <span>切片 <strong>{{ doc.chunkCount }}</strong></span>
            </p>
            <p class="meta">{{ doc.embeddingProvider || "尚未写入向量" }} {{ doc.errorMessage }}</p>
          </div>
          <el-button @click="reindex(doc.id)">重建索引</el-button>
          <el-button type="danger" @click="removeDoc(doc.id)">删除并同步向量</el-button>
        </div>
        <h3>索引任务</h3>
        <p v-if="tasks.length === 0" class="empty">没有任务</p>
        <div v-for="task in tasks" :key="task.id" class="rowline">
          <span class="row-title">{{ task.action }}</span>
          <span class="meta">{{ task.status }}</span>
          <span class="meta">{{ task.errorMessage }}</span>
        </div>
      </el-tab-pane>
      <el-tab-pane label="审计" name="audit">
        <p v-if="audits.length === 0" class="empty">没有审计</p>
        <div v-for="row in audits" :key="row.id" class="rowline">
          <span class="row-title">{{ row.action }}</span>
          <span class="meta row-main">{{ row.detail }}</span>
        </div>
      </el-tab-pane>
      <el-tab-pane label="通知" name="notice">
        <el-input v-model="notice.title" placeholder="标题" />
        <el-input v-model="notice.body" type="textarea" placeholder="正文" class="mt-8" />
        <el-button class="mt-8" @click="sendNotice">发给全部启用用户</el-button>
      </el-tab-pane>
    </el-tabs>
    </template>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from "vue";
import type { UploadRequestOptions } from "element-plus";
import { api, http, messageOf } from "../api";

const loading = ref(true);
const error = ref("");
const tab = ref("scene");
const scenes = ref<any[]>([]);
const points = ref<any[]>([]);
const banks = ref<any[]>([]);
const docs = ref<any[]>([]);
const tasks = ref<any[]>([]);
const audits = ref<any[]>([]);
const docTitle = ref("自拟时态笔记");
const bank = reactive({ stem: "【演示数据·自拟】The committee ___ the plan yesterday.", answer: "B" });
const notice = reactive({ title: "复习提醒", body: "今天有到期错题时，打开今日复习。" });

async function load() {
  scenes.value = await api(http.get("/api/admin/scenes"));
  points.value = await api(http.get("/api/admin/knowledge-points"));
  banks.value = await api(http.get("/api/admin/bank-questions"));
  docs.value = await api(http.get("/api/admin/documents"));
  tasks.value = await api(http.get("/api/admin/index-tasks"));
  const page = await api<{ items: any[] }>(http.get("/api/admin/audit"));
  audits.value = page.items;
}
async function saveBank() {
  try {
    await api(http.post("/api/admin/bank-questions", {
      sceneId: "2", questionType: "SINGLE", stem: bank.stem,
      options: [{ key: "A", text: "approve" }, { key: "B", text: "approved" }, { key: "C", text: "approves" }, { key: "D", text: "approving" }],
      standardAnswer: bank.answer, analysis: "自拟例句，yesterday 对应过去式。", enabled: true, knowledgePointIds: ["201"]
    }));
    await load();
  } catch (err) { error.value = messageOf(err); }
}
async function uploadDoc(options: UploadRequestOptions) {
  const body = new FormData();
  body.append("file", options.file);
  try {
    await api(http.post(`/api/admin/documents?sceneId=2&title=${encodeURIComponent(docTitle.value)}`, body));
    await load();
  } catch (err) { error.value = messageOf(err); }
}
async function reindex(id: string) { try { await api(http.post(`/api/admin/documents/${id}/reindex`)); await load(); } catch (err) { error.value = messageOf(err); } }
async function removeDoc(id: string) { try { await api(http.delete(`/api/admin/documents/${id}`)); await load(); } catch (err) { error.value = messageOf(err); } }
async function sendNotice() { try { await api(http.post("/api/admin/notifications", notice)); error.value = ""; } catch (err) { error.value = messageOf(err); } }
onMounted(async () => { try { await load(); } catch (err) { error.value = messageOf(err); } finally { loading.value = false; } });
</script>
