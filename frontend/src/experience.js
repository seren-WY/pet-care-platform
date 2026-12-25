import { taskLabels } from "./serviceView.js";
// Presentation only. Neither server responses nor order records are mutated here.
export const criticalStates = [
  "紧急挂起",
  "紧急处理中",
  "已挂起",
  "待客服介入",
  "异常待处理",
  "客服处理中",
  "交接差异",
  "报告异议",
  "SUSPENDED",
  "EXCEPTION_PENDING",
  "CANCEL_PENDING",
  "取消审核中",
];
export function priority(status) {
  const index = criticalStates.indexOf(status);
  return index < 0 ? 100 : index;
}
export function prioritized(list, getStatus) {
  return list
    .slice()
    .sort((a, b) => priority(getStatus(a)) - priority(getStatus(b)));
}
export function frontStatus(o) {
  if (o.request && priority(o.status) === 100) return "审核中";
  return o.status === "凭证生效" ? "已核验" : o.status;
}
export function filters(list, getState, all, labels = {}) {
  const counts = new Map();
  for (const item of list) {
    const key = getState(item);
    if (key) counts.set(key, (counts.get(key) ?? 0) + 1);
  }
  return [
    { value: all, label: "全部", count: list.length },
    ...Array.from(counts, ([value, count]) => ({
      value,
      label: labels[value] ?? value,
      count,
    })),
  ];
}
export function checklist(value, walk = false) {
  let data = value;
  if (typeof data === "string") {
    try {
      data = JSON.parse(data);
    } catch {
      return [];
    }
  }
  if (!data || typeof data !== "object") return [];
  const keys = Array.isArray(data) ? data : Object.keys(data);
  const labels = taskLabels(
    walk || keys.includes("leash") || keys.includes("outdoor"),
  );
  const display = (key) => (Object.hasOwn(labels, key) ? labels[key] : key);
  if (Array.isArray(data))
    return data
      .filter((s) => typeof s === "string")
      .map((label) => [display(label), true]);
  return Object.entries(data)
    .filter(([, v]) =>
      [true, false, 0, 1, "true", "false", "1", "0"].includes(v),
    )
    .map(([k, v]) => [display(k), [true, 1, "true", "1"].includes(v)]);
}
export function readableTime(value) {
  if (value == null || value === "") return "";
  const d = new Date(value);
  if (Number.isNaN(+d)) return String(value);
  return d.toLocaleString("zh-CN", {
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  });
}

// Keep only editable fields, never identifiers of the logged-in owner, prices fixed by the catalog or credentials.
const fields = {
  mock: ["petId", "time", "area", "address", "entry", "health", "memo"],
  api: [
    "petId",
    "appointmentTime",
    "accessMethod",
    "mentalState",
    "skinWound",
    "vomitDiarrhea",
    "medicationRecord",
    "amount",
  ],
};
function pick(mode, form) {
  return Object.fromEntries(
    fields[mode].filter((k) => Object.hasOwn(form, k)).map((k) => [k, form[k]]),
  );
}
export function createDrafts(mode, owner, storage, cache = new Map()) {
  const prefix = "pawday:booking:v1:" + mode + ":" + owner + ":";
  const key = (id) => prefix + id;
  function read(id) {
    const k = key(id);
    if (cache.has(k)) return cache.get(k);
    try {
      const saved = JSON.parse(storage()?.getItem(k) ?? "null");
      return saved && typeof saved === "object" && !Array.isArray(saved)
        ? pick(mode, saved)
        : null;
    } catch {
      return null;
    }
  }
  function save(id, form) {
    const k = key(id);
    const snapshot = JSON.stringify(pick(mode, form));
    cache.set(k, JSON.parse(snapshot));
    try {
      const area = storage();
      if (!area) return false;
      area.setItem(k, snapshot);
      return true;
    } catch {
      return false;
    }
  }
  function remove(id) {
    const k = key(id);
    cache.set(k, null);
    try {
      storage()?.removeItem(k);
    } catch {}
  }
  function clear() {
    cache.clear();
    try {
      const area = storage();
      for (let i = area.length - 1; i >= 0; i--) {
        const k = area.key(i);
        if (k?.startsWith(prefix)) area.removeItem(k);
      }
    } catch {}
  }
  function restore(id, defaults, allowedPets, fixedAmount) {
    const cached = read(id);
    if (!cached) return defaults;
    const result = { ...defaults, ...cached };
    if (!allowedPets.some((p) => p.id === result.petId)) {
      result.petId = undefined;
      const details =
        mode === "mock"
          ? ["health", "memo"]
          : ["mentalState", "skinWound", "vomitDiarrhea", "medicationRecord"];
      for (const key of details) result[key] = defaults[key];
    }
    if (fixedAmount) result.amount = defaults.amount;
    if (mode === "mock")
      result.health =
        Array.isArray(result.health) && result.health.length === 4
          ? [...result.health]
          : defaults.health;
    return result;
  }
  return { save, remove, read, clear, restore };
}
