import { ElMessage } from "element-plus";

// Keep the newest success visible without clearing errors or validation messages.
export const msg = {
  success(message) {
    ElMessage.closeAll("success");
    return ElMessage.success({ message, duration: 2000 });
  },
  info: (message) => ElMessage.info({ message, grouping: true }),
  warning: (message) => ElMessage.warning({ message, grouping: true }),
  error: (message) => ElMessage.error({ message, grouping: true }),
};
