// 本测试会创建用户和订单，仅连接隔离测试库。
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { randomUUID } from "node:crypto";
const origin = "http://127.0.0.1:18091/api/";
const { PAW_TEST_ADMIN, PAW_TEST_PASSWORD } = process.env;
assert.ok(PAW_TEST_PASSWORD && PAW_TEST_ADMIN, "请指定隔离测试库的管理员账号");
let count = 0;
async function call(user, path, body, ok = true) {
  const file = body instanceof FormData;
  const res = await fetch(origin + path, {
    method: body === undefined ? "GET" : "POST",
    headers: {
      ...(user ? { Authorization: "Bearer " + user.token } : {}),
      ...(file ? {} : { "Content-Type": "application/json" }),
    },
    body:
      body === undefined || body === null
        ? undefined
        : file
          ? body
          : JSON.stringify(body),
  });
  const result = await res.json();
  if (ok) assert.equal(result.code, 200, path + " " + result.msg);
  else assert.notEqual(result.code, 200, path + " 应拒绝");
  count++;
  return result.data;
}
const login = (username, password) =>
  call(null, "auth/login", { username, password });
const admin = await login(PAW_TEST_ADMIN, PAW_TEST_PASSWORD);
assert.ok(admin.role === "ADMIN" && !("password" in admin));
const sign = async (role) => {
  const id = randomUUID().slice(0, 10);
  const data = {
    username: "test" + id,
    password: randomUUID(),
    role,
    phone: "13800000001",
  };
  const u = await call(null, "auth/register", data);
  assert.ok(!("password" in u));
  const user = await login(data.username, data.password);
  await call(user, "auth/real-name/" + user.id, null);
  return user;
};
const owner = await sign("PET_OWNER"),
  s = await sign("SITTER"),
  other = await sign("SITTER");
await call(owner, "stats/overview", undefined, false);
await call(
  null,
  "auth/register",
  {
    username: "test",
    role: "ADMIN",
    password: "invalid",
    phone: "13800000003",
  },
  false,
);
const animal = {
  ownerId: owner.id,
  name: "初一",
  age: 3,
  type: "DOG",
  medicationNote: "无",
  allergyNote: "无",
  isTimid: 1,
  isAggressive: 0,
};
const pet = await call(owner, "pet", animal);
await call(owner, "pet/edit", { ...animal, id: pet.id, name: "小满" });
assert.equal(
  (await call(owner, "pet/list?ownerId=" + owner.id))[0].name,
  "小满",
);
const types = await call(null, "service-type/list");
await call(admin, "service-type/description", {
  id: types[0].id,
  description: types[0].description,
});
await call(
  owner,
  "service-type/description",
  { id: types[0].id, description: types[0].description },
  false,
);
const temporary = await call(owner, "pet", { ...animal, name: "临时档案" });
await call(owner, "pet/remove", { ownerId: owner.id, id: temporary.id });
assert.equal((await call(owner, "pet/list?ownerId=" + owner.id)).length, 1);
const time = (delay) =>
  new Date(Date.now() + (delay - new Date().getTimezoneOffset()) * 60000)
    .toISOString()
    .slice(0, 19);
const order = (delay = 5, accessMethod = "PASSWORD") =>
  call(owner, "order", {
    ownerId: owner.id,
    petId: pet.id,
    serviceTypeId: types.find((t) => t.name.includes("喂养")).id,
    appointmentTime: time(delay),
    amount: 50,
    accessMethod,
    mentalState: "活泼",
    skinWound: "无",
    vomitDiarrhea: "无",
    medicationRecord: "无",
  });
const accept = (o, user = s, ok = true) =>
  call(user, "order/" + o.id + "/accept?sitterId=" + user.id, null, ok);
const o = await order();
await accept(o, s, false);
for (const user of [s, other])
  await call(admin, "admin/users/" + user.id + "/audit?auditStatus=1", null);
