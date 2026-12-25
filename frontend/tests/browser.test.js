import { test, before, after } from "node:test";
import assert from "node:assert/strict";
import { resolve } from "node:path";
import { pathToFileURL } from "node:url";
import { chromium } from "playwright-core";

// Run npm run build and npm run offline before this suite. All API calls are local fixtures.
let browser;
before(async () => {
  browser = await chromium.launch({
    channel: process.env.PAWDAY_BROWSER || "chrome",
    headless: true,
  });
});
after(async () => {
  await browser?.close();
});
const photo = resolve("src/images/walking.webp");
const text = (page, label) => page.getByText(label, { exact: true }).first();
async function setup(t, handle) {
  const p = await browser.newPage({
    viewport: { width: 1366, height: 940 },
    reducedMotion: "reduce",
  });
  p.setDefaultTimeout(9000);
  const errors = [];
  p.on("pageerror", (e) => errors.push(e.message));
  p.on("console", (m) => {
    if (m.type() === "error") errors.push(m.text().slice(0, 140));
  });
  t.after(async () => {
    await p.close();
    assert.deepEqual(errors, []);
  });
  if (!handle) {
    await p.goto(pathToFileURL(resolve("PawDay.html")).href);
    await p.locator(".hero").waitFor();
    return p;
  }
  await p.route("**/*", async (route) => {
    const req = route.request(),
      url = new URL(req.url());
    if (url.hostname !== "pawday.test") return route.abort();
    if (!url.pathname.startsWith("/api/")) {
      const path = url.pathname === "/" ? "/index.html" : url.pathname;
      return route.fulfill({ path: resolve("dist" + path) });
    }
    const payload = await handle(url.pathname.slice(5), req.postDataJSON());
    await route.fulfill({
      json: payload?.code ? payload : { code: 200, data: payload },
    });
  });
  await p.goto("http://pawday.test/?mode=api");
  return p;
}
async function signIn(p) {
  await p.getByPlaceholder("用户名").fill("test");
  await p.getByPlaceholder("密码", { exact: true }).fill("test");
  await p.getByRole("button", { name: "登录" }).click();
}
async function close(p) {
  await p.keyboard.press("Escape");
  await p.locator(".el-drawer").waitFor({ state: "detached" });
}

