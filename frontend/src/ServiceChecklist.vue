<script setup>
import { computed } from "vue";
import { Camera, ListChecks } from "lucide-vue-next";
const props = defineProps({
  items: Array,
  done: Array,
  photos: Number,
  reading: Boolean,
  standard: { type: Number, default: 2 },
});
const missing = computed(() =>
  props.items.filter((item) => !props.done.includes(item)),
);
</script>
<template>
  <div class="task-summary" role="status" aria-live="polite">
    <div class="task-line">
      <strong
        ><ListChecks :size="17" />必检项 {{ items.length - missing.length }} /
        {{ items.length }}</strong
      >
      <span
        ><Camera :size="15" />{{
          reading ? "正在读取…" : photos + " 张照片"
        }}</span
      >
    </div>
    <div class="task-meter" aria-hidden="true">
      <i
        v-for="item in items"
        :key="item"
        :class="{ checked: done.includes(item) }"
      />
    </div>
    <p v-if="missing.length">待核对 · {{ missing.join("、") }}</p>
    <p v-else>必检项已全部完成</p>
    <p v-if="!reading && photos < standard" class="task-warning">
      {{
        photos
          ? "再添加 " + (standard - photos) + " 张照片可达到照片数量标准"
          : "请至少添加 1 张服务照片，" + standard + " 张达标"
      }}
    </p>
  </div>
</template>
<style scoped>
.task-summary {
  background: #f2f5ec;
  border: 1px solid #e0e7d7;
  padding: 14px 16px;
  border-radius: 15px;
  color: var(--green);
  display: grid;
  gap: 9px;
}
.task-line,
.task-line strong,
.task-line span {
  display: flex;
  gap: 7px;
  align-items: center;
  flex-wrap: wrap;
}
.task-line {
  justify-content: space-between;
  font-size: 14px;
}
.task-line span {
  font-size: 13px;
}
.task-meter {
  display: flex;
  gap: 4px;
}
.task-meter i {
  border-radius: 3px;
  height: 5px;
  flex: 1;
  background: #dce4d7;
}
.task-meter .checked {
  background: var(--green);
}
.task-summary p {
  color: #475f50;
  font-size: 13px;
  margin: 0;
  line-height: 1.5;
}
.task-summary .task-warning {
  color: #90531e;
}
</style>
