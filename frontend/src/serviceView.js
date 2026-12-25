// Display helpers shared by the order form, task list and service report.
const common = { litter: "清理排泄物", window: "门窗检查" };
const feeding = { feed: "添粮", water: "换水", ...common };
const walking = {
  leash: "检查牵引绳",
  outdoor: "户外遛行",
  litter: common.litter,
  water: "补水",
  window: common.window,
};
export function taskLabels(walk) {
  return walk ? walking : feeding;
}

export function serviceFor(o, catalog) {
  const entry = catalog.find(
    (item) => item.id != null && item.id == o.serviceTypeId,
  );
  const name =
    o.serviceTypeName ||
    o.serviceName ||
    o.service?.name ||
    o.service?.serviceName ||
    entry?.name;
  const walk =
    entry?.walk ?? /遛|walk/i.test([name, o.type, o.service?.type].join(" "));
  return { name: name || "服务 #" + (o.serviceTypeId ?? "—"), walk };
}

export function photoTotal(selected, manual) {
  return selected.length || manual;
}

// The existing service-record and report endpoints both use this DTO.
export function recordBody(orderId, sitterId, record, checks, selected) {
  return {
    orderId,
    sitterId,
    duration: record.duration,
    photoCount: photoTotal(selected, record.photoCount),
    checklistJson: JSON.stringify(checks),
    remark: record.remark,
  };
}

const minute = 60000;
export function credentialView(o, at) {
  if (o.entry !== "临时密码") return null;
  const from = Number(o.time) - 30 * minute;
  const ended =
    o.end != null && Number.isFinite(Number(o.end)) && Number(o.end) > 0;
  const to = ended ? Number(o.end) + 30 * minute : Number(o.time) + 90 * minute;
  const inactive = (label) => ({ valid: false, label, from, to });
  const afterService = ["报告待确认", "报告异议", "已完成", "已评价"].includes(
    o.status,
  );
  const verified =
    ["已核验", "凭证生效", "服务中"].includes(o.status) ||
    (afterService && ended);
  const waiting = ["待接单", "已接单", "待交接核验", "交接差异"].includes(
    o.status,
  );
  if (
    !Number.isFinite(from) ||
    !Number.isFinite(at) ||
    at >= to ||
    (!verified && !waiting)
  )
    return inactive("凭证已失效");
  if (o.request) return inactive("审核期间暂不可用");
  if (!verified) return inactive("等待交接核验");
  if (at < from) return inactive("凭证未生效");
  return {
    valid: true,
    label: o.logs?.some((l) => l.uid === o.sitter)
      ? "凭证已使用"
      : "凭证已生效",
    from,
    to,
  };
}

export function dateMillis(value) {
  if (value == null || value === "") return NaN;
  const parsed =
    typeof value === "string" && /^\d{10,13}$/.test(value)
      ? Number(value)
      : value;
  return typeof parsed === "number" && parsed >= 1e9 && parsed < 1e11
    ? parsed * 1000
    : new Date(parsed).getTime();
}
export function waitingInfo(o, now, limitMinutes) {
  const since = dateMillis(
    o.pendingSince ?? o.createTime ?? o.createdAt ?? o.created ?? o.orderTime,
  );
  const due = dateMillis(o.acceptDeadline ?? o.dispatchDeadline);
  const deadline = Number.isFinite(due)
    ? due
    : Number(limitMinutes) > 0
      ? since + limitMinutes * minute
      : NaN;
  const elapsed = Math.max(0, Math.floor((now - since) / minute));
  const overdue =
    o.acceptTimeout === true || o.acceptTimeout === 1 || now >= deadline;
  const waiting = !Number.isFinite(elapsed)
    ? ""
    : elapsed === 0
      ? "刚刚发布"
      : "已等待 " +
        [
          elapsed >= 60 ? Math.floor(elapsed / 60) + " 小时" : "",
          elapsed % 60 ? (elapsed % 60) + " 分钟" : "",
        ]
          .filter(Boolean)
          .join(" ");
  return { overdue, deadline, waiting, label: overdue ? "接单超时" : waiting };
}
export function verifiedUser(user) {
  return [true, 1, "1"].includes(user?.realNameStatus);
}
export const auditOptions = [
  { value: 0, label: "待审核" },
  { value: 1, label: "通过" },
  { value: 2, label: "驳回" },
];
export function auditLabel(value) {
  return (
    auditOptions.find((a) => String(a.value) === String(value))?.label ??
    (value || "未返回")
  );
}
