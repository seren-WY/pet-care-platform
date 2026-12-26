import { ElMessage } from "element-plus";

export const msg = {
  success(message) {
    ElMessage.closeAll("success");
    return ElMessage.success({ message, duration: 2000 });
  },
  info: (message) => ElMessage.info({ message, grouping: true }),
  warning: (message) => ElMessage.warning({ message, grouping: true }),
  error: (message) => ElMessage.error({ message, grouping: true }),
};
