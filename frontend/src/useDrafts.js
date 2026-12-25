import { ref, watch, computed, shallowReactive } from "vue";
import { createDrafts } from "./experience";
export function useDrafts(mode, owner, form, active) {
  const notice = ref("");
  const drafts = computed(() =>
    createDrafts(
      mode,
      owner.value,
      () => window.sessionStorage,
      shallowReactive(new Map()),
    ),
  );
  const id = ref(null);
  function exists(service) {
    return !!drafts.value.read(service);
  }
  function start(service, defaults, allowedPets, fixedAmount = false) {
    id.value = null;
    notice.value = exists(service) ? "已恢复本标签页的预约草稿" : "";
    form.value = drafts.value.restore(
      service,
      defaults,
      allowedPets,
      fixedAmount,
    );
    id.value = service;
  }
  function discard(service) {
    drafts.value.remove(service);
    notice.value = "";
    id.value = null;
  }
  function clear() {
    drafts.value.clear();
    notice.value = "";
    id.value = null;
  }
  watch(
    form,
    (value) => {
      if (!active() || id.value == null) return;
      const success = drafts.value.save(id.value, value);
      notice.value = success
        ? "草稿已保存在本标签页"
        : "草稿暂存在页面中，刷新后将丢失";
    },
    { deep: true, flush: "sync" },
  );
  return { exists, start, discard, clear, notice };
}
