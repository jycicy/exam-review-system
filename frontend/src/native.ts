import { App } from "@capacitor/app";
import { Capacitor } from "@capacitor/core";
import { Keyboard, KeyboardResize } from "@capacitor/keyboard";
import { Preferences } from "@capacitor/preferences";
import { StatusBar, Style } from "@capacitor/status-bar";
import { readStoredServerUrl, writeStoredServerUrl } from "./server";

const ACCESS = "examreview.accessToken";
const REFRESH = "examreview.refreshToken";
const SERVER = "examreview.apiBase";

export function isNativeApp(): boolean {
  return Capacitor.isNativePlatform();
}

export async function loadNativeServerUrl(): Promise<string> {
  if (!isNativeApp()) {
    return "";
  }
  const stored = await Preferences.get({ key: SERVER });
  const value = stored.value || readStoredServerUrl();
  if (value) {
    writeStoredServerUrl(value);
  }
  return value;
}

export async function saveNativeServerUrl(origin: string) {
  writeStoredServerUrl(origin);
  if (isNativeApp()) {
    await Preferences.set({ key: SERVER, value: origin });
  }
}

export async function hydrateNativeSession() {
  if (!isNativeApp()) {
    return;
  }
  const access = await Preferences.get({ key: ACCESS });
  const refresh = await Preferences.get({ key: REFRESH });
  if (access.value) {
    sessionStorage.setItem("accessToken", access.value);
  }
  if (refresh.value) {
    localStorage.setItem("refreshToken", refresh.value);
  }
}

export async function persistNativeSession(accessToken: string, refreshToken: string) {
  if (!isNativeApp()) {
    return;
  }
  await Preferences.set({ key: ACCESS, value: accessToken });
  await Preferences.set({ key: REFRESH, value: refreshToken });
}

export async function clearNativeSession() {
  sessionStorage.removeItem("accessToken");
  localStorage.removeItem("refreshToken");
  if (!isNativeApp()) {
    return;
  }
  await Preferences.remove({ key: ACCESS });
  await Preferences.remove({ key: REFRESH });
}

async function nativeStep(label: string, action: () => Promise<unknown>) {
  try {
    await action();
  } catch (err) {
    console.warn(label, err);
  }
}

export async function bootNativeShell() {
  if (!isNativeApp()) {
    return;
  }
  await nativeStep("statusBar", async () => {
    await StatusBar.setOverlaysWebView({ overlay: false });
    await StatusBar.setStyle({ style: Style.Light });
    await StatusBar.setBackgroundColor({ color: "#f4f3f0" });
  });
  // Android 的 Keyboard.setResizeMode 在当前插件里未实现。软键盘高度由 Activity 的 adjustResize 处理。
  if (Capacitor.getPlatform() === "ios") {
    await nativeStep("keyboard", () => Keyboard.setResizeMode({ mode: KeyboardResize.Body }));
  }
  await nativeStep("backButton", () =>
    App.addListener("backButton", ({ canGoBack }) => {
      if (canGoBack || window.history.length > 1) {
        window.history.back();
        return;
      }
      void App.exitApp();
    })
  );
}
