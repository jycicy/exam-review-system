<template>
  <section>
    <p class="kicker">我的</p>
    <h1>{{ session.user?.username }}</h1>
    <p v-if="error" class="note bad">{{ error }}</p>
    <p v-if="serverMessage" class="note">{{ serverMessage }}</p>

    <div class="card settings-block">
      <h2>账号信息</h2>
      <p class="lead">时区 {{ timezone }}。注册后不能改，避免换时区重复计分。</p>
      <el-form v-if="native" label-position="top" style="margin-top:16px" @submit.prevent="saveServer">
        <el-form-item label="服务器地址">
          <el-input v-model="serverUrl" placeholder="http://192.168.1.8:43121" />
        </el-form-item>
        <p class="hint">手机上的 localhost 是手机自己，不是电脑。模拟器用 10.0.2.2，真机用电脑的局域网地址。模型密钥只放在服务器上。</p>
        <el-button type="primary" native-type="submit" :loading="checking">保存并测试连接</el-button>
      </el-form>
    </div>

    <div class="card settings-block">
      <h2>学习场景</h2>
      <el-form label-position="top">
        <el-form-item label="当前场景">
          <el-select v-model="sceneId" style="width:100%">
            <el-option v-for="scene in scenes" :key="scene.id" :label="scene.name" :value="scene.id" />
          </el-select>
        </el-form-item>
        <el-button type="primary" @click="save">保存场景</el-button>
      </el-form>
    </div>

    <div class="card settings-block">
      <h2>常用入口</h2>
      <router-link class="rowline" to="/plan"><span>复习计划</span><span class="meta">打开</span></router-link>
      <router-link class="rowline" to="/archive"><span>掌握归档</span><span class="meta">打开</span></router-link>
      <router-link class="rowline" to="/notices"><span>通知</span><span class="meta">打开</span></router-link>
      <router-link class="rowline" to="/password"><span>修改口令</span><span class="meta">打开</span></router-link>
      <router-link v-if="session.isAdmin" class="rowline" to="/admin"><span>管理</span><span class="meta">打开</span></router-link>
    </div>

    <div class="card settings-block">
      <h2>退出</h2>
      <button type="button" class="text-danger" @click="leave">退出登录</button>
    </div>
  </section>
</template>

<script setup lang="ts">
import { onMounted, ref } from "vue";
import { useRouter } from "vue-router";
import { api, http, messageOf, setApiBase } from "../api";
import { isNativeApp, saveNativeServerUrl } from "../native";
import { normalizeServerUrl, readStoredServerUrl } from "../server";
import { useSession } from "../stores/session";

const session = useSession();
const router = useRouter();
const scenes = ref<Array<{ id: string; name: string }>>([]);
const sceneId = ref(session.user?.sceneId || "2");
const timezone = ref(session.user?.timezone || "Asia/Shanghai");
const error = ref("");
const native = isNativeApp();
const serverUrl = ref(readStoredServerUrl());
const serverMessage = ref("");
const checking = ref(false);

async function saveServer() {
  checking.value = true;
  serverMessage.value = "";
  error.value = "";
  try {
    const origin = normalizeServerUrl(serverUrl.value);
    const response = await fetch(`${origin}/api/system/health`, { method: "GET" });
    if (!response.ok) throw new Error("服务器有响应，但健康检查没有通过");
    await saveNativeServerUrl(origin);
    setApiBase(origin);
    serverUrl.value = origin;
    serverMessage.value = "已连上这台服务器。登录后看到的是该服务器上的账号和错题。";
  } catch (err) {
    error.value = err instanceof Error && !("response" in err) ? err.message : "连不上这台服务器。请核对地址、端口，以及手机和电脑是否在同一网络。";
  } finally {
    checking.value = false;
  }
}

async function leave() {
  await session.logout();
  router.replace("/login");
}

async function save() {
  try {
    const user = await api<any>(http.put("/api/me/scene", { sceneId: sceneId.value }));
    session.user = user;
  } catch (err) {
    error.value = messageOf(err);
  }
}
onMounted(async () => { scenes.value = await api(http.get("/api/scenes")); });
</script>
