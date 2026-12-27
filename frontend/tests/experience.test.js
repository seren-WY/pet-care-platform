import {
  checkInWindow,
  waitingInfo,
  verifiedUser,
  auditLabel,
  taskLabels,
  serviceFor,
  recordBody,
} from "../src/serviceView.js";
import { mergeOrder, order, service } from "../src/api.js";
import test from "node:test";
import assert from "node:assert/strict";
import {
  createDrafts,
  filters,
  prioritized,
  checklist,
  readableTime,
} from "../src/experience.js";

test("签到时间窗包含前后 30 分钟的边界，缺少时间时不误报", () => {
  const scheduled = Date.parse("2030-06-09T12:30:00");
  const from = scheduled - 1800000,
    until = scheduled + 1800000;
  assert.deepEqual(checkInWindow(scheduled, from - 1), {
    early: true,
    boundary: from,
  });
  assert.equal(checkInWindow(scheduled, from), null);
  assert.equal(checkInWindow(scheduled, until), null);
  assert.deepEqual(checkInWindow(scheduled, until + 1), {
    early: false,
    boundary: until,
  });
  assert.equal(checkInWindow(null, from), null);
});
test("进入服务后清除签到前凭证截止时间", () => {
  const detail = mergeOrder(
    { id: 7, credentialUntil: "2030-12-21T09:50:00" },
    {
      id: 7,
      status: "IN_SERVICE",
      serverTime: "2030-12-21T09:00:00",
      credentialStatus: "USED",
    },
  );
  assert.equal(detail.credentialUntil, null);
});
function memory() {
  const data = new Map();
  return {
    get length() {
      return data.size;
    },
    key: (i) => [...data.keys()][i],
    getItem: (k) => data.get(k) ?? null,
    setItem: (k, v) => data.set(k, v),
    removeItem: (k) => data.delete(k),
  };
}

