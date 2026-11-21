import axios, { type AxiosError } from "axios";
import { readStoredServerUrl } from "./server";
import { isNativeApp } from "./native";

export interface ApiBody<T> {
  code: number;
  message: string;
  data: T;
}

let apiBase = "";

export function setApiBase(origin: string) {
  apiBase = origin.replace(/\/+$/, "");
}

export function activeApiBase(): string {
  if (apiBase) return apiBase;
  if (isNativeApp()) return readStoredServerUrl();
  return "";
}

function resolveUrl(path: string): string {
  const base = activeApiBase();
  if (!base) return path;
  return `${base}${path.startsWith("/") ? path : `/${path}`}`;
}

export const http = axios.create({ baseURL: "", timeout: 20000 });

http.interceptors.request.use((config) => {
  const base = activeApiBase();
  if (base) {
    config.baseURL = base;
  }
  const token = sessionStorage.getItem("accessToken");
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

let refreshing: Promise<string | null> | null = null;

http.interceptors.response.use(
  (response) => response,
  async (error: AxiosError<ApiBody<unknown>>) => {
    const status = error.response?.status;
    const url = error.config?.url || "";
    if (status === 401 && !url.includes("/api/auth/") && error.config && !error.config.headers["X-Retry"]) {
      const next = await refreshAccess();
      if (next && error.config) {
        error.config.headers.Authorization = `Bearer ${next}`;
        error.config.headers["X-Retry"] = "1";
        return http.request(error.config);
      }
    }
    return Promise.reject(error);
  }
);

export async function refreshAccess(): Promise<string | null> {
  if (refreshing) return refreshing;
  const refreshToken = localStorage.getItem("refreshToken");
  if (!refreshToken) return null;
  refreshing = axios
    .post<ApiBody<{ accessToken: string; refreshToken: string }>>(resolveUrl("/api/auth/refresh"), { refreshToken })
    .then((response) => {
      sessionStorage.setItem("accessToken", response.data.data.accessToken);
      localStorage.setItem("refreshToken", response.data.data.refreshToken);
      return response.data.data.accessToken;
    })
    .catch(() => {
      sessionStorage.removeItem("accessToken");
      localStorage.removeItem("refreshToken");
      return null;
    })
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

export function messageOf(error: unknown): string {
  const axiosError = error as AxiosError<ApiBody<unknown>>;
  if (axiosError.response?.data?.message) {
    return axiosError.response.data.message;
  }
  if (axiosError.isAxiosError && !axiosError.response) {
    let host = "";
    try {
      host = new URL(activeApiBase()).hostname;
    } catch {
      host = "";
    }
    if (host === "localhost" || host === "127.0.0.1" || host === "[::1]" || host === "::1") {
      return "连不上服务器。手机上的 localhost 和 127.0.0.1 指向手机自己，不是开发电脑。模拟器请填 http://10.0.2.2:43121，真机请填电脑的局域网地址。";
    }
    return "连不上服务器。请核对地址、端口，以及手机和电脑是否在同一网络。";
  }
  return "网络或服务异常，请稍后重试";
}

export async function api<T>(promise: Promise<{ data: ApiBody<T> }>): Promise<T> {
  const response = await promise;
  if (response.data.code !== 0) {
    throw new Error(response.data.message);
  }
  return response.data.data;
}
