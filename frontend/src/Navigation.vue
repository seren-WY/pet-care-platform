<script setup>
import {
  House,
  CalendarDays,
  ClipboardList,
  PawPrint,
  LayoutGrid,
  UserRound,
  ChartNoAxesCombined,
  Rows3,
  ClipboardCheck,
  ShieldAlert,
  Settings2,
  SearchCheck,
} from "lucide-vue-next";
defineProps({ items: Array, current: String });
defineEmits(["navigate"]);
const icons = {
  首页: House,
  预约服务: CalendarDays,
  我的订单: ClipboardList,
  宠物档案: PawPrint,
  接单大厅: LayoutGrid,
  个人中心: UserRound,
  统计看板: ChartNoAxesCombined,
  订单监管: Rows3,
  审核中心: ClipboardCheck,
  异常处理: ShieldAlert,
  服务管理: Settings2,
  低分抽查: SearchCheck,
};
</script>
<template>
  <nav v-if="items.length" class="main-nav" aria-label="主导航">
    <button
      v-for="p in items"
      :key="p"
      :aria-current="current === p ? 'page' : undefined"
      :class="{
        active: current === p || (current === '填写预约' && p === '预约服务'),
      }"
      @click="$emit('navigate', p)"
    >
      <component :is="icons[p]" :size="20" aria-hidden="true" />{{ p }}
    </button>
  </nav>
</template>