test("接口版 · 接单、核验、服务、报告失败重试、确认与评价无需手动刷新", async (t) => {
  const item = {
    id: 7,
    ownerId: 1,
    serviceTypeId: 44,
    petId: 6,
    petName: "布丁",
    amount: 49,
    appointmentTime: "2030-12-21T09:00:00",
    status: "PENDING_ACCEPT",
  };
  let role = "SITTER",
    staleRead = false,
    failRead = false;
  const calls = [],
    posts = [];
  const p = await setup(t, (k, data) => {
    calls.push(k);
    switch (k) {
      case "auth/login":
        return { id: role === "SITTER" ? 2 : 1, role, realNameStatus: 1 };
      case "pet/list":
        return [{ id: 6, type: "DOG", name: "布丁" }];
      case "service-type/list":
        return [{ id: 44, name: "上门代遛", price: 49 }];
      case "order/owner/1":
      case "order/list":
        return [item];
      case "order/7":
        if (staleRead) {
          staleRead = false;
          return { ...item, status: "IN_SERVICE" };
        }
        if (failRead) {
          failRead = false;
          return { code: 503, msg: "稍后刷新" };
        }
        return {
          order: {
            orderId: item.id,
            orderStatus: item.status,
            sitterId: item.sitterId,
          },
        };
      case "order/7/accept":
        item.status = "ACCEPTED";
        item.sitterId = 2;
        failRead = true;
        return true;
      case "handover/check":
        item.status = "HANDOVER_CHECKED";
        return { orderStatus: item.status };
      case "service-record/7/start":
        item.status = "IN_SERVICE";
        return true;
      case "service-record/finish":
        item.status = "REPORT_PENDING";
        posts.push(data);
        return true;
      case "report/generate":
        staleRead = posts.length === 2;
        posts.push(data);
        return posts.length === 2 ? { code: 500, msg: "报告生成失败" } : true;
      case "report/order/7":
        return { orderId: 7, trustScore: 100, ...posts[0] };
      case "report/confirm":
        item.status = "COMPLETED";
        return true;
      case "evaluation":
        item.status = "EVALUATED";
        return true;
      default:
        return { code: 400, msg: "未预期的请求" };
    }
  });
  const click = (label) => text(p, label).click();
  await signIn(p);
  await p.locator(".order").first().click();
  await click("确认接单");
  await click("刷新订单进度");
  await text(p, "交接核验").waitFor();
  assert.equal(calls.filter((k) => k === "order/7/accept").length, 1);
  assert.equal(await p.locator(".order").count(), 0);
  await click("存在差异");
  assert.ok(await text(p, "提交核验").isDisabled());
  await click("一致");
  await click("提交核验");
  await text(p, "请先添加核验照片").waitFor();
  assert.equal(calls.includes("handover/check"), false);
  await p.locator("input[type=file]").setInputFiles(photo);
  await click("提交核验");
  await click("开始服务");
  await text(p, "服务执行").waitFor();
  assert.match(await p.locator(".detail h3").first().innerText(), /上门代遛/);
  assert.deepEqual(await p.locator(".detail .el-checkbox").allInnerTexts(), [
    "检查牵引绳",
    "户外遛行",
    "清理排泄物",
    "补水",
    "门窗检查",
  ]);
  await p.locator(".detail .el-input-number input").first().fill("30");
  await click("结束服务并生成报告");
  await text(p, "请至少添加 1 张服务照片").waitFor();
  assert.equal(calls.includes("service-record/finish"), false);
  await p
    .locator("input[type=file]")
    .setInputFiles([photo, resolve("src/images/feeding.webp")]);
  await p.getByLabel("移除照片 2").click();
  assert.equal(await p.locator(".detail .el-input-number").count(), 1);
  assert.match(await p.locator(".task-summary").innerText(), /1 张照片/);
  await click("检查牵引绳");
  assert.match(await p.locator(".task-summary").innerText(), /1 \/ 5/);
  await click("结束服务并生成报告");
  await p.getByRole("button", { name: "重新生成报告", exact: true }).click();
  await text(p, "刷新订单进度").waitFor();
  assert.equal(await text(p, "结束服务并生成报告").count(), 0);
  await click("刷新订单进度");
  await text(p, "查看服务报告").waitFor();
  await p.locator(".detail .el-loading-mask").waitFor({ state: "hidden" });
  assert.equal(
    await p.getByRole("button", { name: "重新生成报告" }).count(),
    0,
  );
  assert.equal(calls.filter((k) => k === "service-record/finish").length, 1);
  assert.equal(posts.length, 3);
  assert.equal(posts[0].photoCount, 1);
  assert.equal(JSON.parse(posts[0].checklistJson).leash, true);
  assert.deepEqual(posts[1], posts[0]);
  assert.deepEqual(posts[2], posts[0]);
  await close(p);
  await click("退出");
  role = "PET_OWNER";
  await signIn(p);
  await p.locator(".report-shortcut").click();
  await p.locator(".visit").waitFor();
  assert.doesNotMatch(
    await p.locator(".visit").innerText(),
    /leash|outdoor|换水/,
  );
  await click("确认服务完成");
  await p.getByPlaceholder("写下服务体验").fill("细心");
  assert.equal(await p.locator(".report-shortcut").count(), 0);
  assert.equal(await p.locator(".order em").first().innerText(), "已完成");
  await click("提交评价");
  await p.locator(".detail em").getByText("已评价", { exact: true }).waitFor();
  assert.equal(await p.locator(".order em").first().innerText(), "已评价");
});

