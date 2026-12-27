<script setup>
import { ElTag } from "element-plus";
import "element-plus/es/components/tag/style/css";
import { petKind, bookingAmounts } from "./serviceView";
import {
  ref,
  computed,
  defineAsyncComponent,
  onMounted,
  onBeforeUnmount,
} from "vue";
import OrderNotices from "./OrderNotices.vue";
import OrderWait from "./OrderWait.vue";
import { extra } from "./extensions";
import { confirmAction } from "./confirmAction";
import { msg } from "./messages";
import {
  ArrowRight,
  ChevronRight,
  Plus,
  RefreshCw,
  MapPin,
} from "lucide-vue-next";
import Navigation from "./Navigation.vue";
import ReportShortcut from "./ReportShortcut.vue";
import {
  serviceFor,
  verifiedUser,
  auditLabel,
  auditOptions,
} from "./serviceView";
import PriorityNotice from "./PriorityNotice.vue";
import BookingNote from "./BookingNote.vue";
import PetCards from "./PetCards.vue";
import OrderTools from "./OrderTools.vue";
import OrderSummary from "./OrderSummary.vue";
import EmptyView from "./EmptyView.vue";
import { useDrafts } from "./useDrafts";
import { filters, priority, prioritized, readableTime } from "./experience";
import Hero from "./Hero.vue";
import Brand from "./Brand.vue";
import Benefits from "./Benefits.vue";
import ServiceCard from "./ServiceCard.vue";
import ServiceIcon from "./ServiceIcon.vue";
import PetPicker from "./PetPicker.vue";
import {
  api,
  roles,
  states,
  account,
  setToken,
  rows,
  order,
  service,
  normalizeState,
  mergeOrder,
  trend,
  orderTrend,
  workLabels,
  resolvedItem,
} from "./api";
const petError = ref("");
const LiveOrder = defineAsyncComponent(() => import("./LiveOrder.vue"));
const Stats = defineAsyncComponent(() => import("./Stats.vue"));
const me = ref(null),
  auth = ref({ role: "PET_OWNER" }),
  reg = ref(false),
  page = ref("登录"),
  busy = ref(false),
  error = ref(""),
  modal = ref(""),
  form = ref({}),
  selected = ref(),
  pet = ref(),
  query = ref(""),
  filter = ref(""),
  stats = ref(null),
  services = ref([]),
  pets = ref([]),
  orders = ref([]),
  items = ref([]),
  detail = ref(null);
const menu = computed(
  () =>
    ({
      PET_OWNER: ["首页", "预约服务", "我的订单", "宠物档案"],
      SITTER: ["接单大厅", "我的订单", "个人中心"],
      ADMIN: ["统计看板", "订单监管", "低分抽查", "异常处理", "审核中心"],
    })[me.value?.role] || [],
);
const home = computed(() => page.value === "首页");
const health = {
  mentalState: "精神状态",
  skinWound: "皮肤外伤",
  vomitDiarrhea: "近期呕吐或腹泻",
  medicationRecord: "用药记录",
};
const draft = useDrafts(
  computed(() => me.value?.id),
  form,
  () => modal.value === "填写预约",
);
const { notice } = draft;
const returning = ref(null);
const tagOptions = [
  "擅长猫咪",
  "擅长大型犬",
  "照料胆小宠物",
  "老年宠物",
  "喂药护理",
];
const users = ref([]);
const inbox = ref(null);
const urgentEvents = ref([]);
const noticeTime = ref(Date.now());
function showEvents(list) {
  const rank = (e) =>
    resolvedItem(e) ? 4 : ({ L3: 0, L2: 1, 异议: 2 }[e.level] ?? 3);
  urgentEvents.value = list
    .filter((e) => rank(e) < 3)
    .sort((a, b) => rank(a) - rank(b));
  if (page.value === "异常处理")
    items.value = [...list].sort((a, b) => rank(a) - rank(b));
}
async function checkEvents() {
  const active = me.value;
  if (
    document.hidden ||
    active?.role !== "ADMIN" ||
    busy.value ||
    modal.value ||
    detail.value
  )
    return;
  const current = version;
  try {
    const events = await api.exceptions();
    if (
      current === version &&
      active === me.value &&
      Array.isArray(events) &&
      !modal.value
    )
      showEvents(events);
  } catch (e) {
    if (current === version && active === me.value && e.status === 401)
      logout(false);
  }
}
function reviewServices() {
  const s = services.value[0];
  form.value = { id: s.id, description: s.desc };
  modal.value = "服务分类维护";
}

const pendingUsers = computed(() =>
  users.value.filter(
    (user) => user.auditStatus === 0 && user.realNameStatus === 1,
  ),
);
const tagInput = ref("");
const customTags = computed(() =>
  (me.value?.tags || []).filter((t) => !tagOptions.includes(t)),
);
function addTag() {
  const name = tagInput.value.trim();
  if (!name) return true;
  const tags = me.value.tags || [];
  if (!tags.some((tag) => tag.toLowerCase() === name.toLowerCase())) {
    if (tags.length >= 10) {
      msg.warning("最多选择 10 个擅长标签");
      return false;
    }
    me.value.tags = [...tags, name];
  }
  tagInput.value = "";
  return true;
}
function saveTags() {
  run(async () => {
    if (!addTag()) return;
    await api.tags(me.value.tags || []);
    msg.success("擅长标签已保存");
  });
}
function reviewUser(u) {
  form.value = {
    userId: u.id,
    auditStatus: u.auditStatus === 0 ? 1 : u.auditStatus,
  };
  modal.value = "用户资质审核";
}
function deadlineLabel(item) {
  if (item.level !== "L2" || item.status !== "OPEN") return "";
  const deadline = new Date(item.createTime).getTime() + 1800000;
  return noticeTime.value >= deadline
    ? "已超过 30 分钟"
    : "请于 " + readableTime(new Date(deadline).toISOString()) + " 前介入";
}
const orderStatus = (o) =>
  states[normalizeState(o.state)] || normalizeState(o.state);
