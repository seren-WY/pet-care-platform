import axios from "axios";

export const http = axios.create({
  baseURL: import.meta.env?.VITE_API_BASE || "/api",
  timeout: 15000,
});
export function setToken(value) {
  if (value)
    http.defaults.headers.common.Authorization = /^Bearer /i.test(value)
      ? value
      : "Bearer " + value;
  else delete http.defaults.headers.common.Authorization;
}
function failure(body, status, code) {
  const error = new Error(
    body?.message ||
      body?.msg ||
      (typeof body === "string" &&
        !body.startsWith("<") &&
        body.slice(0, 150)) ||
      (status
        ? "接口请求失败（" + status + "）"
        : "无法连接后端，请检查服务地址和网络"),
  );
  if (status != null) error.status = Number(status);
  if (code != null) error.code = code;
  return error;
}
// HTTP 200 仍需检查业务码。
http.interceptors.response.use(
  ({ data: b }) => {
    if (typeof b === "string" && /^\s*</.test(b))
      throw Error("接口返回网页，请检查 /api 代理地址");
    if (
      b === false ||
      b?.success === false ||
      (b?.code != null &&
        ("data" in b || "msg" in b || "message" in b) &&
        Number(b.code) !== 200)
    )
      throw failure(b, undefined, b?.code);
    return b && typeof b === "object" && "data" in b ? b.data : b;
  },
  (e) =>
    Promise.reject(
      e.code === "ECONNABORTED"
        ? Error("请求超时，请刷新核对状态后再操作")
        : failure(e.response?.data, e.response?.status, e.response?.data?.code),
    ),
);
const get = (url, params) => http.get(url, { params });
const post = (url, data, params) => http.post(url, data, { params });
const id = (value) => {
  const text = String(value ?? "").trim();
  if (!text) throw Error("缺少有效编号");
  return encodeURIComponent(text);
};
export const api = {
  describeService: (data) => post("/service-type/description", data),
  notices: () => get("/notices"),
  readNotice: (n) => post("/notices/" + id(n) + "/read"),
  intervene: (e) => post("/exception/" + id(e) + "/intervene"),
  profile: () => get("/auth/me"),
  logout: () => post("/auth/logout"),
  tags: (tags) => post("/auth/tags", tags),
  users: (approved = false) => get("/admin/users", { approved }),
  register: (b) => post("/auth/register", b),
  login: (b) => post("/auth/login", b),
  realName: (u) => post("/auth/real-name/" + id(u)),
  pet: (b) => post("/pet", b),
  pets: (ownerId) => get("/pet/list", { ownerId }),
  services: () => get("/service-type/list"),
  create: (b) => post("/order", b),
  detail: (o) => get("/order/" + id(o)),
  orders: () => get("/order/list"),
  mine: (u) => get("/order/owner/" + id(u)),
  accept: (o, sitterId) =>
    post("/order/" + id(o) + "/accept", null, { sitterId }),
  cancel: (o) => post("/order/" + id(o) + "/cancel-free"),
  check: (b) => post("/handover/check", b),
  start: (o, sitterId) =>
    post("/service-record/" + id(o) + "/start", null, { sitterId }),
  finish: (b) => post("/service-record/finish", b),
  generate: (b) => post("/report/generate", b),
  report: (o) => get("/report/order/" + id(o)),
  confirm: (b) => post("/report/confirm", b),
  incident: (b) => post("/exception/report", b),
  handle: (e, result, action) =>
    post("/exception/" + id(e) + "/handle", null, { result, action }),
  apply: (b) => post("/cancel-apply", b),
  auditQuery: (a, pass, remark, reassign) =>
    post("/cancel-apply/" + id(a) + "/audit", null, { pass, remark, reassign }),
  low: () => get("/admin/low-score-orders"),
  exceptions: () => get("/admin/exceptions"),
  applications: () => get("/admin/cancel-applies"),
  audit: (a, pass, remark, reassign) =>
    post("/admin/cancel-applies/" + id(a) + "/audit", {
      pass,
      remark,
      reassign,
    }),
  auditUser: (u, auditStatus) =>
    post("/admin/users/" + id(u) + "/audit", null, { auditStatus }),
  evaluate: (b) => post("/evaluation", b),
  overview: () => get("/stats/overview"),
};
export const roles = { PET_OWNER: "宠主", SITTER: "宠托师", ADMIN: "管理员" };
export const states = {
  PENDING_ACCEPT: "待接单",
  ACCEPTED: "已接单",
  PENDING_HANDOVER: "待交接核验",
  HANDOVER_CHECKED: "已核验",
  HANDOVER_CONFIRMED: "已核验",
  ACCESS_ACTIVE: "已核验",
  CREDENTIAL_ACTIVE: "凭证生效",
  IN_SERVICE: "服务中",
  REPORT_PENDING: "报告待确认",
  COMPLETED: "已完成",
  EVALUATED: "已评价",
  CANCELLED: "已取消",
  CANCELED: "已取消",
  SUSPENDED: "已挂起",
  L2_PROCESSING: "客服处理中",
  L3_PROCESSING: "紧急处理中",
  L2_WAITING_CS: "待客服介入",
  L3_SUSPENDED: "紧急挂起",
  EXCEPTION_PENDING: "异常待处理",
  交接差异: "交接差异",
  报告异议: "报告异议",
  CANCEL_PENDING: "取消审核中",
};
const stateAliases = {
  HANDOVER_CONFIRMED: "HANDOVER_CHECKED",
  凭证生效: "ACCESS_ACTIVE",
  CREDENTIAL_ACTIVE: "ACCESS_ACTIVE",
  PENDING_SERVICE: "PENDING_HANDOVER",
  HANDOVER_PASSED: "HANDOVER_CHECKED",
  HANDOVER_DIFF: "交接差异",
  HANDOVER_MISMATCH: "交接差异",
  HANDOVER_DIFFERENT: "交接差异",
  REPORT_DISPUTED: "报告异议",
  CHECKED: "HANDOVER_CHECKED",
  READY: "HANDOVER_CHECKED",
  HANDOVER_COMPLETED: "HANDOVER_CHECKED",
  VERIFIED: "HANDOVER_CHECKED",
  REPORT_CONFIRMED: "COMPLETED",
  CANCELED: "CANCELLED",
  紧急挂起: "SUSPENDED",
  紧急处理中: "SUSPENDED",
  待客服介入: "EXCEPTION_PENDING",
  客服处理中: "EXCEPTION_PENDING",
};
export function normalizeState(value) {
  const raw = String(value ?? "").trim();
  if (!raw) return "";
  if (Object.hasOwn(stateAliases, raw)) return stateAliases[raw];
  if (Object.hasOwn(states, raw)) return raw;
  const label = Object.entries(states).find(([, text]) => text === raw);
  return label ? label[0] : raw;
}
export function account(data, expectedRole) {
  const u = data?.user || data?.userInfo || data;
  const uid = u?.id ?? u?.userId;
  if (!uid || !roles[u.role])
    throw Error("登录响应缺少用户编号或角色，请核对返回格式");
  if (expectedRole && u.role !== expectedRole) {
    setToken(null);
    throw Error("账号与所选身份不符，请切换身份后重新登录");
  }
  setToken(data.token || data.accessToken);
  return {
    id: uid,
    role: u.role,
    name: u.username || u.nickname || roles[u.role],
    realNameStatus: u.realNameStatus,
    auditStatus: u.auditStatus,
    avgScore: u.avgScore,
    tags: Array.isArray(u.tags) ? u.tags : [],
  };
}
export function rows(d) {
  const list = d?.records ?? d?.list ?? d?.rows ?? d;
  if (!Array.isArray(list)) throw Error("列表响应格式不匹配");
  return list;
}
export function service(s) {
  const name = s.name || s.serviceName || s.typeName || s.serviceTypeName;
  return {
    id: s.id ?? s.serviceTypeId,
    name,
    price: s.price ?? s.basePrice ?? s.unitPrice ?? s.amount,
    walk: /遛|walk/i.test(name),
    desc: s.description || s.desc,
    minDuration: s.minDuration,
  };
}
export function order(d) {
  const o = d?.order ?? d ?? {};
  const extra = d && d !== o ? d : {};
  return {
    ...o,
    id: o.orderId ?? o.id,
    state: normalizeState(
      o.status ?? o.orderStatus ?? o.state ?? extra.status ?? extra.orderStatus,
    ),
    ownerId: o.ownerId ?? o.owner?.id,
    sitterId: o.sitterId ?? o.sitter?.id,
    pet: extra.pet ?? o.pet,
    service: extra.serviceType ?? o.serviceType,
    health: extra.healthSnapshot ?? o.healthSnapshot ?? o,
    handover:
      extra.handover ?? o.handover ?? extra.handoverCheck ?? o.handoverCheck,
  };
}
export function mergeOrder(previous, data) {
  const fresh = order(data);
  const defined = Object.fromEntries(
    Object.entries(fresh).filter(([, v]) => v !== undefined),
  );
  const next = {
    ...previous,
    ...defined,
    id: previous.id,
    state: fresh.state || previous.state,
  };
  const raw = data.order ?? data;
  if (Object.hasOwn(raw, "sitterId") && raw.sitterId === null && !raw.sitter)
    next.sitterId = null;
  if (raw.serverTime && raw.credentialStatus)
    next.credentialUntil = raw.credentialUntil ?? null;
  if (!fresh.health?.mentalState && previous.health)
    next.health = previous.health;
  return next;
}
export function trend(d) {
  const raw = d?.dailyOrders ?? d?.orderTrend ?? d?.orderStats ?? d?.trend;
  const list = Array.isArray(raw)
    ? raw
    : Object.entries(raw || {}).map(([date, count]) => ({ date, count }));
  return list
    .map((v) => {
      const date =
        v.date ?? v.day ?? v.time ?? v.name ?? v.label ?? v.orderDate ?? "";
      const count =
        v.count ?? v.value ?? v.orders ?? v.orderCount ?? v.total ?? 0;
      return [date, Number(count) || 0];
    })
    .filter(([date]) => date !== "");
}
export function distributions(d) {
  return [
    [
      "订单状态",
      d.statusDistribution ??
        d.orderStatusDistribution ??
        d.orderStatusCount ??
        d.statusCount ??
        d.orderStatusStats,
    ],
    [
      "异常等级",
      d.exceptionDistribution ??
        d.exceptionLevelDistribution ??
        d.exceptionLevelCount ??
        d.exceptionStats,
    ],
    [
      "可信度分布",
      d.scoreDistribution ?? d.trustScoreDistribution ?? d.scoreStats,
    ],
  ]
    .map(([name, a]) => [
      name,
      Array.isArray(a)
        ? a.map((v, i) =>
            typeof v === "number"
              ? [i * 10 + "–" + (i === 9 ? 100 : i * 10 + 9), v]
              : [
                  v.name ?? v.status ?? v.level ?? v.range ?? v.label,
                  v.count ?? v.value,
                ],
          )
        : Object.entries(a || {}),
    ])
    .filter(([, values]) => values.length);
}

export function orderTrend(orders) {
  const counts = new Map();
  for (const o of orders) {
    const d = String(o.createTime ?? o.createdAt ?? "").slice(0, 10);
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) continue;
    counts.set(d, (counts.get(d) ?? 0) + 1);
  }
  return Array.from(counts)
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([date, count]) => ({ date, count }));
}
export const workLabels = {
  PENDING: "待审核",
  APPROVED: "已通过",
  REJECTED: "已驳回",
  OPEN: "待处理",
  PROCESSING: "处理中",
  CLOSED: "已处理",
};
export function resolvedItem(item) {
  return ["CLOSED", "APPROVED", "REJECTED"].includes(item.status);
}
