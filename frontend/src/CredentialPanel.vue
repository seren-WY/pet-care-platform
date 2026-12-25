<script setup>
import { ref, onBeforeUnmount, onMounted } from "vue";
import { KeyRound } from "lucide-vue-next";
import { extra } from "./extensions";
import { dateMillis } from "./serviceView";
const { id } = defineProps({ id: [String, Number] });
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
onMounted(() => document.addEventListener("visibilitychange", hide));
onBeforeUnmount(() => {
  hide();
  document.removeEventListener("visibilitychange", hide);
});
async function show() {
  if (busy.value) return;
  if (value.value) return hide();
  const request = ++version;
  error.value = "";
  busy.value = true;
  try {
    // The server checks permissions and records each access. Keep the secret out of the order and storage.
    const result = await extra.credential({ orderId: id });
    if (request !== version || document.hidden) return;
    const from = dateMillis(result?.validFrom),
      to = dateMillis(result?.validUntil),
      now = Date.now();
    if (!(from <= now && now < to) || !result?.code) throw Error();
    value.value = String(result.code);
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
    <h3><KeyRound :size="17" />入户凭证</h3>
    <p>查看将记录在案，密码最多显示 30 秒。</p>
    <p v-if="error" role="alert">{{ error }}</p>
    <strong v-if="value">{{ value }}</strong>
    <button type="button" :disabled="busy" @click="show">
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
