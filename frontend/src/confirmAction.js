import { ElMessageBox } from "element-plus";

export async function confirmAction(
  title,
  message,
  confirmButtonText,
  cancelButtonText,
) {
  try {
    await ElMessageBox.confirm(message, title, {
      confirmButtonText,
      cancelButtonText,
      type: "warning",
      autofocus: false,
    });
    return true;
  } catch {
    return false;
  }
}

export function confirmCancel(id) {
  return confirmAction(
    "取消这次预约？",
    "取消后，订单 #" + id + " 将从待接单列表中移除。",
    "确认取消",
    "保留预约",
  );
}
