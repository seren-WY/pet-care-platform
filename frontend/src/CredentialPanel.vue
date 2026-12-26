<script setup>
import { computed, ref, watch, onBeforeUnmount, onMounted } from "vue";
import { KeyRound } from "lucide-vue-next";
import { extra } from "./extensions";
import { dateMillis } from "./serviceView";
import { readableTime } from "./experience";
const props = defineProps({
  id: [String, Number],
  status: String,
  now: { type: Number, required: true },
  beforeStart: Boolean,
  from: String,
  until: String,
});
const viewed = ref(false);
const phase = computed(() => {
  if (props.status === "EXPIRED" || props.now >= dateMillis(props.until))
    return "EXPIRED";
  if (!Number.isFinite(dateMillis(props.from))) return "UNAVAILABLE";
  if (props.now < dateMillis(props.from)) return "PENDING";
  if (viewed.value || props.status === "USED") return "USED";
  return "ACTIVE";
});
const available = computed(
  () => phase.value === "ACTIVE" || phase.value === "USED",
);
const labels = {
  UNAVAILABLE: "暂不可用",
  ACTIVE: "已生效",
  PENDING: "未生效",
  USED: "已查看",
  EXPIRED: "已失效",
};

const emit = defineEmits(["expired"]);
const value = ref(""),
  busy = ref(false),
  error = ref("");
let timer,
  version = 0;
function hide() {
  version++;
  value.value = "";
  clearTimeout(timer);
}
onMounted(() => {
  document.addEventListener("visibilitychange", hide);
});
watch(available, (flag) => {
  if (!flag) hide();
});
onBeforeUnmount(() => {
  hide();
  document.removeEventListener("visibilitychange", hide);
});
async function show() {
  if (busy.value || !available.value) return;
  if (value.value) return hide();
  const request = ++version;
  error.value = "";
  busy.value = true;
  try {
    const result = await extra.credential({ orderId: props.id });
    if (request !== version || !available.value || document.hidden) return;
    const from = dateMillis(result?.validFrom),
      to = dateMillis(result?.validUntil),
      server = dateMillis(result?.serverTime),
      now = Number.isFinite(server) ? server : props.now;
    if (!(from <= now && now < to) || !result?.code) throw Error();
    value.value = String(result.code);
    viewed.value = true;
    timer = setTimeout(hide, Math.min(30000, to - now));
  } catch (e) {
    if (e.status === 401 || Number(e.code) === 401) emit("expired");
    else error.value = "暂时无法查看，请确认核验结果和凭证有效时间。";
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <section class="credential-live">
    <h3><KeyRound :size="17" />入户凭证 · {{ labels[phase] }}</h3>
    <p v-if="phase === 'PENDING'">{{ readableTime(props.from) }} 起可查看</p>
    <p v-else-if="available">
      每次查看都会记录，密码最多显示 30 秒。{{
        props.until
          ? (props.beforeStart ? "签到前可查看至 " : "有效至 ") +
            readableTime(props.until)
          : "服务结束 30 分钟后失效。"
      }}
    </p>
    <p v-if="error" role="alert">{{ error }}</p>
    <strong v-if="value">{{ value }}</strong>
    <button v-if="available" type="button" :disabled="busy" @click="show">
      {{ value ? "隐藏密码" : "查看入户凭证" }}
    </button>
  </section>
</template>
<style scoped>
.credential-live h3 {
  display: flex;
  gap: 8px;
  align-items: center;
}
.credential-live strong {
  letter-spacing: 0.18em;
  overflow-wrap: anywhere;
  margin-right: 12px;
}
.credential-live button {
  color: var(--green);
  font-weight: 600;
  text-decoration: underline;
  text-underline-offset: 4px;
}
</style>
