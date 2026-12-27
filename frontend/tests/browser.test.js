import { test, before, after } from "node:test";
import assert from "node:assert/strict";
import { resolve } from "node:path";
import { chromium } from "playwright-core";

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
  await p.route("**/*", async (route) => {
    const req = route.request(),
      url = new URL(req.url());
    if (url.hostname !== "pawday.test") return route.abort();
    if (!url.pathname.startsWith("/api/")) {
      const path = url.pathname === "/" ? "/index.html" : url.pathname;
      return route.fulfill({ path: resolve("dist" + path) });
    }
    const isFile = req
      .headers()
      ["content-type"]?.startsWith("multipart/form-data");
    const payload = await handle(
      url.pathname.slice(5),
      isFile ? req.postDataBuffer() : req.postDataJSON(),
    );
    await route.fulfill({
      json: payload?.code ? payload : { code: 200, data: payload },
    });
  });
  await p.goto("http://pawday.test/", { timeout: 30000 });
  return p;
}
async function signIn(p, role) {
  await p.getByRole("radio", { name: role, exact: true }).check();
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
        return {
          id: role === "SITTER" ? 2 : 1,
          role,
          realNameStatus: 1,
          auditStatus: 1,
        };
      case "auth/me":
        return { id: 2, role: "SITTER", realNameStatus: 1, auditStatus: 1 };
      case "auth/logout":
        return true;
      case "service-record/photos":
        assert.match(data.toString("latin1"), /name="files"/);
        return true;
      case "notices":
        return [];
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
            serverTime: item.appointmentTime,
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
  await signIn(p, "宠托师");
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
  await p.getByRole("timer").waitFor();
  await click("结束服务并生成报告");
  await text(p, "请至少添加 1 张服务照片").waitFor();
  assert.equal(calls.includes("service-record/finish"), false);
  await p
    .locator("input[type=file]")
    .setInputFiles([photo, resolve("src/images/feeding.webp")]);
  await p.getByLabel("移除照片 2").click();
  assert.equal(await p.locator(".detail .el-input-number").count(), 0);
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
  await signIn(p, "宠主");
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
  await signIn(p, "管理员");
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
test("接口版 · 标签保存失败保留选择，重登后读取账号标签", async (t) => {
  let tags = [],
    first = true;
  const p = await setup(t, (k, data) => {
    if (k === "auth/login" || k === "auth/me")
      return { id: 2, role: "SITTER", realNameStatus: 1, auditStatus: 1, tags };
    if (k === "auth/tags") {
      if (first) {
        first = false;
        return { code: 500, msg: "标签保存失败" };
      }
      tags = data;
    }
    return [];
  });
  await signIn(p, "宠托师");
  await text(p, "个人中心").click();
  await text(p, "擅长猫咪").click();
  await p.getByLabel("自定义擅长标签").fill("兔子照护");
  await text(p, "保存标签").click();
  await text(p, "标签保存失败").waitFor();
  assert.deepEqual(tags, []);
  await text(p, "保存标签").click();
  await text(p, "擅长标签已保存").waitFor();
  await text(p, "退出").click();
  await signIn(p, "宠托师");
  await text(p, "个人中心").click();
  assert.ok(await p.getByRole("checkbox", { name: "擅长猫咪" }).isChecked());
  await text(p, "兔子照护").waitFor();
  assert.deepEqual(tags, ["擅长猫咪", "兔子照护"]);
  await p.getByLabel("自定义擅长标签").fill(" 兔子照护 ");
  await text(p, "添加").click();
  assert.equal(await p.locator(".custom-tags .el-tag").count(), 1);
  await p.locator(".custom-tags .el-tag__close").click();
  await text(p, "保存标签").click();
  await p.waitForTimeout(200);
  assert.deepEqual(tags, ["擅长猫咪"]);
});
test("接口版 · 未实名时引导认证，实名且资质通过才能接单", async (t) => {
  const calls = [];
  let auditStatus = 0,
    realNameStatus = 0;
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
      case "auth/me":
        return { id: 2, role: "SITTER", auditStatus, realNameStatus };
      case "auth/real-name/2":
        realNameStatus = 1;
        return { realNameStatus: 1 };
      case "order/list":
        return [item];
      case "order/8":
        return item;
      default:
        return [];
    }
  });
  await signIn(p, "宠托师");
  await p.locator(".order").first().click();
  await p.locator(".detail .wait-note.overdue").waitFor();
  assert.equal(await text(p, "确认接单").count(), 0);
  await text(p, "前往实名认证").click();
  await text(p, "提交实名认证").click();
  await text(p, "实名认证已完成").waitFor();
  await text(p, "接单大厅").click();
  await p.locator(".order").first().click();
  await text(p, "资质待审核，通过后即可接单。").waitFor();
  assert.equal(await text(p, "确认接单").count(), 0);
  auditStatus = 1;
  await close(p);
  await text(p, "刷新").click();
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
  await signIn(p, "宠主");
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
  await signIn(p, "宠主");
  await text(p, "宠物档案暂不可用").waitFor();
  await p.locator(".order").first().waitFor();
  await p.locator(".service").first().click();
  await text(p, "宠物档案暂不可用，请先刷新档案").waitFor();
  assert.equal(await p.locator(".el-dialog").count(), 0);
});

