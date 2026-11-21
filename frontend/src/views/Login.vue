<template>
  <div class="auth">
    <div>
      <p class="kicker">备考错题</p>
      <h1>把错过的题，按记得的节奏再遇见。</h1>
      <p class="lead">英语客观题。没有配置生成模型时，页面会直接说明，不会假装已经识别成功。</p>
    </div>
    <form class="auth-panel" @submit.prevent="submit">
      <el-form label-position="top">
        <el-form-item label="用户名"><el-input v-model="username" size="large" /></el-form-item>
        <el-form-item label="口令"><el-input v-model="password" type="password" show-password size="large" /></el-form-item>
        <el-form-item v-if="native" label="服务器地址">
          <el-input v-model="serverUrl" size="large" placeholder="http://192.168.1.8:43121" />
        </el-form-item>
      </el-form>
      <p v-if="native" class="meta">真机不要填 localhost。模拟器填 http://10.0.2.2:43121，真机填电脑的局域网地址。当前演示包允许 HTTP，正式包应使用 HTTPS。</p>
      <p v-if="error" class="note bad">{{ error }}</p>
      <div class="actions">
        <el-button type="primary" native-type="submit" :loading="loading">登录</el-button>
      </div>
      <p class="lead" style="margin-top:16px">还没有账号？<router-link to="/register">注册</router-link></p>
    </form>
  </div>
</template>

<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import { messageOf, setApiBase } from "../api";
import { isNativeApp, saveNativeServerUrl } from "../native";
import { normalizeServerUrl, readStoredServerUrl } from "../server";
import { useSession } from "../stores/session";

const username = ref("");
const password = ref("");
const serverUrl = ref(readStoredServerUrl());
const native = isNativeApp();
const error = ref("");
const loading = ref(false);
const router = useRouter();
const session = useSession();

async function submit() {
  error.value = "";
  loading.value = true;
  try {
    if (native) {
      const origin = normalizeServerUrl(serverUrl.value);
      await saveNativeServerUrl(origin);
      setApiBase(origin);
    }
    await session.login(username.value.trim(), password.value);
    router.push(session.user?.mustChangePassword ? "/password" : "/");
  } catch (err) {
    error.value = err instanceof Error && !("isAxiosError" in err) ? err.message : messageOf(err);
  } finally {
    loading.value = false;
  }
}
</script>