const ranked = computed(() => prioritized(orders.value, orderStatus));
const urgent = computed(() =>
  ranked.value.filter((o) => priority(orderStatus(o)) < 100),
);
const pendingReports = computed(() =>
  home.value && !urgent.value.length
    ? orders.value.filter((o) => o.state === "REPORT_PENDING")
    : [],
);
const focusReport = ref(false);
const options = computed(() =>
  filters(ranked.value, (o) => o.state, "", states),
);
function resetSearch() {
  query.value = "";
  filter.value = "";
}
const orderPages = ["首页", "我的订单", "接单大厅", "订单监管", "低分抽查"];
const visible = computed(() =>
  ranked.value
    .filter(
      (o) =>
        (!filter.value || o.state === filter.value) &&
        [o.id, petName(o), serviceName(o)]
          .join(" ")
          .includes(query.value.trim()),
    )
    .slice(0, home.value ? 3 : undefined),
);
function petName(o) {
  return (
    o.petName ||
    o.pet?.name ||
    pets.value.find((p) => p.id == o.petId)?.name ||
    "宠物 #" + (o.petId ?? "—")
  );
}
const serviceInfo = (o) => serviceFor(o, services.value);
const serviceName = (o) => serviceInfo(o).name;
// 忽略过期的轮询响应，避免覆盖正在操作的订单。
let timer,
  checking = false,
  version = 0;