test("登录可选三种身份，注册手机号在密码前且不开放管理员注册", async (t) => {
  const calls = [];
  const p = await setup(t, (k, data) => {
    calls.push([k, data]);
    if (k === "auth/login") return { id: 8, role: "SITTER" };
    return [];
  });
  await p.setViewportSize({ width: 320, height: 720 });
  assert.equal(await p.getByRole("radio").count(), 3);
  await signIn(p, "管理员");
  await text(p, "账号与所选身份不符，请切换身份后重新登录").waitFor();
  assert.equal(calls.length, 1);
  assert.deepEqual(calls[0][1], { username: "test", password: "test" });
  await text(p, "注册新账号").click();
  assert.equal(await p.getByRole("radio").count(), 2);
  assert.equal(await p.getByRole("radio", { name: "管理员" }).count(), 0);
  assert.deepEqual(
    await p
      .locator(".sign-in .el-input input")
      .evaluateAll((list) => list.map((x) => x.placeholder)),
    ["用户名", "手机号", "密码"],
  );
  await p.getByRole("radio", { name: "宠托师" }).check();
  await p.getByPlaceholder("手机号").fill("13800000001");
  await p.getByPlaceholder("密码", { exact: true }).fill("test-password");
  await text(p, "注册").click();
  await text(p, "注册成功，请登录").waitFor();
  assert.equal(calls[1][1].role, "SITTER");
  assert.equal(calls[1][1].phone, "13800000001");
  assert.ok(await p.getByRole("radio", { name: "宠托师" }).isChecked());
  assert.ok(
    await p.evaluate(() => document.documentElement.scrollWidth <= innerWidth),
  );
});

test("选错身份后可切换身份，按回车重新登录", async (t) => {
  const p = await setup(t, (k) =>
    k === "auth/login" ? { id: 2, role: "SITTER", realNameStatus: 1 } : [],
  );
  await signIn(p, "宠主");
  await p.locator(".sign-in .el-alert").waitFor();
  await p.getByRole("radio", { name: "宠托师" }).check();
  await p.locator(".sign-in .el-alert").waitFor({ state: "hidden" });
  await p.getByPlaceholder("密码", { exact: true }).press("Enter");
  await text(p, "退出").waitFor();
});