test("接口版 · 看板支持分布、趋势、混合与无数据，刷新后也能绘制", async (t) => {
  const groups = {
    statusDistribution: { COMPLETED: 2 },
    exceptionDistribution: { L1: 2 },
    scoreDistribution: { "80-100": 2 },
  };
  const line = {
    dailyOrders: [
      { date: "2026-12-19", count: 2 },
      { date: "2026-12-20", count: 4 },
    ],
  };
  let summary = { ...groups, ...line };
  const p = await setup(t, (k) =>
    k === "auth/login" ? { id: 3, role: "ADMIN" } : summary,
  );
  await signIn(p);
  const check = async (n) => {
    if (n === 0) await text(p, "暂无统计图表数据").waitFor();
    else
      await p
        .locator(".charts canvas")
        .nth(n - 1)
        .waitFor();
    await p.waitForFunction(
      (n) => document.querySelectorAll(".charts canvas").length === n,
      n,
    );
    assert.equal(await p.locator(".charts canvas").count(), n);
    assert.equal(
      await p.evaluate(() =>
        [...document.querySelectorAll("canvas")].every(
          (el) => el.width && el.height,
        ),
      ),
      true,
    );
  };
  await check(4);
  const width = (await p.locator(".charts").boundingBox()).width;
  assert.equal((await p.locator(".trend").boundingBox()).width, width);
  for (const [data, n] of [
    [line, 1],
    [groups, 3],
    [{}, 0],
    [{ ...groups, ...line }, 4],
  ]) {
    summary = data;
    await p.setViewportSize({ width: 390, height: 844 });
    await text(p, "刷新").click();
    await check(n);
  }
});
test("离线版 · 手机首屏、优先报告、核验前后凭证及服务评价", async (t) => {
  const p = await setup(t);
  const click = (label) => text(p, label).click();
  const change = async (role) => {
    await p.locator(".switch").click();
    await click("演示 · " + role + "端");
  };
  const first = () => p.locator(".order").first().click();
  await p.setViewportSize({ width: 390, height: 844 });
  const visibleServices = async () => {
    const y = (await p.locator(".main-nav").boundingBox()).y;
    const rect = await p.locator(".service").last().boundingBox();
    assert.ok(rect.y + rect.height <= y);
  };
  await visibleServices();
  await p.locator(".report-shortcut").click();
  await p.locator(".visit").waitFor();
  await click("确认服务完成");
  await close(p);
  await visibleServices();
  await p.locator(".service").first().click();
  await p.getByPlaceholder("街道、小区及门牌号").fill("测试用地址");
  await click("发布预约");
  await change("宠托师");
  await first();
  await click("确认接单");
  assert.equal(await text(p, "查看模拟密码").count(), 0);
  await click("前往交接核验");
  assert.equal(await text(p, "查看模拟密码").count(), 0);
  await p.locator("input[type=file]").setInputFiles(photo);
  await click("提交核验");
  await text(p, "查看模拟密码").waitFor();
  assert.match(await p.locator(".entry-window").innerText(), /凭证已生效/);
  await click("开始服务");
  await p.locator("input[type=file]").setInputFiles(photo);
  await click("结束服务并生成报告");
  await p.locator(".visit").waitFor();
  await text(p, "查看模拟密码").click();
  await p.getByText(/隐藏密码/).click();
  await text(p, "查看模拟密码").click();
  assert.equal(
    await p.evaluate(
      () => JSON.parse(localStorage.pawday).orders[0].logs.length,
    ),
    2,
  );
  await close(p);
  await change("宠主");
  await p.locator(".report-shortcut").click();
  await click("确认服务完成");
  await p.getByPlaceholder("写下服务体验").fill("细心");
  await click("提交评价");
  await p.locator(".detail em").getByText("已评价", { exact: true }).waitFor();
  await close(p);
  await change("管理员");
  await p.locator("canvas").nth(4).waitFor();
});