function mayCheck() {
  return (
    !document.hidden &&
    me.value?.role === "PET_OWNER" &&
    !busy.value &&
    !modal.value &&
    !detail.value &&
    (home.value || page.value === "我的订单")
  );
}
async function checkUpdates() {
  noticeTime.value = Date.now();
  if (me.value?.role === "ADMIN") return checkEvents();
  if (checking || !mayCheck()) return;
  const start = version;
  const user = me.value;
  checking = true;
  try {
    const fresh = rows(await api.mine(user.id)).map(order);
    if (start !== version || user !== me.value || !mayCheck()) return;
    orders.value = fresh;
  } catch (e) {
    if (
      start === version &&
      user === me.value &&
      mayCheck() &&
      (e.status === 401 || Number(e.code) === 401)
    )
      logout(false);
  } finally {
    checking = false;
  }
}
onMounted(() => {
  timer = setInterval(checkUpdates, 30000);
  document.addEventListener("visibilitychange", checkUpdates);
});
onBeforeUnmount(() => {
  clearInterval(timer);
  document.removeEventListener("visibilitychange", checkUpdates);
});
function logout(explicit = true) {
  tagInput.value = "";
  if (explicit && me.value) api.logout().catch(() => {});
  users.value = [];
  urgentEvents.value = [];
  petError.value = "";
  version++;
  if (explicit === true) draft.clear();
  returning.value = null;
  modal.value = "";
  me.value = null;
  setToken(null);
  page.value = "登录";
  detail.value = null;
  auth.value = { role: "PET_OWNER" };
  reg.value = false;
  pets.value = [];
  orders.value = [];
  services.value = [];
  stats.value = null;
  items.value = [];
  form.value = {};
  query.value = "";
  filter.value = "";
  error.value = "";
}
async function run(fn) {
  if (busy.value) return;
  version++;
  busy.value = true;
  error.value = "";
  try {
    await fn();
  } catch (e) {
    if ((e.status === 401 || Number(e.code) === 401) && me.value) logout(false);
    error.value = e.message;
    msg.error(e.message);
  } finally {
    busy.value = false;
  }
}
async function load() {
  const u = me.value,
    p = page.value;
  if (u.role === "SITTER" && (p === "个人中心" || p === "接单大厅")) {
    const profile = await api.profile();
    if (profile?.id === u.id) {
      u.auditStatus = profile.auditStatus;
      u.realNameStatus = profile.realNameStatus;
      u.avgScore = profile.avgScore;
      if (Array.isArray(profile.tags)) u.tags = profile.tags;
    }
  }
  if (p === "统计看板") {
    stats.value = null;
    const overview = (await api.overview()) ?? {};
    if (overview.orderStatusCount && !trend(overview).length) {
      try {
        overview.dailyOrders = orderTrend(rows(await api.orders()));
      } catch (e) {
        if (e.status === 401 || Number(e.code) === 401) throw e;
        msg.warning("订单趋势暂时不可用");
      }
    }
    stats.value = overview;
    const events = await api.exceptions();
    if (Array.isArray(events)) showEvents(events);
    return;
  }
  if (p === "异常处理" || p === "审核中心") {
    if (p === "审核中心") users.value = rows(await api.users());
    items.value = rows(
      await (p === "异常处理" ? api.exceptions() : api.applications()),
    );
    if (p === "异常处理") showEvents(items.value);
    return;
  }
  if (["首页", "宠物档案", "预约服务"].includes(p)) {
    petError.value = "";
    try {
      pets.value = rows(await api.pets(u.id));
    } catch (e) {
      if (e.status === 401 || Number(e.code) === 401) throw e;
      pets.value = [];
      petError.value = "暂时无法读取宠物档案，请稍后重试。已有订单仍可查看。";
    }
  }
  if (
    ["首页", "预约服务"].includes(p) ||
    (orderPages.includes(p) && !services.value.length)
  )
    services.value = rows(await api.services()).map(service);
  if (orderPages.includes(p)) {
    const list = rows(
      await (p === "低分抽查"
        ? api.low()
        : u.role === "PET_OWNER"
          ? api.mine(u.id)
          : api.orders()),
    ).map(order);
    orders.value = list.filter(belongsOnPage);
  }
}
function belongsOnPage(o) {
  if (page.value === "接单大厅") return o.state === "PENDING_ACCEPT";
  return me.value.role !== "SITTER" || o.sitterId == me.value.id;
}
async function navigate(p) {
  modal.value = "";
  detail.value = null;
  page.value = p;
  filter.value = "";
  query.value = "";
  orders.value = [];
  items.value = [];
  window.scrollTo(0, 0);
  await load();
}
const go = (p) => run(() => navigate(p));
const authRoles = computed(() =>
  reg.value ? ["PET_OWNER", "SITTER"] : ["PET_OWNER", "SITTER", "ADMIN"],
);
function switchAuth() {
  reg.value = !reg.value;
  if (!authRoles.value.includes(auth.value.role)) auth.value.role = "PET_OWNER";
  auth.value.password = "";
  error.value = "";
}
function sign() {
  run(async () => {
    const { username, password, phone, role } = auth.value;
    if (!authRoles.value.includes(role)) return msg.warning("请选择身份");
    if (!username?.trim()) return msg.warning("请填写用户名");
    if (reg.value && !/^1\d{10}$/.test(phone))
      return msg.warning("请填写正确的手机号");
    if (!password) return msg.warning("请填写密码");
    if (reg.value) {
      await api.register({ username, password, phone, role });
      reg.value = false;
      auth.value.password = "";
      return msg.success("注册成功，请登录");
    }
    const response = await api.login({ username, password });
    const signed = account(response, role);
    me.value = signed;
    auth.value.password = "";
    await navigate(menu.value[0]);
  });
}
async function removePet() {
  if (!extra.removePet || !pet.value || busy.value) return;
  const target = pet.value;
  if (
    !(await confirmAction(
      "移除宠物档案？",
      "将移除「" + target.name + "」的档案，之后无法再选择它预约。",
      "移除档案",
      "保留档案",
    ))
  )
    return;
  if (target !== pet.value || !modal.value) return;
  run(async () => {
    await extra.removePet({ id: target.id, ownerId: me.value.id });
    msg.success("档案已移除");
    await navigate(page.value);
  });
}
function edit(p, service = null) {
  returning.value = service;
  pet.value = p;
  form.value = {
    type: "CAT",
    age: 1,
    isTimid: 0,
    isAggressive: 0,
    customType: "",
    medicationNote: "",
    allergyNote: "",
  };
  if (p) {
    for (const k of [
      "name",
      "type",
      "customType",
      "age",
      "isTimid",
      "isAggressive",
      "medicationNote",
      "allergyNote",
    ]) {
      if (p[k] != null)
        form.value[k] = k.startsWith("is") ? Number(p[k]) : p[k];
    }
  }
  modal.value = p ? "宠物档案" : "添加宠物";
}
function heroBooking(walk) {
  const item = services.value.find((s) => s.walk === walk);
  if (!item || walk === undefined) return go("预约服务");
  book(item);
}
function book(s) {
  if (me.value?.role === "PET_OWNER" && !verifiedUser(me.value)) {
    msg.warning("请先完成实名认证");
    return go("个人中心");
  }
  if (petError.value) return msg.warning("宠物档案暂不可用，请先刷新档案");
  if (!pets.value.length) {
    edit(undefined, s);
    if (s.walk) form.value.type = "DOG";
    return;
  }
  selected.value = s;
  draft.start(
    s.id,
    {
      ownerId: me.value.id,
      serviceTypeId: s.id,
      petId: pets.value.find((p) => !s.walk || p.type === "DOG")?.id,
      amount: undefined,
      accessMethod: "PASSWORD",
      mentalState: "正常",
      skinWound: "无",
      vomitDiarrhea: "无",
      medicationRecord: "无",
    },
    pets.value.filter((p) => !s.walk || p.type === "DOG"),
  );
  if (!bookingAmounts.includes(form.value.amount)) form.value.amount = undefined;
  modal.value = "填写预约";
}
function resetDraft() {
  draft.discard(selected.value.id);
  book(selected.value);
}
const needsIntervention = computed(
  () => modal.value === "处理异常" && selected.value?.status === "OPEN",
);
function beginHandling() {
  run(async () => {
    const event = selected.value;
    const id = event.id ?? event.exceptionId;
    await api.intervene(id);
    const list = rows(await api.exceptions());
    showEvents(list);
    if (selected.value !== event) return;
    const current = list.find((e) => (e.id ?? e.exceptionId) == id);
    if (current?.status === "PROCESSING") selected.value = current;
    else modal.value = "";
  });
}
function processItem(i) {
  selected.value = i;
  form.value = {
    pass: true,
    reassign: false,
    remark: "",
    action:
      i.level === "L3" ? "CLOSE" : i.level === "L2" ? "RESUME" : undefined,
  };
  modal.value = page.value === "异常处理" ? "处理异常" : "审核申请";
}
function save() {
  run(async () => {
    const b = form.value,
      u = me.value,
      s = selected.value;
    let next = page.value;
    switch (modal.value) {
      case "修改宠物":
      case "添加宠物":
        if (!b.name?.trim() || !b.age)
          return msg.warning("请填写宠物名字和年龄");
        if (b.type === "OTHER" && !b.customType?.trim())
          return msg.warning("请填写宠物种类");
        b.customType = b.type === "OTHER" ? b.customType.trim() : "";
        if (modal.value === "修改宠物") {
          if (!extra.editPet || !pet.value?.id) return;
          await extra.editPet({ ...b, id: pet.value.id, ownerId: u.id });
        } else await api.pet({ ...b, ownerId: u.id });
        break;
      case "填写预约":
        if (
          !b.petId ||
          !b.serviceTypeId ||
          !b.appointmentTime ||
          Number.isNaN(new Date(b.appointmentTime).getTime()) ||
          new Date(b.appointmentTime) <= new Date() ||
          !bookingAmounts.includes(b.amount) ||
          Object.keys(health).some((k) => !String(b[k] ?? "").trim())
        )
          return msg.warning("请检查服务、宠物、金额、预约时间和健康状况");
        await api.create(b);
        draft.discard(s.id);
        next = "我的订单";
        break;
      case "处理异常":
        if (!b.remark?.trim()) return msg.warning("请填写处理结果");
        await api.handle(s.id ?? s.exceptionId, b.remark, b.action);
        inbox.value?.refresh();
        break;
      case "审核申请":
        if (!b.remark?.trim()) return msg.warning("请填写审核意见");
        await api.audit(
          s.id ?? s.applyId,
          b.pass,
          b.remark,
          b.pass && s.applyRole === "SITTER" && b.reassign,
        );
        break;
      case "服务分类维护":
        if (!b.description?.trim()) return msg.warning("请填写服务说明");
        await api.describeService(b);
        services.value = [];
        break;
      case "用户资质审核":
        if (!/^[1-9]\d*$/.test(b.userId || ""))
          return msg.warning("请输入有效用户编号");
        await api.auditUser(b.userId, b.auditStatus);
        break;
      default:
        return;
    }
    const follow = modal.value === "添加宠物" ? returning.value : null;
    returning.value = null;
    msg.success(
      {
        填写预约: "预约已发布，等待宠托师接单",
        添加宠物: "宠物档案已保存",
        修改宠物: "宠物档案已更新",
        处理异常: "异常处理结果已提交",
        审核申请: "审核意见已提交",
        服务分类维护: "服务说明已更新",
        用户资质审核: "资质审核结果已提交",
      }[modal.value],
    );
    await navigate(next);
    if (follow && pets.value.length) {
      const latest = services.value.find((s) => s.id === follow.id);
      if (latest) book(latest);
    }
  });
}
function updateOrder(next) {
  const same = (o) => o.id == next.id;
  orders.value = orders.value
    .map((o) => (same(o) ? next : o))
    .filter(belongsOnPage);
  if (filter.value && !orders.value.some((o) => o.state === filter.value))
    filter.value = "";
  detail.value = next;
}
async function fetchDetail(previous) {
  const data = await api.detail(previous.id);
  if (!data || typeof data !== "object") throw Error("暂时无法获取订单详情");
  return mergeOrder(previous, data);
}
function open(o, focus = false, noticeId) {
  run(async () => {
    const next = await fetchDetail(
      orders.value.find((item) => item.id == o.id) ?? o,
    );
    focusReport.value = focus;
    updateOrder(next);
    if (noticeId != null) inbox.value?.seen(noticeId);
  });
}
async function refreshDetail(id, previousState) {
  const current = detail.value;
  if (current?.id !== id) return;
  const next = await fetchDetail(current);
  if (detail.value !== current) return;
  if (previousState && next.state === previousState)
    throw Error("平台尚未更新进度");
  updateOrder(next);
}
function updateStage(id, state) {
  if (detail.value?.id === id) updateOrder({ ...detail.value, state });
}
function realName() {
  run(async () => {
    const response = await api.realName(me.value.id);
    me.value.realNameStatus =
      response?.realNameStatus ?? response?.user?.realNameStatus ?? 1;
    msg.success(verifiedUser(me.value) ? "实名认证已完成" : "实名申请已提交");
  });
}
</script>
<template>
  <div class="live" v-loading.fullscreen.lock="busy">
    <header class="app-bar" :class="{ operations: me?.role === 'ADMIN' }">
      <div class="wrap row">
        <Brand @click="me && go(menu[0])" />
        <span class="city"><MapPin :size="16" />武汉</span>
        <Navigation :items="menu" :current="page" @navigate="go" />
        <template v-if="me"
          ><button
            class="switch"
            @click="go('个人中心')"
            :title="me.name + ' · ' + roles[me.role]"
          >
            <span>{{ me.name }}</span> · {{ roles[me.role] }}</button
          ><button @click="logout()">退出</button></template
        >
      </div>
    </header>
    <main
      class="wrap"
      :key="page"
      :class="{
        authPage: !me,
        dashboard: page === '统计看板',
        operations: me?.role === 'ADMIN',
        staff: me?.role === 'SITTER',
      }"
    >
      <el-alert
        v-if="me && error"
        type="error"
        :title="error"
        @close="error = ''"
      />
      <form
        v-if="!me"
        class="panel narrow stack sign-in"
        @submit.prevent="sign"
      >
        <h2>{{ reg ? "创建爪伴账号" : "欢迎回到爪伴" }}</h2>
        <div
          class="role-picker"
          role="radiogroup"
          :aria-label="reg ? '注册身份' : '登录身份'"
        >
          <label v-for="key in authRoles" :key="key">
            <input
              v-model="auth.role"
              type="radio"
              name="role"
              :value="key"
              :disabled="busy"
              @change="error = ''"
            />
            <span>{{ roles[key] }}</span>
          </label>
        </div>
        <el-input
          maxlength="50"
          v-model.trim="auth.username"
          name="username"
          autocomplete="username"
          placeholder="用户名"
          aria-label="用户名"
        />
        <el-input
          v-if="reg"
          v-model.trim="auth.phone"
          name="phone"
          type="tel"
          inputmode="numeric"
          autocomplete="tel"
          maxlength="11"
          placeholder="手机号"
          aria-label="手机号"
        />
        <el-input
          maxlength="100"
          v-model="auth.password"
          name="password"
          :autocomplete="reg ? 'new-password' : 'current-password'"
          placeholder="密码"
          aria-label="密码"
          type="password"
          show-password
        />
        <el-alert
          v-if="error"
          type="error"
          :title="error"
          @close="error = ''"
        />
        <button class="primary" type="submit" :disabled="busy">
          {{ reg ? "注册" : "登录" }}
        </button>
        <button type="button" :disabled="busy" @click="switchAuth">
          {{ reg ? "返回登录" : "注册新账号" }}
        </button>
      </form>
      <template v-else>
        <OrderNotices
          v-if="me.role === 'PET_OWNER' || me.role === 'ADMIN'"
          :key="me.id"
          :admin="me.role === 'ADMIN'"
          ref="inbox"
          @open="open"
          @expired="logout(false)"
        />
        <button
          class="event-alert"
          v-if="
            me.role === 'ADMIN' && urgentEvents.length && page !== '异常处理'
          "
          @click="go('异常处理')"
        >
          <b
            >{{ urgentEvents[0].level }} · 订单 #{{
              urgentEvents[0].orderId
            }}</b
          >
          <span>{{ urgentEvents.length }} 条待处理 · 前往处理</span
          ><ChevronRight :size="16" />
        </button>
        <PriorityNotice
          v-if="home"
          :orders="urgent"
          :status="orderStatus"
          :name="(o) => petName(o) + ' · ' + serviceName(o)"
          @open="open"
        />
        <ReportShortcut
          v-if="pendingReports.length"
          :pet="
            pendingReports[0].pet ??
            pets.find((p) => p.id == pendingReports[0].petId)
          "
          :service="serviceName(pendingReports[0])"
          :name="petName(pendingReports[0])"
          :count="pendingReports.length"
          @open="open(pendingReports[0], true)"
        />
        <Hero
          v-if="home"
          :class="{ compact: pendingReports.length || urgent.length }"
          @book="heroBooking"
        />
        <div class="title page-heading" v-else>
          <h2>{{ page }}</h2>
          <button
            v-if="page === '订单监管' && services.length"
            @click="reviewServices"
          >
            服务分类维护</button
          ><button @click="go(page)"><RefreshCw :size="16" />刷新</button>
        </div>
        <div :class="{ layout: home }">
          <section v-if="home || page === '预约服务'">
            <div class="title" v-if="home">
              <h2>预约服务</h2>
              <button @click="go('预约服务')">全部服务 <ChevronRight /></button>
            </div>
            <div class="grid services">
              <ServiceCard
                v-for="s in services"
                :service="s"
                :draft="draft.exists(s.id)"
                :walk="s.walk"
                @click="book(s)"
              />
            </div>
            <el-empty v-if="!services.length" description="暂无服务" />
            <el-alert
              v-if="!home && petError"
              :title="petError"
              type="warning"
              :closable="false"
            /><Benefits v-if="!home" />
          </section>
          <section v-if="home || page === '宠物档案'">
            <div class="title">
              <h2>
                我的宠物 <em v-if="!petError">{{ pets.length }}</em>
              </h2>
              <button v-if="!petError" @click="edit()"><Plus />添加宠物</button>
            </div>
            <div v-if="petError" class="panel pets">
              <EmptyView
                title="宠物档案暂不可用"
                :desc="petError"
                action="重新加载"
                @action="go(page)"
              />
            </div>
            <PetCards
              v-else-if="!home && pets.length"
              :pets="pets"
              @edit="edit"
            />
            <div v-else class="panel pets">
              <button
                v-for="p in home ? pets.slice(0, 2) : pets"
                class="item"
                @click="edit(p)"
              >
                <i class="avatar" :class="{ dog: p.type === 'DOG', other: p.type === 'OTHER' }" />
                <div>
                  <b>{{ p.name }}</b>
                  <p>
                    {{ petKind(p) }} · {{ p.age }} 岁
                  </p>
                </div>
                <ChevronRight /></button
              ><EmptyView
                v-if="!pets.length && !busy"
                title="还没有宠物档案"
                pet
                desc="添加信息后可以直接预约。"
                action="添加第一只宠物"
                @action="edit()"
              />
              <button class="all" v-if="home" @click="go('宠物档案')">
                管理宠物档案 <ArrowRight :size="15" />
              </button>
            </div>
          </section>
        </div>
        <Benefits v-if="home" />
        <section v-if="orderPages.includes(page)">
          <div v-if="home" class="title">
            <h2>近期订单</h2>
            <button @click="go('我的订单')">全部订单 <ChevronRight /></button>
          </div>
          <template v-else>
            <OrderSummary
              v-if="['我的订单', '订单监管'].includes(page) && orders.length"
              :names="orders.map(orderStatus)"
            />
            <OrderTools
              v-model:query="query"
              v-model:filter="filter"
              :options="options"
              all=""
              placeholder="搜索订单号、宠物或服务"
            />
          </template>
          <div class="panel list">
            <button
              v-for="o in visible"
              :key="o.id"
              class="item order"
              :class="{ priority: priority(orderStatus(o)) < 100 }"
              @click="open(o)"
            >
              <ServiceIcon :walk="serviceInfo(o).walk" />
              <div>
                <b>{{ serviceName(o) }} · {{ petName(o) }}</b>
                <p>
                  # {{ o.id
                  }}<span v-if="o.trustScore != null">
                    · 可信度 {{ o.trustScore }}</span
                  ><span v-if="o.cancelPending"> · 取消审核中</span>
                </p>
                <OrderWait v-if="o.state === 'PENDING_ACCEPT'" :order="o" />
              </div>
              <span class="grow"
                >{{ readableTime(o.appointmentTime) }}
                {{ o.pet?.isTimid ? " · 胆小" : "" }}
                {{ o.pet?.isAggressive ? " · 有攻击性" : "" }}</span
              ><b>¥{{ o.amount ?? "—" }}</b
              ><em :data-state="states[o.state] || o.state">{{
                states[o.state] || o.state
              }}</em
              ><ChevronRight />
            </button>
            <EmptyView
              v-if="!visible.length && !busy && !error"
              :filtered="!!query || !!filter"
              :title="query || filter ? '没有匹配的订单' : '暂无相关订单'"
              :action="
                query || filter
                  ? '清除筛选'
                  : me.role === 'PET_OWNER'
                    ? '预约服务'
                    : ''
              "
              @action="query || filter ? resetSearch() : go('预约服务')"
            />
          </div>
        </section>
        <section v-if="page === '个人中心'" class="panel narrow stack">
          <h2>{{ me.name }} · {{ roles[me.role] }}</h2>
          用户编号 {{ me.id }}
          <p>
            实名状态 · {{ verifiedUser(me) ? "已实名" : "未实名" }}　资质状态 ·
            {{ auditLabel(me.auditStatus) }}
          </p>
          <button
            class="primary"
            v-if="me.role !== 'ADMIN' && !verifiedUser(me)"
            @click="realName"
          >
            提交实名认证
          </button>
          <template v-if="me.role === 'SITTER'"
            ><h3>擅长标签</h3>
            <p v-if="!verifiedUser(me)">实名后可维护擅长标签。</p>
            <p v-else-if="me.auditStatus !== 1">
              {{
                me.auditStatus === 2
                  ? "资质审核未通过，请联系平台。"
                  : "资质待审核，通过后即可接单。"
              }}
            </p>
            <p>历史平均可信度 · {{ me.avgScore ?? "暂无评分" }}</p>
            <el-checkbox-group v-model="me.tags" :max="10" :disabled="!verifiedUser(me) || busy">
              <el-checkbox v-for="t in tagOptions" :key="t" :value="t">{{
                t
              }}</el-checkbox>
            </el-checkbox-group>
            <div v-if="customTags.length" class="custom-tags">
              <el-tag v-for="tag in customTags" :key="tag" :closable="!busy" disable-transitions
                @close="me.tags = me.tags.filter((x) => x !== tag)">{{ tag }}</el-tag>
            </div>
            <div class="tag-editor">
              <el-input v-model="tagInput" maxlength="20" clearable
                :disabled="!verifiedUser(me) || busy"
                aria-label="自定义擅长标签" placeholder="自定义标签，如兔子照护"
                @keydown.enter.prevent="!$event.isComposing && addTag()" />
              <button :disabled="!tagInput.trim() || busy" @click="addTag">添加</button>
            </div>
            <button class="primary" :disabled="!verifiedUser(me) || busy" @click="saveTags">
              保存标签
            </button></template
          >
        </section>
        <section
          v-if="['审核中心', '异常处理'].includes(page)"
          class="panel queue-panel"
        >
          <template v-if="page === '审核中心'">
            <div class="row">
              <h3>用户资质 · {{ pendingUsers.length }} 人待审核</h3>
              <button
                @click="
                  reviewUser(pendingUsers[0] || { id: '', auditStatus: 0 })
                "
                :disabled="!users.length"
              >
                用户资质审核
              </button>
            </div>
            <button
              class="item"
              v-for="u in pendingUsers"
              :key="u.id"
              @click="reviewUser(u)"
            >
              <b>{{ u.username }}</b><span>{{ roles[u.role] }} · 已实名</span
              ><em>待审核</em><ChevronRight />
            </button>
            <h3 class="queue-heading">取消与退单申请</h3>
          </template>
          <button
            v-for="r in items"
            :key="r.id ?? r.exceptionId ?? r.applyId"
            class="item case-entry"
            :disabled="resolvedItem(r)"
            :class="{ priority: r.level === 'L3' && !resolvedItem(r) }"
            @click="processItem(r)"
          >
            <span class="case-title">
              <b>订单 #{{ r.orderId }}</b>
              <em>{{ r.level || roles[r.applyRole] || r.applyRole }}</em>
              <span class="case-state">{{
                workLabels[r.status] ?? r.status ?? r.auditStatus
              }}</span>
              <ChevronRight v-if="!resolvedItem(r)" :size="16" />
            </span>
            <span class="case-description">{{
              r.description || r.reason
            }}</span>
            <small v-if="deadlineLabel(r)">{{ deadlineLabel(r) }}</small>
            <span v-if="r.startedAt || r.resolvedAt" class="case-dates">
              <span v-if="r.startedAt"
                >介入于 {{ readableTime(r.startedAt) }}</span
              >
              <span v-if="r.resolvedAt"
                >办结于 {{ readableTime(r.resolvedAt) }}</span
              >
            </span>
            <span
              v-if="r.handleResult || r.auditRemark || r.result || r.remark"
              class="case-result"
            >
              {{
                r.handleResult || r.auditRemark || r.result || r.remark
              }}</span
            >
          </button>
          <EmptyView
            v-if="!items.length && !busy && !error"
            :title="page === '异常处理' ? '暂无异常记录' : '暂无取消或退单申请'"
          />
        </section>
        <Stats v-if="page === '统计看板' && stats" :data="stats" />
      </template>
    </main>

    <el-dialog
      v-if="modal"
      :model-value="!!modal"
      @close="modal = ''"
      :title="modal"
      width="min(520px,94vw)"
    >
      <div class="stack">
        <template v-if="modal === '添加宠物' || modal === '修改宠物'"
          ><el-input
            maxlength="50"
            v-model="form.name"
            placeholder="宠物名字" /><el-radio-group v-model="form.type"
            ><el-radio value="CAT">猫咪</el-radio
            ><el-radio value="DOG">狗狗</el-radio
            ><el-radio value="OTHER">其他</el-radio></el-radio-group>
          <el-input v-if="form.type === 'OTHER'" v-model="form.customType"
            maxlength="20" aria-label="宠物种类" placeholder="请填写宠物种类，如垂耳兔" />
          <div>
            年龄
            <el-input-number v-model="form.age" :min="1" :precision="0" /> 岁
          </div>
          <div>
            <el-checkbox v-model="form.isTimid" :true-value="1" :false-value="0"
              >胆小</el-checkbox
            ><el-checkbox
              v-model="form.isAggressive"
              :true-value="1"
              :false-value="0"
              >具有攻击性</el-checkbox
            >
          </div>
          <label>喂养要求<el-input v-model="form.medicationNote" maxlength="255"
            placeholder="选填，如早晚各喂一次" /></label>
          <label>备注<el-input v-model="form.allergyNote" maxlength="255"
            placeholder="选填，如过敏情况或其他注意事项" /></label>
        </template>
        <template v-if="modal === '宠物档案'"
          ><h3>
            {{ pet.name }} · {{ petKind(pet) }} ·
            {{ pet.age }} 岁
          </h3>
          {{ pet.isTimid ? "胆小" : "" }}
          {{ pet.isAggressive ? "有攻击性" : "" }}
          <p>
            喂养要求 · {{ pet.medicationNote || "未填写" }}<br />备注 ·
            {{ pet.allergyNote || "未填写" }}
          </p>
          <button
            v-if="extra.editPet"
            class="primary"
            @click="modal = '修改宠物'"
          >
            编辑档案
          </button>
          <button v-if="extra.removePet" @click="removePet">移除档案</button>
        </template>
        <template v-if="modal === '填写预约'"
          ><BookingNote :notice="notice" @reset="resetDraft" />
          <h3>
            {{ selected.name }}
            <small v-if="selected.minDuration"
              >· 至少 {{ selected.minDuration }} 分钟</small
            >
          </h3>
          <fieldset class="price-options">
            <legend>预约金额</legend>
            <label v-for="amount in bookingAmounts" :key="amount">
              <input type="radio" v-model="form.amount" :value="amount" name="booking-amount" />
              <span>{{ amount }} 元</span>
            </label>
          </fieldset>
          <PetPicker v-model="form.petId" :pets="pets" :walk="selected.walk" />
          <el-date-picker
            v-model="form.appointmentTime"
            value-format="YYYY-MM-DDTHH:mm:ss"
            :disabled-date="
              (d) => d.getTime() < new Date().setHours(0, 0, 0, 0)
            "
            type="datetime"
            placeholder="预约时间"
            style="width: 100%" />
          <el-radio-group v-model="form.accessMethod"
            ><el-radio value="PASSWORD">临时密码</el-radio
            ><el-radio value="KEY">实体钥匙</el-radio></el-radio-group
          >
          <div class="form-section">
            <h3>宠物当前健康状况</h3>
            <p class="hint">
              宠托师上门时会逐项核对，并记录与预约时不同的情况。
            </p>
            <label v-for="(label, k) in health" :key="k"
              >{{ label
              }}<el-input
                :maxlength="k === 'mentalState' ? 50 : 255"
                v-model="form[k]"
            /></label></div
        ></template>
        <template v-if="modal === '服务分类维护'">
          <el-select
            v-model="form.id"
            @change="
              (id) =>
                (form.description = services.find((s) => s.id === id)?.desc)
            "
          >
            <el-option
              v-for="s in services"
              :key="s.id"
              :value="s.id"
              :label="s.name"
            />
          </el-select>
          <label
            >服务说明<el-input
              type="textarea"
              :rows="3"
              maxlength="255"
              show-word-limit
              v-model="form.description"
          /></label>
        </template>
        <template v-if="modal === '用户资质审核'"
          >选择用户<el-select
            v-model="form.userId"
            filterable
            placeholder="搜索用户名或编号"
          >
            <el-option
              v-for="u in users"
              :key="u.id"
              :value="u.id"
              :label="
                u.username +
                ' #' +
                u.id +
                ' · ' +
                roles[u.role] +
                ' · ' +
                (verifiedUser(u) ? auditLabel(u.auditStatus) : '未实名')
              "
            /> </el-select
          >审核结果<el-radio-group v-model="form.auditStatus"
            ><el-radio
              v-for="item in auditOptions"
              :key="item.value"
              :value="item.value"
              >{{ item.label }}（{{ item.value }}）</el-radio
            ></el-radio-group
          ></template
        >
        <template v-if="modal === '处理异常'">
          <p>
            订单 #{{ selected.orderId }} · {{ selected.level }} ·
            {{ selected.description }}
          </p>
          <p v-if="selected.startedAt">
            已介入 · {{ readableTime(selected.startedAt) }}
          </p>
          <button
            v-if="needsIntervention"
            class="primary"
            :disabled="busy"
            @click="beginHandling"
          >
            开始介入
          </button>
          <el-radio-group
            v-else-if="selected.level === 'L3' || selected.level === 'L2'"
            v-model="form.action"
          >
            <el-radio v-if="selected.level === 'L2'" value="RESUME"
              >恢复服务</el-radio
            >
            <el-radio v-else value="REASSIGN">关闭并重新派单</el-radio>
            <el-radio value="CLOSE">关闭订单</el-radio>
          </el-radio-group>
          <p v-if="selected.level === '异议'">
            保存处理意见后，报告将交回宠主确认。
          </p>
        </template>
        <template v-if="modal === '审核申请'"
          ><p>{{ selected.reason }}</p>
          <el-radio-group v-model="form.pass"
            ><el-radio :value="true">通过</el-radio
            ><el-radio :value="false">驳回</el-radio></el-radio-group
          >
          <el-checkbox
            v-if="selected.applyRole === 'SITTER' && form.pass"
            v-model="form.reassign"
            >通过后重新派单</el-checkbox
          >
          <p v-if="form.pass && form.reassign">
            原订单关闭，系统会保留原记录并生成新的待接订单。
          </p>
        </template>
        <el-input
          v-if="!needsIntervention && ['审核申请', '处理异常'].includes(modal)"
          type="textarea"
          placeholder="填写处理意见"
          maxlength="500"
          v-model="form.remark"
        />
        <button
          class="primary"
          v-if="!needsIntervention && modal !== '宠物档案'"
          :disabled="busy"
          @click="save"
        >
          确认提交
        </button>
      </div></el-dialog
    >
    <el-drawer
      v-if="detail"
      :model-value="true"
      @close="detail = null"
      title="订单详情"
      size="min(540px,100vw)"
    >
      <LiveOrder
        :o="detail"
        :me="me"
        :title="serviceName(detail) + ' · ' + petName(detail)"
        :key="detail.id"
        :walk="serviceInfo(detail).walk"
        :focus-report="focusReport"
        :refresh="refreshDetail"
        @stage="updateStage"
        @expired="logout(false)"
        @verify="go('个人中心')"
      />
    </el-drawer>
  </div>
