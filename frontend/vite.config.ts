import { defineConfig } from "vitest/config";
import vue from "@vitejs/plugin-vue";

export default defineConfig({
  plugins: [vue()],
  server: {
    host: "0.0.0.0",
    port: 43123,
    proxy: {
      "/api": "http://127.0.0.1:43121"
    }
  },
  test: {
    environment: "node",
    include: ["src/**/*.test.ts"]
  }
});
