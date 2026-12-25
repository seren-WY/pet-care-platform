<script setup>
import { computed, ref, onUnmounted } from "vue";
import { Clock3 } from "lucide-vue-next";
import { waitingInfo } from "./serviceView";
const props = defineProps({ order: Object, detail: Boolean, demo: Boolean });
const clock = ref(Date.now());
const timer = setInterval(() => (clock.value = Date.now()), 15000);
onUnmounted(() => clearInterval(timer));
const minutes =
  Number(import.meta.env.VITE_DISPATCH_MINUTES) || (props.demo ? 30 : 0);
const status = computed(() => waitingInfo(props.order, clock.value, minutes));
</script>
<template>
  <span
    v-if="!detail && status.label"
    :class="['wait-label', { overdue: status.overdue }]"
    >{{ status.label }}</span
  >
  <div
    v-else-if="detail && (status.label || status.deadline)"
    :class="['wait-note', { overdue: status.overdue }]"
  >
    <Clock3 :size="18" />
    <div>
      <b
        >{{ status.overdue ? "接单超时" : "等待接单"
        }}{{ status.waiting ? " · " + status.waiting : "" }}</b
      >
      <p v-if="status.overdue">此订单尚未被接取，可由客服协助派单。</p>
      <p v-else-if="demo">
        演示按 {{ minutes }} 分钟判断超时，超时后由客服协助派单。
      </p>
      <p v-else-if="status.deadline">
        接单截止时间
        {{
          new Date(status.deadline).toLocaleString("zh-CN", {
            month: "numeric",
            day: "numeric",
            hour: "2-digit",
            minute: "2-digit",
            hour12: false,
          })
        }}
      </p>
    </div>
  </div>
</template>
<style scoped>
.wait-note {
  display: flex;
  align-items: flex-start;
  gap: 10px;
  border-radius: 14px;
  background: #eff4ea;
  color: var(--green);
  padding: 13px 15px;
  font-size: 14px;
}
.wait-note svg {
  flex-shrink: 0;
  margin-top: 2px;
}
.wait-note p {
  font-size: 13px;
  color: inherit;
  margin: 4px 0 0;
  line-height: 1.6;
}
.wait-label {
  font-size: 12px;
  display: block;
  color: #486353;
  font-weight: 500;
  margin-top: 3px;
}
.overdue {
  color: #94501e;
}
.wait-note.overdue {
  background: #fcf0dd;
}
</style>
