<template>
  <div class="auth">
    <div>
      <p class="kicker">口令</p>
      <h1>先换掉初始口令。</h1>
      <p class="lead">至少 8 位，同时包含字母和数字。</p>
    </div>
    <form class="auth-panel" @submit.prevent="submit">
      <el-form label-position="top">
        <el-form-item label="原口令"><el-input v-model="oldPassword" type="password" show-password size="large" /></el-form-item>
        <el-form-item label="新口令"><el-input v-model="newPassword" type="password" show-password size="large" /></el-form-item>
      </el-form>
      <p class="hint">新口令至少 8 位，需要同时包含字母和数字。</p>
      <p v-if="error" class="note bad">{{ error }}</p>
      <div class="actions"><el-button type="primary" native-type="submit" :loading="loading">保存</el-button></div>
    </form>
  </div>
</template>

<script setup lang="ts">
import { ref } from "vue";
import { useRouter } from "vue-router";
import { messageOf } from "../api";
import { useSession } from "../stores/session";

const oldPassword = ref("");
const newPassword = ref("");
const error = ref("");
const loading = ref(false);
const session = useSession();
const router = useRouter();

async function submit() {
  loading.value = true;
  error.value = "";
  try {
    await session.changePassword(oldPassword.value, newPassword.value);
    router.push("/");
  } catch (err) {
    error.value = messageOf(err);
  } finally {
    loading.value = false;
  }
}
</script>
