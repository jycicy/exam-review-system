<template>
  <router-view v-if="plain" />
  <div v-else class="shell">
    <aside class="rail">
      <div class="brand">
        <span class="mark">错</span>
        <div><strong>错题复习</strong><small>客观题备考</small></div>
      </div>
      <router-link to="/">今日</router-link>
      <router-link to="/questions">错题</router-link>
      <router-link to="/questions/new">录入</router-link>
      <router-link to="/review">答题</router-link>
      <router-link to="/stats">统计</router-link>
      <router-link to="/plan">计划</router-link>
      <router-link to="/archive">归档</router-link>
      <router-link to="/notices">通知</router-link>
      <router-link v-if="session.isAdmin" to="/admin">管理</router-link>
      <div class="spacer"></div>
      <button type="button" @click="leave">退出</button>
    </aside>
    <div class="stage">
      <header class="topbar">
        <strong>{{ session.user?.username }}</strong>
        <router-link to="/notices">通知</router-link>
      </header>
      <main class="stage-main">
        <AiBanner />
        <router-view />
      </main>
    </div>
    <nav v-if="showTabs" class="tabbar">
      <router-link to="/">今日</router-link>
      <router-link to="/questions">错题</router-link>
      <router-link to="/questions/new">录入</router-link>
      <router-link to="/stats">统计</router-link>
      <router-link to="/settings">我的</router-link>
    </nav>
  </div>
</template>

<script setup lang="ts">
import { computed } from "vue";
import { useRoute, useRouter } from "vue-router";
import AiBanner from "./components/AiBanner.vue";
import { useSession } from "./stores/session";

const route = useRoute();
const router = useRouter();
const session = useSession();
const plain = computed(() => ["/login", "/register", "/password"].includes(route.path));
const showTabs = computed(() => {
  if (route.path === "/review" || route.path === "/admin") return false;
  return !(route.path.startsWith("/questions/") && route.path !== "/questions/new");
});

async function leave() {
  await session.logout();
  router.push("/login");
}
</script>
