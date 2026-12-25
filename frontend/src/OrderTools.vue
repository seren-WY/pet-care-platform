<script setup>
import { Search } from "lucide-vue-next";
defineProps({ options: Array, placeholder: String, all: String });
const query = defineModel("query"),
  filter = defineModel("filter");
</script>
<template>
  <div class="order-tools">
    <div class="quick-filters" aria-label="按订单状态筛选">
      <button
        v-for="opt in options.slice(0, 5)"
        :key="opt.value"
        :aria-pressed="filter === opt.value"
        @click="filter = opt.value"
      >
        {{ opt.label }} <span>{{ opt.count }}</span>
      </button>
    </div>
    <div class="row tools">
      <el-input
        v-model="query"
        :prefix-icon="Search"
        :placeholder="placeholder"
        :aria-label="placeholder"
        clearable
      />
      <el-select v-model="filter" aria-label="全部状态" placeholder="全部状态">
        <el-option
          v-for="opt in options"
          :key="opt.value"
          :label="opt.value === all ? '全部状态' : opt.label"
          :value="opt.value"
        />
      </el-select>
    </div>
  </div>
</template>
