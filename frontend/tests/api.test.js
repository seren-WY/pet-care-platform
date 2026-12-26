import test from "node:test";
import assert from "node:assert/strict";
import { createServer } from "node:http";
import {
  api,
  http,
  account,
  rows,
  setToken,
  normalizeState,
  order,
  trend,
  distributions,
  orderTrend,
  states,
  resolvedItem,
} from "../src/api.js";
test("HTTP 接口契约与错误处理", async (t) => {
  let actual;
  const server = createServer(async (req, res) => {
    let raw = "";
    for await (const chunk of req) raw += chunk;
    actual = [
      req.method,
      decodeURIComponent(req.url.replaceAll("+", " ")),
      raw ? JSON.parse(raw) : undefined,
    ];
    res.setHeader("Content-Type", "application/json");
    res.end(
      JSON.stringify(
        req.url.endsWith("/99")
          ? { code: 400, msg: "状态不符" }
          : { code: 200, data: { records: [1] } },
      ),
    );
  });
  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  t.after(() => server.close());
  http.defaults.baseURL = "http://127.0.0.1:" + server.address().port + "/api";
  http.defaults.proxy = false;
  const b = { orderId: 7 };
  const cases = [
    ["register", "auth/register", b],
    ["login", "auth/login", b],
    ["logout", "auth/logout", null],
    ["notices", "notices", undefined],
    ["readNotice", "notices/7/read", null, 7],
    ["intervene", "exception/7/intervene", null, 7],
    ["profile", "auth/me", undefined],
    ["describeService", "service-type/description", b],
    ["tags", "auth/tags", ["擅长猫咪"]],
    ["users", "admin/users?approved=false", undefined],
    ["realName", "auth/real-name/1", null, 1],
    ["pet", "pet", b],
    ["pets", "pet/list?ownerId=1", undefined, 1],
    ["services", "service-type/list", undefined],
    ["create", "order", b],
    ["detail", "order/7", undefined, 7],
    ["orders", "order/list", undefined],
    ["mine", "order/owner/1", undefined, 1],
    ["accept", "order/7/accept?sitterId=2", null, 7, 2],
    ["cancel", "order/7/cancel-free", null, 7],
    ["check", "handover/check", b],
    ["start", "service-record/7/start?sitterId=2", null, 7, 2],
    ["finish", "service-record/finish", b],
    ["generate", "report/generate", b],
    ["report", "report/order/7", undefined, 7],
    ["confirm", "report/confirm", b],
    ["incident", "exception/report", b],
    ["handle", "exception/8/handle?result=已处理", null, 8, "已处理"],
    ["apply", "cancel-apply", b],
    [
      "auditQuery",
      "cancel-apply/9/audit?pass=false&remark=不同意",
      null,
      9,
      false,
      "不同意",
    ],
    ["evaluate", "evaluation", b],
    ["low", "admin/low-score-orders", undefined],
    ["exceptions", "admin/exceptions", undefined],
    ["applications", "admin/cancel-applies", undefined],
    [
      "audit",
      "admin/cancel-applies/9/audit",
      { pass: true, remark: "同意" },
      9,
      true,
      "同意",
    ],
    ["auditUser", "admin/users/2/audit?auditStatus=1", null, 2, 1],
    ["overview", "stats/overview", undefined],
  ];
  assert.equal(cases.length, Object.keys(api).length);
  for (const [key, url, body, ...args] of cases) {
    const result = await api[key](...(args.length ? args : body ? [body] : []));
    assert.deepEqual(
      actual,
      [body === undefined ? "GET" : "POST", "/api/" + url, body ?? undefined],
      key,
    );
    assert.deepEqual(rows(result), [1]);
  }
  await assert.rejects(api.detail(99), (e) => {
    assert.equal(e.status, undefined);
    assert.equal(e.code, 400);
    return /状态不符/.test(e.message);
  });
  assert.equal(
    account({ user: { id: 1, role: "PET_OWNER" }, token: "example" }).id,
    1,
  );
  assert.equal(http.defaults.headers.common.Authorization, "Bearer example");
  setToken(null);
  assert.equal(http.defaults.headers.common.Authorization, undefined);
});
test("状态归一与数据适配", () => {
  assert.equal(normalizeState("待交接核验"), "PENDING_HANDOVER");
  assert.equal(normalizeState("凭证生效"), "ACCESS_ACTIVE");
  assert.equal(normalizeState("REPORT_CONFIRMED"), "COMPLETED");
  assert.equal(normalizeState("VERIFIED"), "HANDOVER_CHECKED");
  const o = order({
    orderId: 7,
    status: "已接单",
    sitter: { id: 2 },
    pet: { name: "咪咪" },
    healthSnapshot: { mentalState: "正常" },
  });
  assert.equal(o.id, 7);
  assert.equal(o.state, "ACCEPTED");
  assert.equal(o.sitterId, 2);
  assert.equal(o.health.mentalState, "正常");
  assert.deepEqual(trend({ dailyOrders: [{ date: "2026-12-19", count: 3 }] }), [
    ["2026-12-19", 3],
  ]);
});

test("DashboardVO 分布、订单日期分组及异常状态", () => {
  const groups = distributions({
    orderStatusCount: { L2_WAITING_CS: 2 },
    exceptionLevelCount: { L2: 2 },
    scoreDistribution: [0, 0, 1, 0, 0, 0, 0, 0, 0, 3],
  });
  assert.deepEqual(groups[0], ["订单状态", [["L2_WAITING_CS", 2]]]);
  assert.deepEqual(groups[2][1][2], ["20–29", 1]);
  assert.deepEqual(groups[2][1][9], ["90–100", 3]);
  assert.equal(states.L2_WAITING_CS, "待客服介入");
  assert.equal(states.L3_SUSPENDED, "紧急挂起");
  assert.equal(resolvedItem({ status: "CLOSED" }), true);
  assert.deepEqual(
    orderTrend([
      { createTime: "2026-12-17T00:01:00" },
      { createTime: "2026-12-16T12:00:00" },
      { createTime: "2026-12-17T10:00:00" },
      {},
    ]),
    [
      { date: "2026-12-16", count: 1 },
      { date: "2026-12-17", count: 2 },
    ],
  );
});