await call(s, "auth/tags", ["擅长猫咪", "喂药护理"]);
assert.equal((await call(s, "auth/me")).tags.length, 2);
assert.ok(
  (await call(admin, "admin/users?approved=true")).find((v) => v.id === s.id),
);
await accept(o);
assert.equal(
  (await call(s, "order/" + o.id)).healthSnapshot.mentalState,
  "活泼",
);
await call(other, "order/" + o.id, undefined, false);
console.log("FR01–05 OK");
const pair = (o) => ({ orderId: o.id, sitterId: s.id });
const pic = readFileSync(
  new URL("../src/images/feeding.webp", import.meta.url),
);
const check = (o, diff = false) =>
  call(s, "handover/check", {
    ...pair(o),
    checkResult: diff ? "DIFFERENT" : "SAME",
    diffDescription: diff ? "抓伤" : "",
    photoUrl: "data:image/webp;base64," + pic.toString("base64"),
  });
const start = (o, ok = true) =>
  call(s, "service-record/" + o.id + "/start?sitterId=" + s.id, null, ok);
await check(o, true);
const handoverNotice = (await call(owner, "notices")).find(
  (n) => n.kind === "HANDOVER" && n.orderId === o.id,
);
assert.ok(handoverNotice);
await call(s, "notices/" + handoverNotice.id + "/read", null);
assert.equal((await call(owner, "notices")).length, 1);
await call(owner, "notices/" + handoverNotice.id + "/read", null);
assert.equal((await call(owner, "notices")).length, 0);
await start(o, false);
await call(s, "credential/view", { orderId: o.id }, false);
await call(owner, "handover/confirm", {
  orderId: o.id,
  ownerId: owner.id,
  confirm: true,
});
const beforeVisit = await call(s, "order/" + o.id);
assert.equal(beforeVisit.credentialStatus, "ACTIVE");
assert.ok(
  beforeVisit.serverTime &&
    beforeVisit.credentialFrom &&
    beforeVisit.credentialUntil,
);
const preview = await call(s, "credential/view", { orderId: o.id });
assert.equal(preview.validUntil, beforeVisit.credentialUntil);
assert.equal(preview.validFrom, beforeVisit.credentialFrom);
assert.ok(preview.code && preview.serverTime);
assert.equal((await call(s, "order/" + o.id)).credentialStatus, "USED");
assert.ok((await call(s, "credential/view", { orderId: o.id })).code);
await call(owner, "credential/view", { orderId: o.id }, false);
await start(o);
assert.equal((await call(s, "order/" + o.id)).credentialUntil ?? null, null);
const incident = (o, level) =>
  call(s, "exception/report", { ...pair(o), level, description: "情况记录" });
const handle = (e, action = "") =>
  call(
    admin,
    "exception/" +
      e.id +
      "/handle?result=" +
      encodeURIComponent("已处理") +
      "&action=" +
      action,
    null,
  );
const alerts = async (recipient, order) =>
  (await call(recipient, "notices")).filter((n) => n.orderId === order.id);
