<script setup>
import { ClipboardCheck, KeyRound, Camera, ShieldAlert } from "lucide-vue-next";
</script>
<template>
  <div class="benefits">
    <span
      ><i class="step-no">01</i><ClipboardCheck /><b>健康核验</b
      ><small>上门时核对健康状况</small></span
    >
    <span
      ><i class="step-no">02</i><KeyRound /><b>入户凭证</b
      ><small>核验后在有效期内查看</small></span
    >
    <span
      ><i class="step-no">03</i><Camera /><b>照片报告</b
      ><small>查看照片与服务清单</small></span
    >
    <span
      ><i class="step-no">04</i><ShieldAlert /><b>异常协助</b
      ><small>按严重程度处理</small></span
    >
  </div>
</template>
