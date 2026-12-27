<script setup>
import { ref, onMounted, onBeforeUnmount } from "vue";
import { Bell, ChevronRight } from "lucide-vue-next";
import { api, rows } from "./api";
import { readableTime } from "./experience";

defineProps({ admin: Boolean });
const emit = defineEmits(["open", "expired"]);
const list = ref([]),
  expanded = ref(false);
let timer,
  revision = 0,
  active = true,
  loading = false;
async function refresh() {
  if (!active || document.hidden || loading) return;
  const current = revision;
  loading = true;
  try {
    const notices = rows(await api.notices());
    if (active && current === revision) list.value = notices;
  } catch (e) {
    if (active && (e.status === 401 || e.code === 401)) emit("expired");
  } finally {
    loading = false;
  }
}
async function seen(id) {
  if (!list.value.some((item) => item.id === id)) return;
  revision++;
  try {
    await api.readNotice(id);
    list.value = list.value.filter((item) => item.id !== id);
    if (list.value.length < 2) expanded.value = false;
  } catch (e) {
    if (active && (e.status === 401 || Number(e.code) === 401)) emit("expired");
  } finally {
    revision++;
  }
}
defineExpose({ seen, refresh });
onMounted(() => {
  refresh();
  timer = setInterval(refresh, 15000);
  document.addEventListener("visibilitychange", refresh);
});
onBeforeUnmount(() => {
  active = false;
  clearInterval(timer);
  document.removeEventListener("visibilitychange", refresh);
});
</script>
<template>
  <section
    v-if="list.length"
    class="order-notices"
    :class="{
      urgent:
        list[0].urgent == null
          ? list[0].kind === 'L3'
          : Number(list[0].urgent) === 1,
    }"
    :aria-label="admin ? '未读异常通知' : '未读订单通知'"
  >
    <div class="notice-top">
      <Bell :size="17" aria-hidden="true" />
      <b aria-live="polite">{{ admin ? "异常通知" : "订单通知" }} · {{ list.length }}</b>
      <button
        v-if="list.length > 1"
        :aria-expanded="expanded"
        @click="expanded = !expanded"
      >
        {{ expanded ? "收起" : "展开全部" }}
      </button>
    </div>
    <button
      class="notice-entry"
      v-for="item in expanded ? list : list.slice(0, 1)"
      :key="item.id"
      @click="
        emit('open', { id: item.orderId }, item.kind === 'REPORT', item.id)
      "
    >
      <span>
        <strong v-if="admin" class="notice-level">{{ item.kind }}</strong>{{ item.message
        }}<small
          >#{{ item.orderId }} · {{ readableTime(item.createdAt) }}</small
        ></span
      ><ChevronRight :size="17" />
    </button>
  </section>
</template>
<style scoped>
.order-notices {
  border: 1px solid #d8e3d5;
  color: var(--green);
  border-radius: 18px;
  background: #eff5ed;
  padding: 12px 18px 6px;
  margin: 0 auto 18px;
  width: 100%;
  max-height: 340px;
  overflow: auto;
}
.order-notices.urgent {
  background: #fff1e3;
  border-color: #efd6be;
  color: #8d4728;
}
.notice-top,
.notice-entry {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
}
.order-notices button {
  color: inherit;
  background: transparent;
  padding: 6px 0;
  min-height: 0;
  box-shadow: none;
  border-radius: 0;
  text-align: left;
  white-space: normal;
}
.notice-top button {
  margin-left: auto;
  font-size: 13px;
}
.notice-entry {
  width: 100%;
  justify-content: space-between;
  line-height: 1.65;
}
.notice-entry + .notice-entry {
  border-top: 1px solid #27453714;
}
.notice-entry span {
  min-width: 0;
  overflow-wrap: anywhere;
}
.notice-entry svg,
.notice-top svg {
  flex: none;
}
.notice-level {
  display: inline-block;
  margin-right: 8px;
  padding: 0 7px;
  border: 1px solid currentColor;
  border-radius: 7px;
  font-size: 12px;
}
.notice-entry small {
  font-weight: 400;
  display: inline-block;
  margin-left: 10px;
  opacity: 0.78;
}
@media (max-width: 600px) {
  .notice-entry small {
    display: block;
    margin-left: 0;
  }
}
</style>
