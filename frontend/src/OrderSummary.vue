<script setup>
import { computed } from "vue";
import { Clock3, CheckCheck, FileClock, CircleAlert } from "lucide-vue-next";
import { priority } from "./experience";
const { names } = defineProps({ names: Array });
const counts = computed(() => {
  const groups = [
    { label: "待接单", icon: FileClock, test: (s) => s === "待接单" },
    { label: "服务中", icon: Clock3, test: (s) => s === "服务中" },
    { label: "报告待确认", icon: CheckCheck, test: (s) => s === "报告待确认" },
    { label: "需关注", icon: CircleAlert, test: (s) => priority(s) < 100 },
  ];
  return groups.map((x) => ({ ...x, count: names.filter(x.test).length }));
});
</script>
<template>
  <div class="summary-counts">
    <div v-for="g in counts" :key="g.label">
      <component :is="g.icon" :size="18" aria-hidden="true" />{{ g.label
      }}<strong>{{ g.count }}</strong>
    </div>
  </div>
</template>
