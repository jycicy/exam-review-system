const STORAGE_KEY = "examreview.apiBase";

export function normalizeServerUrl(raw: string): string {
  const text = raw.trim();
  if (!text) {
    throw new Error("请填写服务器地址");
  }
  let url: URL;
  try {
    url = new URL(text);
  } catch {
    throw new Error("地址需要以 http:// 或 https:// 开头，并包含主机和端口");
  }
  if (url.protocol !== "http:" && url.protocol !== "https:") {
    throw new Error("只接受 http 或 https");
  }
  if (!url.hostname) {
    throw new Error("缺少主机名");
  }
  if (url.username || url.password) {
    throw new Error("不要把账号或口令写进地址");
  }
  if (url.pathname !== "/" && url.pathname !== "") {
    throw new Error("只填写到端口，不要带路径。接口固定在 /api");
  }
  return url.origin;
}

export function readStoredServerUrl(): string {
  try {
    return localStorage.getItem(STORAGE_KEY) || "";
  } catch {
    return "";
  }
}

export function writeStoredServerUrl(origin: string) {
  localStorage.setItem(STORAGE_KEY, origin);
}

export function clearStoredServerUrl() {
  localStorage.removeItem(STORAGE_KEY);
}

export function isLoopbackHost(hostname: string): boolean {
  const host = hostname.toLowerCase();
  return host === "localhost" || host === "127.0.0.1" || host === "::1" || host === "10.0.2.2";
}
