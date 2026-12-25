import { createApp } from "vue";
import ElementPlus from "element-plus";
import locale from "element-plus/es/locale/lang/zh-cn";
import "element-plus/dist/index.css";
import "./style.css";
import "./experience.css";
const mode =
  location.protocol === "file:"
    ? "mock"
    : new URLSearchParams(location.search).get("mode") ||
      import.meta.env.VITE_MODE ||
      "api";
const component = mode === "api" ? import("./Live.vue") : import("./App.vue");
component.then(({ default: App }) => {
  createApp(App).use(ElementPlus, { locale }).mount("#app");
});
