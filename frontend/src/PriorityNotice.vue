<script setup>
import { ShieldAlert, ChevronRight } from "lucide-vue-next";
defineProps({ orders: Array, status: Function, name: Function });
defineEmits(["open"]);
</script>
<template>
  <div
    v-if="orders.length"
    class="attention"
    role="region"
    aria-label="需关注的订单"
  >
    <button v-for="o in orders" :key="o.id" @click="$emit('open', o)">
      <ShieldAlert :size="23" aria-hidden="true" />
      <div>
        <b>{{ name(o) }} · {{ status(o) }}</b
        ><span>订单 #{{ o.id }}</span>
      </div>
      <span>查看详情</span><ChevronRight :size="16" />
    </button>
  </div>
</template>
