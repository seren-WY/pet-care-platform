<script setup>
import { Camera, LoaderCircle } from "lucide-vue-next";
defineProps({
  multiple: Boolean,
  reading: Boolean,
  disabled: Boolean,
  count: Number,
});
defineEmits(["pick"]);
</script>
<template>
  <label class="photo-picker" :class="{ muted: reading || disabled }">
    <component
      :is="reading ? LoaderCircle : Camera"
      :size="20"
      aria-hidden="true"
    />
    <span>{{
      reading
        ? "正在读取照片…"
        : multiple
          ? count
            ? "继续添加服务照片"
            : "添加服务照片"
          : count
            ? "更换核验照片"
            : "添加核验照片（必填）"
    }}</span>
    <input
      type="file"
      :multiple="multiple"
      accept="image/jpeg,image/png,image/webp"
      :disabled="reading || disabled"
      :aria-label="multiple ? '服务照片' : '核验照片'"
      @change="$emit('pick', $event)"
    />
  </label>
</template>
<style scoped>
.stack .photo-picker {
  box-sizing: border-box;
  display: flex;
  position: relative;
  align-items: center;
  justify-content: center;
  gap: 9px;
  padding: 12px;
  min-height: 48px;
  color: var(--green);
  font-size: 14px;
  font-weight: 600;
  background: #f9faf5;
  border: 1px dashed #9aaa93;
  border-radius: 14px;
  overflow: hidden;
}
.stack .photo-picker:hover {
  background: #eef3e8;
}
.photo-picker:focus-within {
  outline: 2px solid var(--green);
  outline-offset: 3px;
}
.stack .photo-picker input[type="file"] {
  opacity: 0;
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  margin: 0;
  cursor: pointer;
}
.photo-picker.muted {
  opacity: 0.65;
}
</style>
