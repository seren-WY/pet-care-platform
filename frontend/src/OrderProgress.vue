<script setup>
import { computed } from "vue";
import { CircleAlert, Check, Clock3 } from "lucide-vue-next";
import { priority } from "./experience";
const { status, pending } = defineProps({ status: String, pending: Boolean });
const labels = [
  "待接单",
  "已接单",
  "核验",
  "服务中",
  "确认",
  "已完成",
  "已评价",
];
const positions = {
  待接单: 0,
  已接单: 1,
  待交接核验: 2,
  交接差异: 2,
  已核验: 2,
  凭证生效: 2,
  服务中: 3,
  报告待确认: 4,
  报告异议: 4,
  已完成: 5,
  已评价: 6,
};
const step = computed(() => positions[status] ?? -1);
const hints = {
  审核中: "申请已提交，等待平台审核",
  取消审核中: "取消申请等待审核",
  交接差异: "核验有差异，等待宠主确认",
  紧急挂起: "服务已暂停，等待客服介入",
  已挂起: "订单已挂起，请查看异常记录",
  紧急处理中: "客服已介入紧急事件",
  待客服介入: "异常已上报，等待客服介入",
  异常待处理: "异常已上报，等待处理",
  客服处理中: "客服正在处理异常",
  报告异议: "报告有异议，等待客服回复",
  已取消: "本次预约已取消",
  已关闭: "本次服务已关闭",
};
const note = computed(() => hints[status] || (pending ? hints["审核中"] : ""));
</script>
<template>
  <div class="journey">
    <ol v-if="step >= 0" aria-label="服务进度">
      <li
        v-for="(s, i) in labels"
        :key="s"
        :class="{ past: i < step, here: i === step }"
        :aria-current="i === step ? 'step' : undefined"
      >
        <span
          ><Check v-if="i < step" :size="11" :stroke-width="3" /><i
            v-else /></span
        >{{ s }}
      </li>
    </ol>
    <div
      v-if="note"
      class="branch"
      :class="{ warning: priority(status) < 100 }"
      role="status"
    >
      <component
        :is="priority(status) < 100 ? CircleAlert : Clock3"
        :size="17"
      />{{ note }}
    </div>
  </div>
</template>
