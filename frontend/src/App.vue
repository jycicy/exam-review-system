<template>
  <router-view v-if="plain" />
  <div v-else class="shell" :class="{ 'has-tabs': showTabs, 'has-dock': hasDock }">
    <aside class="rail">
      <div class="brand">
        <span class="mark">错</span>
        <div><strong>错题复习</strong><small>客观题备考</small></div>
      </div>
      <router-link to="/"><el-icon class="glyph"><Calendar /></el-icon>今日</router-link>
      <router-link to="/questions"><el-icon class="glyph"><Notebook /></el-icon>错题</router-link>
      <router-link to="/questions/new"><el-icon class="glyph"><Plus /></el-icon>录入</router-link>
      <router-link to="/review"><el-icon class="glyph"><EditPen /></el-icon>答题</router-link>
      <router-link to="/stats"><el-icon class="glyph"><DataAnalysis /></el-icon>统计</router-link>
      <router-link to="/plan"><el-icon class="glyph"><List /></el-icon>计划</router-link>
      <router-link to="/archive"><el-icon class="glyph"><FolderOpened /></el-icon>归档</router-link>
      <router-link to="/notices"><el-icon class="glyph"><Bell /></el-icon>通知</router-link>
      <router-link v-if="session.isAdmin" to="/admin"><el-icon class="glyph"><Setting /></el-icon>管理</router-link>
      <div class="spacer"></div>
      <button type="button" class="rail-exit" @click="leave">退出</button>
    </aside>
    <div class="stage">
      <header class="topbar">
        <strong>{{ session.user?.username }}</strong>
        <router-link to="/notices">通知</router-link>
      </header>
      <main class="stage-main" :class="{ 'with-tabs': showTabs, 'with-dock': hasDock }">
        <AiBanner />
        <router-view />
      </main>
    </div>
    <nav v-if="showTabs" class="tabbar">
      <router-link to="/"><el-icon class="glyph"><Calendar /></el-icon>今日</router-link>
      <router-link to="/questions"><el-icon class="glyph"><Notebook /></el-icon>错题</router-link>
      <router-link to="/questions/new"><el-icon class="glyph"><Plus /></el-icon>录入</router-link>
      <router-link to="/stats"><el-icon class="glyph"><DataAnalysis /></el-icon>统计</router-link>
      <router-link to="/settings"><el-icon class="glyph"><User /></el-icon>我的</router-link>
    </nav>
  </div>
</template>

<script setup lang="ts">
import { computed } from "vue";
import { useRoute, useRouter } from "vue-router";
import { Bell, Calendar, DataAnalysis, EditPen, FolderOpened, List, Notebook, Plus, Setting, User } from "@element-plus/icons-vue";
import AiBanner from "./components/AiBanner.vue";
import { useSession } from "./stores/session";

const route = useRoute();
const router = useRouter();
const session = useSession();
const plain = computed(() => ["/login", "/register", "/password"].includes(route.path));
const showTabs = computed(() => {
  const path = route.path;
  if (path === "/review" || path === "/admin") return false;
  if (path.startsWith("/questions/")) return false;
  return true;
});
const hasDock = computed(() => route.path === "/review" || route.path.startsWith("/questions/"));

async function leave() {
  await session.logout();
  router.push("/login");
}
</script>
