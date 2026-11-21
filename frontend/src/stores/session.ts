import { defineStore } from "pinia";
import { api, http } from "../api";
import { clearNativeSession, persistNativeSession } from "../native";

export interface UserProfile {
  id: string;
  username: string;
  role: string;
  timezone: string;
  sceneId: string | null;
  mustChangePassword: boolean;
}

interface TokenPayload {
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
  user: UserProfile;
}

export const useSession = defineStore("session", {
  state: () => ({
    user: null as UserProfile | null,
    ready: false
  }),
  getters: {
    isAdmin: (state) => state.user?.role === "ADMIN"
  },
  actions: {
    save(payload: TokenPayload) {
      sessionStorage.setItem("accessToken", payload.accessToken);
      localStorage.setItem("refreshToken", payload.refreshToken);
      this.user = payload.user;
      void persistNativeSession(payload.accessToken, payload.refreshToken);
    },
    async login(username: string, password: string) {
      this.save(await api(http.post("/api/auth/login", { username, password })));
    },
    async register(username: string, password: string, timezone: string) {
      this.save(await api(http.post("/api/auth/register", { username, password, timezone })));
    },
    async restore() {
      if (!sessionStorage.getItem("accessToken") && !localStorage.getItem("refreshToken")) {
        this.ready = true;
        return;
      }
      try {
        this.user = await api(http.get("/api/auth/me"));
      } catch {
        this.user = null;
      } finally {
        this.ready = true;
      }
    },
    async logout() {
      const refreshToken = localStorage.getItem("refreshToken");
      try {
        await http.post("/api/auth/logout", { refreshToken });
      } catch {
        // 本地会话仍然清掉
      }
      await clearNativeSession();
      this.user = null;
    },
    async changePassword(oldPassword: string, newPassword: string) {
      this.save(await api(http.post("/api/auth/change-password", { oldPassword, newPassword })));
    }
  }
});