test("宠主打开通知时，详情读取成功才标记已读", async (t) => {
  let seen = 0,
    opened = 0;
  const notice = {
    id: 8,
    kind: "L3",
    orderId: 32,
    createdAt: "2026-12-20T17:08:00",
    message: "紧急异常，服务已暂停",
  };
  const p = await setup(t, (k) => {
    if (k === "auth/login")
      return { id: 3, role: "PET_OWNER", realNameStatus: 1 };
    if (k === "notices") {
      const other = {
        ...notice,
        id: 9,
        kind: "HANDOVER",
        urgent: 0,
        message: "交接差异待查看",
      };
      return seen ? [other] : [notice, other];
    }
    if (k === "notices/9/read") {
      seen += 10;
      return true;
    }
    if (k === "notices/8/read") {
      seen++;
      return true;
    }
    if (k === "order/32")
      return ++opened === 1
        ? { code: 503, msg: "读取订单失败" }
        : { id: 32, ownerId: 3, status: "L3_PROCESSING", serviceTypeId: 4 };
    return [];
  });
  await signIn(p, "宠主");
  const link = p.locator(".notice-entry").filter({ hasText: "紧急异常" });
  await link.click();
  await text(p, "读取订单失败").waitFor();
  assert.equal(seen, 0);
  await link.click();
  await p.locator(".detail").waitFor();
  await link.waitFor({ state: "detached" });
  await p
    .locator(".notice-entry")
    .filter({ hasText: "交接差异待查看" })
    .waitFor();
  assert.equal(seen, 1);
  assert.equal(await p.locator(".order-notices.urgent").count(), 0);
  assert.match(await p.locator(".detail").innerText(), /紧急处理中/);
});
test("管理端按级别展示未读异常，读取失败保留通知，打开成功只消除对应一条", async (t) => {
  const notices = [
    { id: 8, kind: "L3", orderId: 32, message: "发生紧急异常，服务已暂停", urgent: 1 },
    { id: 9, kind: "L2", orderId: 35, message: "宠托师上报了中等异常", urgent: 0 },
  ];
  let attempts = 0;
  const read = [];
  const p = await setup(t, (k) => {
    if (k === "auth/login") return { id: 1, role: "ADMIN" };
    if (k === "stats/overview") return {};
    if (k === "notices") return notices.filter((n) => !read.includes(n.id));
    if (k === "order/32")
      return ++attempts === 1
        ? { code: 503, msg: "读取订单失败" }
        : { id: 32, status: "L3_SUSPENDED", serviceTypeId: 3 };
    if (k === "order/35") return { id: 35, status: "L2_WAITING_CS", serviceTypeId: 3 };
    if (k.startsWith("notices/")) {
      read.push(Number(k.split("/")[1]));
      return true;
    }
    return [];
  });
  await p.setViewportSize({ width: 390, height: 844 });
  await signIn(p, "管理员");
  const inbox = p.getByLabel("未读异常通知");
  await inbox.getByText("异常通知 · 2").waitFor();
  await inbox.getByText("展开全部").click();
  await inbox.getByText("L2").waitFor();
  await inbox.getByText("L3").click();
  await text(p, "读取订单失败").waitFor();
  assert.deepEqual(read, []);
  await inbox.getByText("L3").click();
  await p.locator(".detail").waitFor();
  await inbox.getByText("异常通知 · 1").waitFor();
  assert.deepEqual(read, [8]);
  await close(p);
  assert.equal(await p.locator(".order-notices.urgent").count(), 0);
  await inbox.getByText("L2").click();
  await inbox.waitFor({ state: "detached" });
  assert.deepEqual(read, [8, 9]);
});
test("管理员首次介入单独留痕，审核退单可选择重新派单", async (t) => {
  const event = {
    id: 9,
    orderId: 32,
    level: "L3",
    description: "紧急情况",
    status: "OPEN",
  };
  const application = {
    id: 11,
    orderId: 80,
    applyRole: "SITTER",
    reason: "临时不能到岗",
    status: "PENDING",
  };
  let audit;
  const p = await setup(t, (k, data) => {
    if (k === "auth/login") return { id: 1, role: "ADMIN" };
    if (k === "stats/overview") return { avgL3ResponseTime: null };
    if (k === "admin/exceptions") return [event];
    if (k === "exception/9/intervene") {
      event.status = "PROCESSING";
      event.startedAt = "2026-12-20T17:08:00";
      return true;
    }
    if (k === "exception/9/handle") {
      event.status = "CLOSED";
      return true;
    }
    if (k === "admin/cancel-applies") return [application];
    if (k === "admin/cancel-applies/11/audit") {
      audit = data;
      application.status = "APPROVED";
      return true;
    }
    return [];
  });
  await signIn(p, "管理员");
  await p.locator(".event-alert").click();
  await p.locator(".item").filter({ hasText: "紧急情况" }).click();
  const dialog = p.locator(".el-dialog:visible");
  assert.equal(await dialog.getByText("确认提交").count(), 0);
  await dialog.getByText("开始介入").click();
  await dialog.getByText(/已介入/).waitFor();
  await dialog.locator("textarea").fill("已联系宠主");
  await dialog.getByText("确认提交").click();
  await text(p, "异常处理结果已提交").waitFor();
  assert.equal(event.status, "CLOSED");
  await text(p, "审核中心").click();
  await p.locator(".item").filter({ hasText: "临时不能到岗" }).click();
  await dialog.getByText("通过后重新派单").click();
  await dialog.locator("textarea").fill("同意退单");
  await dialog.getByText("确认提交").click();
  await text(p, "审核意见已提交").waitFor();
  assert.deepEqual(audit, { pass: true, remark: "同意退单", reassign: true });
});

