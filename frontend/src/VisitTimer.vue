<script setup>
import { computed, onBeforeUnmount, ref, watch } from "vue";
import { Timer } from "lucide-vue-next";

const props = defineProps({ seconds: Number });
const elapsed = ref(0);
let start;
function tick() {
  elapsed.value =
    (props.seconds ?? 0) + Math.floor((performance.now() - start) / 1000);
}
watch(
  () => props.seconds,
  () => {
    start = performance.now();
    tick();
  },
  { immediate: true },
);
const timer = setInterval(tick, 1000);
onBeforeUnmount(() => clearInterval(timer));
const display = computed(() =>
  [
    Math.floor(elapsed.value / 3600),
    Math.floor(elapsed.value / 60) % 60,
    elapsed.value % 60,
  ]
    .map((n) => String(n).padStart(2, "0"))
    .join(":"),
);
</script>
<template>
  <div class="visit-clock">
    <div>
      <Timer :size="17" aria-hidden="true" />有效服务时长<strong role="timer">{{
        display
      }}</strong>
    </div>
    <small>按服务器签到和签退时间计算，异常暂停时间不计入时长。</small>
  </div>
</template>
<style scoped>
.visit-clock {
  padding: 14px 16px;
  background: #eef3ec;
  border-radius: 16px;
  color: var(--green);
}
.visit-clock div {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
  font-size: 14px;
}
.visit-clock strong {
  margin-left: auto;
  font-size: 20px;
  font-variant-numeric: tabular-nums;
}
.visit-clock small {
  display: block;
  margin-top: 5px;
  color: #57685f;
  line-height: 1.6;
}
</style>
