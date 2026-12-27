<script setup>
import { ChevronRight, FileCheck2 } from "lucide-vue-next";
defineProps({ name: String, service: String, pet: Object, count: Number });
defineEmits(["open"]);
</script>
<template>
  <button type="button" class="report-shortcut" @click="$emit('open')">
    <i
      v-if="pet"
      class="avatar"
      :class="{ dog: pet.kind === '狗狗' || pet.type === 'DOG', other: pet.type === 'OTHER' }"
      :style="
        pet.pic ? { background: 'url(' + pet.pic + ') center/cover' } : null
      "
    />
    <FileCheck2 v-else :size="22" />
    <b>{{ name }}的{{ service.replace(/^上门/, "") }}报告待确认</b>
    <span v-if="count > 1" class="more-reports">共 {{ count }} 份待确认</span>
    <span class="link-to-report">查看报告 <ChevronRight :size="15" /></span>
  </button>
</template>
<style scoped>
.report-shortcut {
  display: flex;
  width: 100%;
  align-items: center;
  gap: 12px;
  background: linear-gradient(106deg, #e7eee0, #f1f3e7);
  padding: 12px 20px;
  margin: 0 0 16px;
  border: 1px solid #d8e3d1;
  border-radius: 16px;
  color: var(--green);
}
.report-shortcut:hover {
  border-color: #9eae92;
}
.avatar {
  width: 37px;
  height: 37px;
  flex-shrink: 0;
}
b {
  min-width: 0;
  white-space: nowrap;
  text-overflow: ellipsis;
  overflow: hidden;
}
.link-to-report {
  display: flex;
  align-items: center;
  margin-left: auto;
  font-weight: 600;
  gap: 6px;
  white-space: nowrap;
  font-size: 14px;
}
.more-reports {
  font-size: 13px;
  color: #52604b;
}
@media (max-width: 620px) {
  .report-shortcut {
    padding: 10px 12px;
    gap: 9px;
    margin-bottom: 12px;
    border-radius: 14px;
    font-size: 13px;
  }
  .avatar {
    width: 31px;
    height: 31px;
  }
  .link-to-report {
    font-size: 12px;
    gap: 3px;
  }
  .more-reports {
    display: none;
  }
}
</style>
