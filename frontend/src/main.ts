import { createApp } from "vue";
import { createPinia } from "pinia";
import ElementPlus from "element-plus";
import zhCn from "element-plus/es/locale/lang/zh-cn";
import "element-plus/dist/index.css";
import App from "./App.vue";
import router from "./router";
import "./styles.css";
import { setApiBase } from "./api";
import { bootNativeShell, hydrateNativeSession, loadNativeServerUrl } from "./native";

try {
  const server = await loadNativeServerUrl();
  if (server) setApiBase(server);
  await hydrateNativeSession();
  await bootNativeShell();
} catch (err) {
  console.warn("native boot", err);
}

createApp(App).use(createPinia()).use(router).use(ElementPlus, { locale: zhCn }).mount("#app");