test("接口版 · 标签写入失败不会误报成功，重登后读取本机保存的标签", async (t) => {
  const p = await setup(t, (k) =>
    k === "auth/login" ? { id: 2, role: "SITTER", realNameStatus: 1 } : [],
  );
  await signIn(p);
  await text(p, "个人中心").click();
  await text(p, "擅长猫咪").click();
  await p.evaluate(() => {
    const write = Storage.prototype.setItem;
    Storage.prototype.setItem = function (key, value) {
      if (key === "pawday:tags:2") {
        Storage.prototype.setItem = write;
        throw new DOMException("Storage full", "QuotaExceededError");
      }
      return write.call(this, key, value);
    };
  });
  await text(p, "保存标签").click();
  await text(p, "未能保存标签，请检查浏览器存储设置").waitFor();
  assert.equal(await text(p, "标签已保存在当前浏览器").count(), 0);
  await text(p, "保存标签").click();
  await text(p, "标签已保存在当前浏览器").waitFor();
  await text(p, "退出").click();
  await signIn(p);
  await text(p, "个人中心").click();
  await text(p, "擅长猫咪").waitFor();
  assert.ok(await p.getByRole("checkbox", { name: "擅长猫咪" }).isChecked());
});
test("接口版 · 未实名时引导认证，只有实名成功才出现接单按钮", async (t) => {
  const calls = [];
  const item = {
    id: 8,
    status: "PENDING_ACCEPT",
    appointmentTime: "2030-12-23T08:00:00",
    serviceTypeId: 1,
    createTime: Date.now() - 3600000,
    acceptTimeout: true,
  };
  const p = await setup(t, (k) => {
    calls.push(k);
    switch (k) {
      case "auth/login":
        return { id: 2, role: "SITTER", realNameStatus: 0 };
      case "auth/real-name/2":
        return { realNameStatus: 1 };
      case "order/list":
        return [item];
      case "order/8":
        return item;
      default:
        return [];
    }
  });
  await signIn(p);
  await p.locator(".order").first().click();
  await p.locator(".detail .wait-note.overdue").waitFor();
  assert.equal(await text(p, "确认接单").count(), 0);
  await text(p, "前往实名认证").click();
  await text(p, "提交实名认证").click();
  await text(p, "实名认证已完成").waitFor();
  await text(p, "接单大厅").click();
  await p.locator(".order").first().click();
  await text(p, "确认接单").waitFor();
  assert.equal(calls.includes("order/8/accept"), false);
});
test("接口版 · 宠主返回页面后获知新报告，订单详情打开时不覆盖数据", async (t) => {
  const item = {
    id: 4,
    status: "IN_SERVICE",
    serviceTypeId: 1,
    petName: "豆包",
    ownerId: 1,
  };
  let reads = 0;
  const p = await setup(t, (k) => {
    if (k === "auth/login")
      return { id: 1, role: "PET_OWNER", realNameStatus: 1 };
    if (k === "order/owner/1") {
      reads++;
      return [item];
    }
    if (k === "order/4") return item;
    if (k === "report/order/4") return { orderId: 4, trustScore: 99 };
    return [];
  });
  await signIn(p);
  await p.locator(".order").first().waitFor();
  assert.equal(await p.locator(".report-shortcut").count(), 0);
  item.status = "REPORT_PENDING";
  await p.evaluate(() => document.dispatchEvent(new Event("visibilitychange")));
  await p.locator(".report-shortcut").click();
  await p.locator(".visit").waitFor();
  const n = reads;
  await p.evaluate(() => document.dispatchEvent(new Event("visibilitychange")));
  await p.waitForTimeout(120);
  assert.equal(reads, n);
});
test("离线版 · 超时订单由客服派单，交接差异需宠主确认后由宠托师开始", async (t) => {
  const p = await setup(t);
  const change = async (role) => {
    await p.locator(".switch").click();
    await text(p, "演示 · " + role + "端").click();
  };
  const openOrder = () =>
    p.locator(".order").filter({ hasText: "2026107" }).first().click();
  await change("管理员");
  await text(p, "订单监管").click();
  await openOrder();
  await p.locator(".detail .wait-note.overdue").waitFor();
  const dispatch = text(p, "客服派单");
  assert.equal(await dispatch.isDisabled(), true);
  await p.locator(".detail .el-select").click();
  await p
    .locator(".el-select-dropdown__item")
    .filter({ hasText: "陈一诺" })
    .first()
    .click();
  await dispatch.click();
  await close(p);
  await change("宠托师");
  await text(p, "我的订单").click();
  await openOrder();
  await text(p, "前往交接核验").click();
  await p.locator(".detail input[type=file]").setInputFiles(photo);
  await p
    .getByPlaceholder("与预约时的健康状况有差异请说明，提交后等待宠主确认")
    .fill("食欲下降");
  await text(p, "提交核验").click();
  await p.locator(".detail .branch").waitFor();
  assert.equal(await text(p, "开始服务").count(), 0);
  assert.equal(await text(p, "查看模拟密码").count(), 0);
  await close(p);
  await change("宠主");
  await text(p, "我的订单").click();
  await openOrder();
  await text(p, "确认差异，允许继续服务").click();
  assert.equal(
    await p.evaluate(
      () =>
        JSON.parse(localStorage.pawday).orders.find((o) => o.id === 2026107)
          .start ?? null,
    ),
    null,
  );
  await close(p);
  await change("宠托师");
  await text(p, "我的订单").click();
  await openOrder();
  await text(p, "开始服务").click();
  await p.locator(".task-summary").waitFor();
  assert.match(await p.locator(".task-summary").innerText(), /0 \/ 4/);
});

test("宠物接口暂不可用时仍可查看订单和服务目录", async (t) => {
  const p = await setup(t, (k) => {
    if (k === "auth/login")
      return { id: 7, role: "PET_OWNER", realNameStatus: 1 };
    if (k === "pet/list")
      return { code: 500, msg: "No static resource api/pet/list" };
    if (k === "service-type/list")
      return [{ id: 9, name: "上门喂养", minDuration: 20 }];
    if (k === "order/owner/7")
      return [
        { id: 22, ownerId: 7, serviceTypeId: 9, status: "PENDING_ACCEPT" },
      ];
    return [];
  });
  await signIn(p);
  await text(p, "宠物档案暂不可用").waitFor();
  await p.locator(".order").first().waitFor();
  await p.locator(".service").first().click();
  await text(p, "宠物档案暂不可用，请先刷新档案").waitFor();
  assert.equal(await p.locator(".el-dialog").count(), 0);
});
