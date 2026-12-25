<script setup>
import {
  ref,
  computed,
  defineAsyncComponent,
  onMounted,
  onBeforeUnmount,
} from "vue";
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
import LiveOrder from "./LiveOrder.vue";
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
  "api",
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
const tagKey = (id) => "pawday:tags:" + id;
function loadTags(id) {
  try {
    const saved = JSON.parse(localStorage.getItem(tagKey(id)) || "null");
    return Array.isArray(saved) ? saved : null;
  } catch {
    return null;
  }
}
function saveTags() {
  if (!me.value) return;
  try {
    localStorage.setItem(
      tagKey(me.value.id),
      JSON.stringify(me.value.tags || []),
    );
  } catch {
    return msg.error("未能保存标签，请检查浏览器存储设置");
  }
  msg.success("标签已保存在当前浏览器");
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
// Background responses must never overwrite an open order or a newer navigation.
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
  if (checking || !mayCheck()) return;
  const start = version;
  const user = me.value;
  checking = true;
  try {
    const fresh = rows(await api.mine(user.id)).map(order);
    if (start !== version || user !== me.value || !mayCheck()) return;
    const changed = fresh.find(
      (o) =>
        ["REPORT_PENDING", "交接差异"].includes(o.state) &&
        !orders.value.some((old) => old.id == o.id && old.state === o.state),
    );
    orders.value = fresh;
    if (changed)
      msg.info(
        petName(changed) +
          (changed.state === "REPORT_PENDING"
            ? "的服务报告已送达"
            : "的交接情况有变化，请确认"),
      );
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
    return;
  }
  if (p === "异常处理" || p === "审核中心") {
    items.value = rows(
      await (p === "异常处理" ? api.exceptions() : api.applications()),
    );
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
function sign() {
  run(async () => {
    const { username, password, phone, role } = auth.value;
    if (!username?.trim() || !password)
      return msg.warning("请填写用户名和密码");
    if (reg.value) {
      if (!/^1\d{10}$/.test(phone)) return msg.warning("请填写手机号");
      await api.register({ username, password, phone, role });
      reg.value = false;
      auth.value.password = "";
      return msg.success("注册成功，请登录");
    }
    const signed = account(await api.login({ username, password }));
    if (signed.role === "SITTER")
      signed.tags = loadTags(signed.id) ?? signed.tags;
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
    medicationNote: "无",
    allergyNote: "无",
  };
  if (p) {
    for (const k of [
      "name",
      "type",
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
      amount: s.price == null ? undefined : Number(s.price),
      accessMethod: "PASSWORD",
      mentalState: "正常",
      skinWound: "无",
      vomitDiarrhea: "无",
      medicationRecord: "无",
    },
    pets.value.filter((p) => !s.walk || p.type === "DOG"),
    s.price != null,
  );
  modal.value = "填写预约";
}
function resetDraft() {
  draft.discard(selected.value.id);
  book(selected.value);
}
function processItem(i) {
  selected.value = i;
  form.value = { pass: true, remark: "" };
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
          !(b.amount >= 0) ||
          Object.keys(health).some((k) => !String(b[k] ?? "").trim())
        )
          return msg.warning("请检查服务、宠物、金额、预约时间和健康状况");
        await api.create(b);
        draft.discard(s.id);
        next = "我的订单";
        break;
      case "处理异常":
        if (!b.remark?.trim()) return msg.warning("请填写处理结果");
        await api.handle(s.id ?? s.exceptionId, b.remark);
        break;
      case "审核申请":
        if (!b.remark?.trim()) return msg.warning("请填写审核意见");
        await api.audit(s.id ?? s.applyId, b.pass, b.remark);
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
// Apply each fresh detail to the open drawer and its list together.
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
function open(o, focus = false) {
  run(async () => {
    const next = await fetchDetail(o);
    focusReport.value = focus;
    updateOrder(next);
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
        <a v-else class="connect" href="?mode=mock">本地演示</a>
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
      <el-alert v-if="error" type="error" :title="error" @close="error = ''" />
      <section v-if="!me" class="panel narrow stack sign-in">
        <h2>{{ reg ? "创建爪伴账号" : "欢迎回到爪伴" }}</h2>
        <p>后端模式 · 使用平台账号{{ reg ? "注册" : "登录" }}</p>
        <el-input v-model.trim="auth.username" placeholder="用户名" />
        <el-input
          v-model="auth.password"
          placeholder="密码"
          type="password"
          show-password
          @keyup.enter="sign"
        />
        <template v-if="reg"
          ><el-input v-model="auth.phone" placeholder="手机号" /><el-radio-group
            v-model="auth.role"
            ><el-radio value="PET_OWNER">宠主</el-radio
            ><el-radio value="SITTER">宠托师</el-radio></el-radio-group
          ></template
        >
        <button class="primary" @click="sign">
          {{ reg ? "注册" : "登录" }}
        </button>
        <button @click="reg = !reg">
          {{ reg ? "返回登录" : "注册新账号" }}
        </button>
      </section>
      <template v-else>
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
          <button @click="go(page)"><RefreshCw :size="16" />刷新</button>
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
                <i class="avatar" :class="{ dog: p.type === 'DOG' }" />
                <div>
                  <b>{{ p.name }}</b>
                  <p>
                    {{ p.type === "DOG" ? "狗狗" : "猫咪" }} · {{ p.age }} 岁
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
                <p># {{ o.id }}</p>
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
            <p>标签只保存在当前浏览器，不会同步到其他设备。</p>
            <el-checkbox-group v-model="me.tags" :disabled="!verifiedUser(me)">
              <el-checkbox v-for="t in tagOptions" :key="t" :value="t">{{
                t
              }}</el-checkbox>
            </el-checkbox-group>
            <button :disabled="!verifiedUser(me)" @click="saveTags">
              保存标签
            </button></template
          >
        </section>
        <section v-if="['审核中心', '异常处理'].includes(page)" class="panel">
          <div class="row" v-if="page === '审核中心'">
            <h3>取消与退单申请</h3>
            <button
              @click="
                form = { auditStatus: 0, userId: '' };
                modal = '用户资质审核';
              "
            >
              用户资质审核
            </button>
          </div>
          <button
            v-for="r in items"
            class="item"
            :disabled="resolvedItem(r)"
            :class="{ priority: r.level === 'L3' && !resolvedItem(r) }"
            @click="processItem(r)"
          >
            <b>订单 #{{ r.orderId }}</b
            ><em>{{ r.level || roles[r.applyRole] || r.applyRole }}</em
            >{{ r.description || r.reason }}
            {{ workLabels[r.status] ?? r.status ?? r.auditStatus }}
            {{ r.handleResult || r.auditRemark || r.result || r.remark
            }}<ChevronRight v-if="!resolvedItem(r)" /></button
          ><EmptyView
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
            v-model="form.name"
            placeholder="宠物名字" /><el-radio-group v-model="form.type"
            ><el-radio value="CAT">猫咪</el-radio
            ><el-radio value="DOG">狗狗</el-radio></el-radio-group
          >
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
          喂药要求<el-input v-model="form.medicationNote" />过敏备注<el-input
            v-model="form.allergyNote"
        /></template>
        <template v-if="modal === '宠物档案'"
          ><h3>{{ pet.name }} · {{ pet.type }} · {{ pet.age }} 岁</h3>
          {{ pet.isTimid ? "胆小" : "" }}
          {{ pet.isAggressive ? "有攻击性" : "" }}
          <p>
            喂药要求 · {{ pet.medicationNote }}<br />过敏备注 ·
            {{ pet.allergyNote }}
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
          <label
            >金额　<el-input-number
              v-model="form.amount"
              :min="0"
              :precision="2"
              :disabled="selected.price != null"
          /></label>
          <PetPicker v-model="form.petId" :pets="pets" :walk="selected.walk" />
          <el-date-picker
            v-model="form.appointmentTime"
            value-format="YYYY-MM-DDTHH:mm:ss"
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
            <label v-for="(label, k) in health"
              >{{ label }}<el-input v-model="form[k]"
            /></label></div
        ></template>
        <template v-if="modal === '用户资质审核'"
          >用户编号<el-input
            v-model.trim="form.userId"
            placeholder="输入待审核用户 ID"
          />审核结果<el-radio-group v-model="form.auditStatus"
            ><el-radio
              v-for="item in auditOptions"
              :key="item.value"
              :value="item.value"
              >{{ item.label }}（{{ item.value }}）</el-radio
            ></el-radio-group
          ></template
        >
        <template v-if="modal === '审核申请'"
          ><p>{{ selected.reason }}</p>
          <el-radio-group v-model="form.pass"
            ><el-radio :value="true">通过</el-radio
            ><el-radio :value="false">驳回</el-radio></el-radio-group
          ></template
        >
        <el-input
          v-if="['审核申请', '处理异常'].includes(modal)"
          type="textarea"
          placeholder="填写处理意见"
          v-model="form.remark"
        />
        <button
          class="primary"
          v-if="modal !== '宠物档案'"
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
.connect {
  font-size: 13px;
  color: var(--green);
  white-space: nowrap;
  text-decoration: none;
}
.live main > .narrow {
  margin-top: 6vh;
}
.live .el-alert {
  margin-bottom: 18px;
}
.live .el-dialog {
  margin-top: 5vh;
}
.live .stack {
  gap: 13px;
}
@media (max-width: 620px) {
  .connect {
    font-size: 11px;
  }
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
