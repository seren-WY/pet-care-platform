<script setup>
import { confirmAction } from "./confirmAction";
import { FileCheck2 } from "lucide-vue-next";
defineProps({ notice: String });
const emit = defineEmits(["reset"]);
async function reset() {
  if (
    await confirmAction(
      "重新填写预约",
      "清空本次填写的预约信息？已提交的订单不受影响。",
      "清空草稿",
      "继续填写",
    )
  )
    emit("reset");
}
</script>
<template>
  <div class="draft-note">
    <FileCheck2 :size="17" /><span role="status">{{
      notice || "填写时自动暂存，关闭标签页后清除"
    }}</span
    ><button v-if="notice" type="button" @click="reset">重新填写</button>
  </div>
</template>
