<script setup>
import { PawPrint, Inbox, SearchX } from "lucide-vue-next";
defineProps({
  title: String,
  desc: String,
  action: String,
  pet: Boolean,
  filtered: Boolean,
});
defineEmits(["action"]);
</script>
<template>
  <div class="blank" role="status">
    <i
      ><component
        :is="pet ? PawPrint : filtered ? SearchX : Inbox"
        :size="26"
        :stroke-width="1.5" /></i
    ><b>{{ title }}</b>
    <p v-if="desc">{{ desc }}</p>
    <button v-if="action" @click="$emit('action')">{{ action }}</button>
  </div>
</template>
