<script setup>
import { ArrowRight } from "lucide-vue-next";
import feeding from "./images/feeding.webp";
import walking from "./images/walking.webp";
defineProps({ service: Object, walk: Boolean, draft: Boolean });
</script>
<template>
  <button class="service" :class="{ walk }">
    <img :src="walk ? walking : feeding" alt="" />
    <span class="service-tag">{{ walk ? "户外陪伴" : "居家照护" }}</span>
    <h3>{{ service.name }}</h3>
    <p>
      <span
        v-for="part in (
          service.desc || (walk ? '户外散步 · 运动陪伴' : '添粮换水 · 清洁陪伴')
        ).split(/\s*·\s*/)"
        >{{ part }}</span
      >
    </p>
    <div class="price">
      <template v-if="service.price != null"
        >¥<b>{{ service.price }}</b></template
      >
      <template v-else>自定金额</template>
      <span>/ 次</span>
    </div>
    <strong
      >{{ draft ? "继续填写" : "立即预约" }} <ArrowRight :size="16"
    /></strong>
  </button>
</template>