async function assertFits(page, selectors) {
  const overflow = await page.evaluate((selectors) => {
    const width = document.documentElement.clientWidth;
    return [document.documentElement, ...document.querySelectorAll(selectors)]
      .filter((el) => {
        const r = el.getBoundingClientRect();
        return (
          r.width &&
          (el.scrollWidth > el.clientWidth + 2 ||
            r.left < -2 ||
            r.right > width + 2)
        );
      })
      .map((el) => [el.className, el.clientWidth, el.scrollWidth]);
  }, selectors);
  assert.deepEqual(overflow, []);
}

test("手机端提前签到可退出或确认，凭证按服务端时间显示", async (t) => {
  const item = {
    id: 16,
    ownerId: 1,
    sitterId: 2,
    status: "CREDENTIAL_ACTIVE",
    serviceTypeId: 7,
    petName: "团子",
    accessMethod: "PASSWORD",
    appointmentTime: "2030-12-21T10:00:00",
    serverTime: "2030-12-21T09:00:00",
    credentialStatus: "PENDING",
    credentialFrom: "2030-12-21T09:30:00",
    credentialUntil: "2030-12-21T10:50:00",
    healthSnapshot: {
      mentalState: "健康".repeat(20),
      medicationRecord: "pet-info-".repeat(24),
    },
  };
  let starts = 0;
  const p = await setup(t, (k) => {
    if (k === "auth/login" || k === "auth/me")
      return { id: 2, role: "SITTER", auditStatus: 1, realNameStatus: 1 };
    if (k === "order/list") return [item];
    if (k === "order/16") return item;
    if (k === "service-record/16/start") {
      starts++;
      item.status = "IN_SERVICE";
      item.credentialUntil = null;
      return true;
    }
    return [];
  });
  await p.setViewportSize({ width: 360, height: 760 });
  await signIn(p, "宠托师");
  await text(p, "我的订单").click();
  await p.locator(".order").first().click();
  await p.locator(".window-warning").waitFor();
  assert.match(await p.locator(".credential-live").innerText(), /未生效/);
  assert.equal(await text(p, "查看入户凭证").count(), 0);
  await p.locator(".el-drawer").evaluate((el) =>
    el.getAnimations({ subtree: true }).forEach((a) => {
      if (a.playState === "running" && a.effect.getTiming().iterations === 1)
        a.finish();
    }),
  );
  await assertFits(
    p,
    ".detail,.detail > section,.el-drawer__body,.window-warning",
  );
  await text(p, "开始服务").click();
  await text(p, "暂不开始").click();
  assert.equal(starts, 0);
  await text(p, "开始服务").click();
  await text(p, "仍然开始").click();
  await p.getByRole("timer").waitFor();
  assert.equal(starts, 1);
});
test("异常处理在窄屏下容纳长说明，介入及办结操作可达", async (t) => {
  const event = {
    id: 11,
    orderId: 897345,
    level: "L2",
    status: "OPEN",
    description: "护理说明" + "abc0123".repeat(65),
    createTime: "2026-12-20T09:00:00",
  };
  const p = await setup(t, (k) => {
    if (k === "auth/login") return { id: 3, role: "ADMIN" };
    if (k === "stats/overview") return { avgL3ResponseTime: null };
    if (k === "admin/exceptions")
      return [
        event,
        {
          ...event,
          id: 12,
          orderId: 45,
          level: "L3",
          status: "CLOSED",
          startedAt: "2026-12-20T09:05:00",
          resolvedAt: "2026-12-20T10:09:00",
          description: "紧急事件",
          handleResult: "已妥善处理",
        },
      ];
    if (k === "exception/11/intervene") {
      event.status = "PROCESSING";
      event.startedAt = "2026-12-20T09:30:00";
      return true;
    }
    return [];
  });
  await p.setViewportSize({ width: 320, height: 640 });
  await signIn(p, "管理员");
  await p.locator(".event-alert").click();
  await p.locator(".case-entry").first().waitFor();
  for (const width of [320, 375, 430]) {
    await p.setViewportSize({ width, height: 700 });
    await assertFits(
      p,
      ".queue-panel,.case-entry,.case-title,.case-description,.case-dates",
    );
  }
  await p.setViewportSize({ width: 320, height: 640 });
  assert.ok(
    (await p.locator(".case-description").first().boundingBox()).height < 90,
  );
  await p.locator(".case-entry").first().click();
  await text(p, "开始介入").waitFor();
  assert.ok(
    (await p.locator(".el-dialog").innerText()).includes(event.description),
  );
  await text(p, "开始介入").click();
  await p.locator(".el-dialog textarea").fill("核对情况后恢复");
  const confirm = text(p, "确认提交");
  await confirm.scrollIntoViewIfNeeded();
  await assertFits(
    p,
    ".el-dialog,.el-dialog__body,.el-dialog .stack,.el-dialog .primary",
  );
  await confirm.click({ trial: true });
});

