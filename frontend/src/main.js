import { createApp, defineAsyncComponent } from "vue";
import {
  provideGlobalConfig,
  ElAlert,
  ElCheckbox,
  ElCheckboxGroup,
  ElDialog,
  ElDrawer,
  ElEmpty,
  ElImage,
  ElInput,
  ElInputNumber,
  ElOption,
  ElRadio,
  ElRadioGroup,
  ElRate,
  ElSelect,
  ElLoading,
} from "element-plus";
import locale from "element-plus/es/locale/lang/zh-cn";
import "element-plus/es/components/alert/style/css";
import "element-plus/es/components/checkbox/style/css";
import "element-plus/es/components/checkbox-group/style/css";
import "element-plus/es/components/dialog/style/css";
import "element-plus/es/components/drawer/style/css";
import "element-plus/es/components/empty/style/css";
import "element-plus/es/components/image/style/css";
import "element-plus/es/components/input/style/css";
import "element-plus/es/components/input-number/style/css";
import "element-plus/es/components/option/style/css";
import "element-plus/es/components/radio/style/css";
import "element-plus/es/components/radio-group/style/css";
import "element-plus/es/components/rate/style/css";
import "element-plus/es/components/select/style/css";
import "element-plus/es/components/loading/style/css";
import "element-plus/es/components/message/style/css";
import "element-plus/es/components/message-box/style/css";
import "./style.css";
import "./experience.css";
import Live from "./Live.vue";

const app = createApp(Live);
provideGlobalConfig({ locale }, app, true);
for (const plugin of [
  ElAlert,
  ElCheckbox,
  ElCheckboxGroup,
  ElDialog,
  ElDrawer,
  ElEmpty,
  ElImage,
  ElInput,
  ElInputNumber,
  ElOption,
  ElRadio,
  ElRadioGroup,
  ElRate,
  ElSelect,
  ElLoading,
])
  app.use(plugin);
app.component(
  "ElDatePicker",
  defineAsyncComponent(async () => {
    const [picker] = await Promise.all([
      import("element-plus/es/components/date-picker/index.mjs"),
      import("element-plus/es/components/date-picker/style/css"),
    ]);
    return picker.ElDatePicker;
  }),
);
app.mount("#app");
