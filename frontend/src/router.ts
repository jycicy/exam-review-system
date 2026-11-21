import { createRouter, createWebHistory } from "vue-router";
import { useSession } from "./stores/session";

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: "/login", component: () => import("./views/Login.vue"), meta: { public: true } },
    { path: "/register", component: () => import("./views/Register.vue"), meta: { public: true } },
    { path: "/password", component: () => import("./views/Password.vue") },
    { path: "/", component: () => import("./views/Home.vue") },
    { path: "/questions", component: () => import("./views/Questions.vue") },
    { path: "/questions/new", component: () => import("./views/QuestionEdit.vue") },
    { path: "/questions/:id", component: () => import("./views/QuestionEdit.vue") },
    { path: "/review", component: () => import("./views/Review.vue") },
    { path: "/plan", component: () => import("./views/Plan.vue") },
    { path: "/stats", component: () => import("./views/Stats.vue") },
    { path: "/archive", component: () => import("./views/Archive.vue") },
    { path: "/notices", component: () => import("./views/Notices.vue") },
    { path: "/settings", component: () => import("./views/Settings.vue") },
    { path: "/admin", component: () => import("./views/Admin.vue"), meta: { admin: true } }
  ]
});

router.beforeEach(async (to) => {
  const session = useSession();
  if (!session.ready) await session.restore();
  if (!to.meta.public && !session.user) return "/login";
  if (session.user?.mustChangePassword && to.path !== "/password") return "/password";
  if (to.meta.admin && !session.isAdmin) return "/";
  if (to.meta.public && session.user && !session.user.mustChangePassword) return "/";
  return true;
});

export default router;