test("草稿按账号、服务隔离，清空仅影响当前账号", () => {
  const tab = memory(),
    storage = () => tab;
  const a = createDrafts(1, storage),
    b = createDrafts(11, storage);
  a.save(0, {
    petId: 1,
    skinWound: "一号",
    code: "不应保留",
    owner: 1,
    service: { price: 88 },
  });
  a.save(1, { petId: 2, skinWound: "二号" });
  b.save(0, { petId: 3, skinWound: "三号" });
  const reloaded = createDrafts(1, storage);
  assert.deepEqual(reloaded.read(0), { petId: 1, skinWound: "一号" });
  assert.equal(createDrafts(1, memory).read(1), null);
  reloaded.remove(0);
  assert.equal(createDrafts(1, storage).read(0), null);
  assert.equal(reloaded.read(1).petId, 2);
  reloaded.clear();
  assert.equal(tab.length, 1);
  assert.equal(createDrafts(11, storage).read(0).skinWound, "三号");
});
test("接口版恢复草稿不覆盖当前用户、服务、目录价格，不保留凭证", () => {
  const tab = memory(),
    d = createDrafts(1, () => tab);
  const form = { ownerId: 1, serviceTypeId: 7, amount: 58 };
  d.save(7, {
    ownerId: 5,
    serviceTypeId: 8,
    amount: 32,
    petId: 4,
    accessMethod: "KEY",
    accessCredential: "凭证",
    appointmentTime: "2030-02-11T10:00:00",
  });
  assert.deepEqual(d.restore(7, form, [{ id: 4 }], true), {
    ...form,
    petId: 4,
    accessMethod: "KEY",
    appointmentTime: "2030-02-11T10:00:00",
  });
  assert.equal(d.restore(7, form, [{ id: 4 }], false).amount, 32);
});
test("宠物被移除后不把该宠物的健康快照套用到另一只宠物", () => {
  const tab = memory(),
    d = createDrafts(1, () => tab);
  d.save(1, {
    petId: 3,
    mentalState: "异常",
    skinWound: "擦伤",
    accessMethod: "KEY",
  });
  const restored = d.restore(
    1,
    { petId: 1, mentalState: "正常", skinWound: "无" },
    [{ id: 1 }],
  );
  assert.equal(restored.petId, undefined);
  assert.equal(restored.mentalState, "正常");
  assert.equal(restored.skinWound, "无");
  assert.equal(restored.accessMethod, "KEY");
});
test("存储被禁用时仅保留页面内的副本", () => {
  const d = createDrafts(1, () => {
    throw Error("unavailable");
  });
  const form = { petId: 2, mentalState: "正常" };
  assert.equal(d.save(0, form), false);
  form.mentalState = "修改";
  assert.equal(d.read(0).mentalState, "正常");
  d.clear();
  assert.equal(d.read(0), null);
});
test("紧急订单优先显示，同类保持原顺序，不修改原订单和状态", () => {
  const original = Object.freeze(
    ["待接单", "服务中", "待客服介入", "紧急挂起", "已接单", "紧急挂起"].map(
      (status, id) =>
        Object.freeze({ id, status, request: id === 3 || id === 4 }),
    ),
  );
  const frontStatus = (o) => o.status;
  const result = prioritized(original, frontStatus);
  assert.deepEqual(
    result.map((o) => o.id),
    [3, 5, 2, 0, 1, 4],
  );
  assert.equal(frontStatus(result[0]), "紧急挂起");
  assert.equal(frontStatus(result.at(-1)), "已接单");
  assert.equal(original[4].status, "已接单");
  assert.deepEqual(
    filters(result, frontStatus, "全部").map((o) => o.count),
    [6, 2, 1, 1, 1, 1],
  );
});
test("接口状态筛选保留原始枚举和未知状态", () => {
  assert.deepEqual(
    filters(["ACCEPTED", "NEW", "ACCEPTED"], (s) => s, "", {
      ACCEPTED: "已接单",
    }),
    [
      { value: "", label: "全部", count: 3 },
      { value: "ACCEPTED", label: "已接单", count: 2 },
      { value: "NEW", label: "NEW", count: 1 },
    ],
  );
});
test("报告展示区分否、是和缺失项，兼容不完整的数据", () => {
  assert.deepEqual(
    checklist(
      '{"feed":true,"water":"false","window":0,"litter":"1","extra":null}',
    ),
    [
      ["添粮", true],
      ["换水", false],
      ["门窗检查", false],
      ["清理排泄物", true],
    ],
  );
  assert.deepEqual(checklist(["补水", "清理排泄物"]), [
    ["补水", true],
    ["清理排泄物", true],
  ]);
  assert.deepEqual(checklist("不完整的 JSON"), []);
  assert.equal(readableTime(undefined), "");
  assert.equal(readableTime("时间待定"), "时间待定");
});

test("按新详情更新订单且保留列表提供的服务编号和宠物资料", () => {
  const old = order({
    id: 9,
    ownerId: 1,
    status: "PENDING_ACCEPT",
    pet: { name: "年糕" },
    serviceTypeId: 4,
  });
  const next = mergeOrder(old, {
    order: { orderId: 9, orderStatus: "ACCEPTED", sitter: { id: 8 } },
  });
  assert.equal(next.state, "ACCEPTED");
  assert.equal(next.sitterId, 8);
  assert.equal(next.pet.name, "年糕");
  assert.equal(next.serviceTypeId, 4);
  assert.equal(mergeOrder(next, { state: "IN_SERVICE" }).state, "IN_SERVICE");
  assert.equal(mergeOrder(next, { sitterId: null }).sitterId, null);
  assert.equal(old.state, "PENDING_ACCEPT");
  assert.equal(order({ status: "报告异议" }).state, "报告异议");
});

