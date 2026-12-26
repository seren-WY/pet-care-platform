import vue from "@vitejs/plugin-vue";
import { loadEnv } from "vite";
export default ({ mode }) => {
  const target =
    loadEnv(mode, process.cwd(), "").API_TARGET || "http://localhost:8080";
  const proxy = { "/api": { target, changeOrigin: true } };
  return {
    base: "./",
    plugins: [vue()],
    build: {
      rollupOptions: {
        output: {
          manualChunks(id) {
            if (id.includes("/node_modules/zrender/")) return "chart-renderer";
            if (id.includes("/node_modules/@vue/")) return "vue";
          },
        },
      },
    },
    server: { proxy },
    preview: { proxy },
  };
};