assert.equal((await incident(o, "L1")).status, "CLOSED");
assert.deepEqual(await alerts(admin, o), []);
const l2 = await incident(o, "L2");
const l2Notices = await alerts(admin, o);
assert.deepEqual(l2Notices.map((n) => n.kind), ["L2"]);
assert.equal(Number(l2Notices[0].urgent), 0);
assert.deepEqual(await alerts(owner, o), []);
assert.deepEqual(await alerts(s, o), []);
const begin = (e) => call(admin, "exception/" + e.id + "/intervene", null);
await call(s, "exception/" + l2.id + "/intervene", null, false);
await begin(l2);
assert.equal((await call(s, "order/" + o.id)).status, "L2_PROCESSING");
await handle(l2);
assert.equal((await call(s, "order/" + o.id)).status, "IN_SERVICE");
const finish = async (o, n, complete, duration) => {
  const data = new FormData();
  data.set("orderId", o.id);
  data.set("sitterId", s.id);
  for (let i = 0; i < n; i++)
    data.append(
      "files",
      new Blob([pic], { type: "image/webp" }),
      "sample.webp",
    );
  await call(s, "service-record/photos", data);
  const body = {
    ...pair(o),
    duration,
    photoCount: n,
    checklistJson: JSON.stringify({
      feed: true,
      water: complete,
      litter: complete,
      window: complete,
    }),
    remark: "已完成",
  };
  await call(s, "service-record/finish", { ...body, photoCount: n + 1 }, false);
  assert.equal((await call(s, "order/" + o.id)).status, "IN_SERVICE");
  await call(s, "service-record/finish", body);
  const report = await call(owner, "report/order/" + o.id);
  assert.equal(report.photos.length, n);
  assert.equal(report.id, (await call(s, "report/generate", body)).id);
  return report;
};
const report = await finish(o, 3, true, 20);
assert.equal(report.trustScore, 75);
assert.ok(report.duration < 20);
assert.ok(
  (await call(owner, "notices")).find(
    (n) => n.kind === "REPORT" && n.orderId === o.id,
  ),
);
assert.ok((await call(s, "order/" + o.id)).credentialUntil);
assert.equal((await call(admin, "order/" + o.id)).credentialViews.length, 2);
assert.ok(!(await call(owner, "order/" + o.id)).credentialViews);
assert.equal(report.events.length, 2);
const confirm = (confirm) =>
  call(owner, "report/confirm", {
    orderId: o.id,
    confirm,
    remark: confirm ? "认可" : "照片有异议",
  });
await confirm(false);
const dispute = (await call(admin, "admin/exceptions")).find(
  (e) => e.orderId === o.id && e.level === "异议",
);
assert.ok(dispute);
await handle(dispute);
await confirm(true);
await call(owner, "evaluation", {
  ...pair(o),
  ownerId: owner.id,
  content: "满意",
  attitudeScore: 5,
  completionScore: 4,
});
assert.equal((await call(owner, "order/" + o.id)).status, "EVALUATED");
console.log("FR06–10,13 OK");
const low = await order(120);
await accept(low);
await check(low);
assert.equal((await call(s, "order/" + low.id)).credentialStatus, "PENDING");
await call(s, "credential/view", { orderId: low.id }, false);
await start(low);
assert.equal((await finish(low, 1, false, 1)).trustScore, 0);
assert.ok(
  (await call(admin, "admin/low-score-orders")).some(
    (t) => t.id === low.id && t.trustScore === 0,
  ),
);
const emergency = await order(4, "KEY");
await accept(emergency);
await check(emergency);
await start(emergency);
const e = await incident(emergency, "L3");
assert.equal(
  (await call(owner, "order/" + emergency.id)).status,
  "L3_SUSPENDED",
);
const urgent = (await call(owner, "notices"))[0];
assert.equal(urgent.kind, "L3");
assert.equal(urgent.orderId, emergency.id);
assert.equal(Number(urgent.urgent), 1);
const adminAlerts = await call(admin, "notices");
const adminUrgent = adminAlerts.filter((n) => n.orderId === emergency.id);
assert.deepEqual(adminUrgent.map((n) => n.kind), ["L3"]);
assert.equal(Number(adminUrgent[0].urgent), 1);
assert.notEqual(adminUrgent[0].id, urgent.id);
assert.ok(adminAlerts.indexOf(adminUrgent[0]) < adminAlerts.findIndex((n) => n.id === l2Notices[0].id));
await call(admin, "notices/" + adminUrgent[0].id + "/read", null);
assert.deepEqual(await alerts(admin, emergency), []);
assert.equal((await alerts(owner, emergency))[0].id, urgent.id);
assert.equal((await alerts(admin, o))[0].id, l2Notices[0].id);
await begin(e);
assert.equal(
  (await call(owner, "order/" + emergency.id)).status,
  "L3_PROCESSING",
);
const event = async (id) =>
  (await call(admin, "admin/exceptions")).find((v) => v.id === id);