</template>
<style>
.price-options {
  border: 0;
  padding: 0;
  margin: 0;
  min-width: 0;
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 7px;
}
.price-options legend {
  margin-bottom: 9px;
  padding: 0;
}
.price-options label {
  cursor: pointer;
  position: relative;
}
.price-options input {
  position: absolute;
  opacity: 0;
  width: 1px;
}
.price-options span {
  display: block;
  padding: 10px 0;
  color: var(--green);
  text-align: center;
  font-size: 14px;
  font-weight: 600;
  background: white;
  border: 1px solid var(--line);
  border-radius: 12px;
  transition: background .2s, color .2s, border-color .2s;
}
.price-options label:hover span {
  border-color: var(--green);
}
.price-options input:checked + span {
  color: white;
  border-color: var(--green);
  background: var(--green);
}
.price-options input:focus-visible + span {
  outline: 2px solid var(--gold);
  outline-offset: 2px;
}
@media (max-width: 520px) {
  .price-options { grid-template-columns: repeat(3, 1fr); }
}
.tag-editor, .custom-tags {
  display: flex;
  align-items: center;
  gap: 10px;
}
.custom-tags { flex-wrap: wrap; }
.custom-tags .el-tag {
  background: #edf2e9;
  color: var(--green);
  border-color: #d2dfd0;
  max-width: 100%;
  height: auto;
  padding: 7px 12px;
  white-space: normal;
  overflow-wrap: anywhere;
}
.tag-editor button {
  padding: 10px 18px;
  flex: none;
  border-radius: 12px;
  background: #edf2e9;
  color: var(--green);
}

