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
export function checkInWindow(appointment, now) {
  const scheduled = dateMillis(appointment);
  if (!Number.isFinite(scheduled)) return null;
  const from = scheduled - 30 * minute;
  const until = scheduled + 30 * minute;
  if (now < from) return { early: true, boundary: from };
  if (now > until) return { early: false, boundary: until };
  return null;
}

export const bookingAmounts = [30, 40, 50, 60, 70, 80];

export function petKind(pet) {
  if (pet.type === "OTHER") return pet.customType || "其他";
  return pet.type === "DOG" || pet.kind === "狗狗" ? "狗狗" : "猫咪";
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
  const minutes = Math.round((deadline - since) / minute);
  return { overdue, deadline, waiting, minutes, label: overdue ? "接单超时" : waiting };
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