test("直接查看订单不消除未读通知，已处置的紧急消息不再高亮", async (t) => {
  let reads = 0;
  const order = { id: 31, ownerId: 4, serviceTypeId: 4, status: "CANCELLED" };
  const p = await setup(t, (k) => {
    if (k === "auth/login")
      return { id: 4, role: "PET_OWNER", realNameStatus: 1 };
    if (k === "order/owner/4") return [order];
    if (k === "order/31") return order;
    if (k === "notices")
      return [
        {
          id: 45,
          kind: "L3",
          orderId: 31,
          urgent: 0,
          message: "紧急异常已处理，请查看处理记录",
        },
      ];
    if (k === "notices/45/read") {
      reads++;
      return true;
    }
    return [];
  });
  await signIn(p, "宠主");
  const entry = p.locator(".notice-entry");
  await entry.waitFor();
  assert.equal(await p.locator(".order-notices.urgent").count(), 0);
  await p.locator(".order").first().click();
  await p.locator(".detail").waitFor();
  await close(p);
  assert.equal(reads, 0);
  await entry.click();
  await entry.waitFor({ state: "detached" });
  assert.equal(reads, 1);
});
test("服务前凭证已过截止时间时隐藏入口并提示超时", async (t) => {
  const order = {
    id: 42,
    sitterId: 5,
    serviceTypeId: 7,
    accessMethod: "PASSWORD",
    status: "CREDENTIAL_ACTIVE",
    appointmentTime: "2030-12-21T10:00:00",
    credentialStatus: "EXPIRED",
    credentialFrom: "2030-12-21T09:30:00",
    credentialUntil: "2030-12-21T10:50:00",
    serverTime: "2030-12-21T10:50:00",
  };
  const p = await setup(t, (k) => {
    if (k === "auth/login" || k === "auth/me")
      return { id: 5, role: "SITTER", auditStatus: 1, realNameStatus: 1 };
    if (k === "order/list") return [order];
    if (k === "order/42") return order;
    return [];
  });
  await signIn(p, "宠托师");
  await text(p, "我的订单").click();
  await p.locator(".order").click();
  await p.locator(".credential-live").waitFor();
  assert.match(await p.locator(".credential-live").innerText(), /已失效/);
  assert.equal(await text(p, "查看入户凭证").count(), 0);
  assert.match(await p.locator(".window-warning").innerText(), /已于.*结束/);
});
