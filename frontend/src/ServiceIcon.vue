<script setup>
import { Bone, Soup } from "lucide-vue-next";
defineProps({ walk: Boolean });
</script>
<template>
  <i class="icon" :class="{ walk }"
    ><component :is="walk ? Bone : Soup" :stroke-width="1.5" :size="23"
  /></i>
</template>
