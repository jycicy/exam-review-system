<template>
  <div class="auth">
    <div>
      <p class="kicker">注册</p>
      <h1>建立一个只属于你的错题本。</h1>
      <p class="lead">时区在注册时确定，之后不能修改，避免换时区重复计分。</p>
    </div>
    <form class="auth-panel" @submit.prevent="submit">
      <el-form label-position="top">
        <el-form-item label="用户名"><el-input v-model="username" size="large" /></el-form-item>
        <p class="hint">用户名 3 到 32 位，只能使用字母、数字或下划线。</p>
        <el-form-item label="口令"><el-input v-model="password" type="password" show-password size="large" /></el-form-item>
        <p class="hint">口令至少 8 位，需要同时包含字母和数字。</p>
        <el-form-item label="时区"><el-input v-model="timezone" size="large" /></el-form-item>
      </el-form>
      <p v-if="error" class="note bad">{{ error }}</p>
      <div class="actions"><el-button type="primary" native-type="submit" :loading="loading">注册并进入</el-button></div>
      <p class="lead" style="margin-top:16px">已有账号？<router-link to="/login">登录</router-link></p>
    </form>
  </div>
</template>

<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import { messageOf } from "../api";
import { useSession } from "../stores/session";

const username = ref("");
const password = ref("");
const timezone = ref("Asia/Shanghai");
const error = ref("");
const loading = ref(false);
const router = useRouter();
const session = useSession();

async function submit() {
  error.value = "";
  loading.value = true;
  try {
    await session.register(username.value.trim(), password.value, timezone.value.trim());
    router.push("/");
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    loading.value = false;
  }
}
</script>