.live .event-alert {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 18px;
  background: #ffefd9;
  color: #814726;
  width: 100%;
  border-radius: 16px;
  text-align: left;
  white-space: normal;
}
.event-alert span {
  flex: 1;
  text-align: right;
}
.live .item {
  overflow-wrap: anywhere;
}

.live .case-entry {
  display: grid;
  grid-template-columns: minmax(0, 1fr);
  gap: 7px;
  font-size: 14px;
  line-height: 1.65;
  white-space: normal;
}
.live .case-entry:disabled {
  opacity: 1;
  color: #586963;
  cursor: default;
}
.live .case-entry:disabled::before {
  display: none;
}
.case-title,
.case-dates {
  display: flex;
  align-items: center;
  gap: 6px 12px;
  flex-wrap: wrap;
}
.case-title b {
  font-size: 15px;
}
.case-title svg {
  color: #789083;
}
.case-state {
  margin-left: auto;
  color: var(--green);
  font-weight: 600;
  font-size: 13px;
}
.case-dates {
  color: #596963;
  font-size: 12px;
}
.case-entry:enabled .case-description {
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.case-description,
.case-result {
  white-space: pre-wrap;
}
.case-result {
  border-left: 2px solid #bccdb8;
  padding-left: 10px;
}
.detail .window-warning {
  background: #fff3e0;
  border-radius: 12px;
  color: #83441c;
  padding: 12px 14px;
  font-size: 14px;
  line-height: 1.65;
  margin: 0;
}
@media (max-width: 620px) {
  .live .case-title {
    gap: 5px 8px;
  }
  .live .case-title em {
    margin: 0;
    flex: none;
  }
  .live .case-title b {
    min-width: 0;
    overflow-wrap: anywhere;
  }
  .live .case-entry {
    padding-block: 16px;
  }
  .live .queue-panel {
    min-width: 0;
  }
  .live .queue-panel > .row {
    flex-wrap: wrap;
    gap: 8px 12px;
  }
  .live .queue-panel > .row button,
  .detail > button.primary,
  .el-dialog .stack > button.primary {
    min-height: 44px;
  }
  .live .queue-panel .item > *,
  .detail .row > *,
  .el-dialog .stack > * {
    min-width: 0;
    max-width: 100%;
  }
  .live .queue-panel .item > b,
  .detail .row h3,
  .el-dialog .stack p,
  .el-message-box__message {
    overflow-wrap: anywhere;
    white-space: normal;
  }
  .detail .row {
    flex-wrap: wrap;
  }
  .detail .row h3 {
    flex: 1 1 140px;
  }
  .detail .row em {
    flex: none;
  }
  .live .el-dialog {
    max-width: calc(100% - 28px);
    margin: 3vh auto;
    margin-block: 3dvh;
    max-height: 94vh;
    max-height: 94dvh;
    display: flex;
    flex-direction: column;
  }
  .live .el-dialog .el-dialog__body {
    overflow-y: auto;
    overscroll-behavior: contain;
    padding: 3px 2px 6px;
    margin-inline: -2px;
  }
  .live .el-dialog .el-dialog__header {
    flex-shrink: 0;
  }
  .el-dialog .el-radio-group {
    row-gap: 4px;
  }
  .el-dialog .el-radio {
    min-height: 36px;
    height: auto;
    white-space: normal;
  }
  .el-dialog .el-radio__label {
    overflow-wrap: anywhere;
  }
  .el-message-box .el-message-box__btns {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
  }
  .el-message-box .el-message-box__btns button {
    margin: 0;
    min-height: 40px;
    flex: 1 1 auto;
  }
}

.queue-heading {
  margin: 24px 0 12px;
}
.live .item small {
  display: block;
  color: #985126;
  font-size: 12px;
  margin-top: 5px;
}
.role-picker {
  display: grid;
  grid-auto-flow: column;
  grid-auto-columns: minmax(0, 1fr);
  gap: 3px;
  padding: 4px;
  border-radius: 14px;
  background: #eef0e9;
}
.role-picker label {
  position: relative;
  cursor: pointer;
}
.role-picker input {
  position: absolute;
  inset: 0;
  opacity: 0;
  width: 100%;
  height: 100%;
  cursor: pointer;
  margin: 0;
}
.role-picker span {
  display: grid;
  place-items: center;
  min-height: 40px;
  border-radius: 11px;
  color: #55635c;
  font-size: 14px;
  font-weight: 600;
  transition:
    color 0.18s,
    background-color 0.18s,
    box-shadow 0.18s;
}
.role-picker label:hover span {
  color: var(--green);
}
.role-picker input:checked + span {
  background: var(--green);
  color: #fffdf6;
  box-shadow: 0 3px 8px #1b39261c;
}
.role-picker input:focus-visible + span {
  outline: 2px solid var(--green);
  outline-offset: 2px;
}
.live main.authPage > .sign-in {
  margin-top: 0;
}
.live .sign-in .el-alert {
  margin: 0;
}
.live main > .narrow {
  margin-top: 6vh;
}
.live .el-alert {
  margin-bottom: 18px;
}
@media (min-width: 621px) {
  .live .el-dialog {
    margin-top: 5vh;
  }
}
.live .stack {
  gap: 13px;
}
@media (max-width: 620px) {
  header .wrap {
    height: auto;
    flex-wrap: wrap;
  }
  .live .switch {
    max-width: 45%;
    overflow: hidden;
  }
}
</style>