const started = await event(e.id);
assert.equal(started.status, "PROCESSING");
assert.ok(started.startedAt && !started.resolvedAt);
assert.ok((await call(admin, "stats/overview")).avgL3ResponseTime != null);
await begin(e);
assert.equal((await event(e.id)).startedAt, started.startedAt);
await handle(e, "REASSIGN");
assert.ok((await event(e.id)).resolvedAt);
const afterClosure = await call(owner, "notices");
assert.equal(afterClosure[0].kind, "REISSUE");
const previousNotice = afterClosure.find((n) => n.id === urgent.id);
assert.equal(Number(previousNotice.urgent), 0);
assert.match(previousNotice.message, /已处理/);
await call(owner, "notices/" + afterClosure[0].id + "/read", null);
assert.ok(
  (await call(owner, "notices")).find(
    (n) => n.kind === "L3" && n.orderId === emergency.id,
  ),
);
assert.equal((await call(owner, "order/" + emergency.id)).status, "CANCELLED");
const free = await order();
await call(owner, "order/" + free.id + "/cancel-free", null);
const c = await order();
await accept(c);
const apply = (user, ok = true) =>
  call(
    user,
    "cancel-apply",
    {
      orderId: c.id,
      applyUserId: user.id,
      applyRole: user.role,
      reason: "行程变动",
    },
    ok,
  );
let a = await apply(owner);
await apply(owner, false);
await call(
  admin,
  "cancel-apply/" + a.id + "/audit?pass=false&remark=retry",
  null,
);
a = await apply(s);
await call(admin, "admin/cancel-applies/" + a.id + "/audit", {
  pass: true,
  remark: "同意",
});
assert.equal((await call(owner, "order/" + c.id)).status, "CANCELLED");
const returned = await order();
await accept(returned);
const app = await call(s, "cancel-apply", {
  orderId: returned.id,
  applyUserId: s.id,
  applyRole: s.role,
  reason: "临时不能到岗",
});
const path = "admin/cancel-applies/" + app.id + "/audit";
const review = { pass: true, remark: "同意退单", reassign: true };
await call(admin, path, { ...review, pass: false }, false);
await call(admin, path, review);
await call(admin, path, review, false);
const closed = await call(owner, "order/" + returned.id);
assert.equal(closed.credentialStatus, "EXPIRED");
assert.ok(closed.replacementOrderId);
const next = await call(owner, "order/" + closed.replacementOrderId);
assert.equal(next.status, "PENDING_ACCEPT");
assert.equal(next.originalOrderId, returned.id);
assert.equal(next.healthSnapshot.mentalState, "活泼");
assert.equal((await call(admin, "order/" + next.id)).previousSitterId, s.id);
assert.equal(
  (await call(s, "order/list")).some((o) => o.id === next.id),
  false,
);
assert.ok((await call(other, "order/list")).some((o) => o.id === next.id));
await accept(next, s, false);
await call(admin, "admin/assign", { orderId: next.id, sitterId: other.id });
assert.equal((await call(other, "order/" + next.id)).status, "ACCEPTED");
const race = await order();
const results = await Promise.allSettled([accept(race), accept(race, other)]);
assert.equal(results.filter((x) => x.status === "fulfilled").length, 1);
const stats = await call(admin, "stats/overview");
assert.ok(
  stats.avgL3ResponseTime != null &&
    stats.avgConfirmTime != null &&
    stats.dailyOrders &&
    stats.avgCompletion === 4,
);
const overdue = await order();
await call(admin, "admin/assign", { ...pair(overdue) }, false);
console.log(
  "FR11,12,14,15 OK",
  count,
  "requests; dispatch test:",
  overdue.id,
  s.id,
);