test("服务目录、服务执行和报告使用同一组代遛项目", () => {
  const items = [
    service({ serviceTypeId: 13, typeName: "上门喂养" }),
    service({ id: 21, name: "上门代遛" }),
  ];
  assert.equal(serviceFor({ serviceTypeId: "21" }, items).walk, true);
  assert.equal(serviceFor({ serviceName: "上门代遛" }, []).walk, true);
  assert.equal(serviceFor({ serviceTypeId: 13 }, items).walk, false);
  assert.equal(serviceFor({ serviceTypeId: "21" }, items).name, "上门代遛");
  assert.deepEqual(Object.keys(taskLabels(true)), [
    "leash",
    "outdoor",
    "litter",
    "water",
    "window",
  ]);
  assert.deepEqual(checklist('{"leash":true,"outdoor":false,"water":true}'), [
    ["检查牵引绳", true],
    ["户外遛行", false],
    ["补水", true],
  ]);
  assert.deepEqual(checklist({ water: 1 }, true), [["补水", true]]);
  assert.deepEqual(checklist(["leash", "water"]), [
    ["检查牵引绳", true],
    ["补水", true],
  ]);
});

test("选图数优先且服务记录只提交接口约定字段", () => {
  const record = { photoCount: 5, duration: 30, remark: "已补水" };
  const body = recordBody(1, 2, record, { water: true }, ["preview"]);
  assert.deepEqual(body, {
    orderId: 1,
    sitterId: 2,
    photoCount: 1,
    duration: 30,
    checklistJson: '{"water":true}',
    remark: "已补水",
  });
  assert.equal(recordBody(1, 2, record, {}, []).photoCount, 5);
});

test("等待时长以最近一次进入接单大厅为准，明确截止时间优先，缺少口径时不推测超时", () => {
  const t = Date.now(),
    min = 60000;
  assert.equal(waitingInfo({ created: t }, t + 30 * min, 30).overdue, true);
  assert.equal(waitingInfo({ createTime: t, acceptDeadline: t + 45 * min }, t, 30).minutes, 45);
  assert.equal(waitingInfo({ createTime: t, acceptDeadline: t }, t, 30).minutes, 0);
  assert.equal(
    waitingInfo({ created: t, pendingSince: t + 29 * min }, t + 30 * min, 30)
      .overdue,
    false,
  );
  assert.equal(
    waitingInfo({ created: t, acceptDeadline: t + 35 * min }, t + 30 * min, 30)
      .overdue,
    false,
  );
  assert.equal(waitingInfo({ created: t }, t + 45 * min, 0).overdue, false);
  assert.equal(
    waitingInfo({ createdAt: new Date(t).toISOString() }, t + 45 * min).waiting,
    "已等待 45 分钟",
  );
  assert.equal(waitingInfo({ acceptTimeout: true }, t).overdue, true);
});
test("实名状态与资质状态独立处理，交接差异不会跳过宠主确认", () => {
  for (const s of [0, 2, "0", null, undefined])
    assert.equal(verifiedUser({ realNameStatus: s, auditStatus: 1 }), false);
  assert.equal(verifiedUser({ realNameStatus: "1" }), true);
  assert.equal(auditLabel("0"), "待审核");
  assert.equal(auditLabel(1), "通过");
  assert.equal(auditLabel(2), "驳回");
  const d = order({
    order: { id: 5, status: "HANDOVER_DIFFERENT" },
    handover: { diffDescription: "食欲下降" },
  });
  assert.equal(d.state, "交接差异");
  assert.equal(d.handover.diffDescription, "食欲下降");
});
test("预留操作默认关闭，不能使用外部地址；多张服务照与订单一起提交", async () => {
  const { optionalActions, serviceFiles } =
    await import("../src/extensions.js");
  assert.ok(Object.values(optionalActions()).every((v) => v === null));
  assert.equal(
    optionalActions({ VITE_ASSIGN_PATH: "//invalid.test" }).assign,
    null,
  );
  assert.equal(
    typeof optionalActions({ VITE_ASSIGN_PATH: "/orders/assign" }).assign,
    "function",
  );
  const files = serviceFiles(5, 6, [new Blob(["1"]), new Blob(["2"])]);
  assert.equal(files.get("orderId"), "5");
  assert.equal(files.get("sitterId"), "6");
  assert.equal(files.getAll("files").length, 2);
});
