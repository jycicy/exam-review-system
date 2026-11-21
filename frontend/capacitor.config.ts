import type { CapacitorConfig } from "@capacitor/cli";

const config: CapacitorConfig = {
  appId: "edu.examreview.student",
  appName: "错题复习",
  webDir: "dist",
  android: {
    // 页面在 https://localhost。调试包要访问 http://10.0.2.2 或局域网时，
    // WebView 必须允许混合内容。release 的网络安全配置仍禁止明文，HTTP 请求到不了生产域名。
    allowMixedContent: true
  },
  server: {
    androidScheme: "https",
    hostname: "localhost"
  },
  plugins: {
    Keyboard: {
      resize: "body",
      resizeOnFullScreen: true
    },
    StatusBar: {
      style: "LIGHT",
      backgroundColor: "#f4f3f0"
    }
  }
};

export default config;
