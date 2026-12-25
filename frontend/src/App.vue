<script setup>
import { computed, ref, defineAsyncComponent } from "vue";
import {
  ArrowRight,
  ChevronRight,
  ChevronDown,
  Bell,
  MapPin,
  Plus,
  Clock3,
  ArrowLeft,
  Repeat2,
} from "lucide-vue-next";
import { msg } from "./messages";
import {
  db,
  roles,
  minute,
  now,
  fmt,
  notify,
  health,
  fresh,
  upload,
} from "./store";
import Navigation from "./Navigation.vue";
import ReportShortcut from "./ReportShortcut.vue";
import PriorityNotice from "./PriorityNotice.vue";
import BookingNote from "./BookingNote.vue";
import PetCards from "./PetCards.vue";
import OrderTools from "./OrderTools.vue";
import OrderSummary from "./OrderSummary.vue";
import EmptyView from "./EmptyView.vue";
import { useDrafts } from "./useDrafts";
import { confirmAction } from "./confirmAction";
import { filters, prioritized, priority, frontStatus } from "./experience";
import Hero from "./Hero.vue";
import Brand from "./Brand.vue";
import Benefits from "./Benefits.vue";
import ServiceCard from "./ServiceCard.vue";
import ServiceIcon from "./ServiceIcon.vue";
import PetPicker from "./PetPicker.vue";
import Detail from "./Detail.vue";
import OrderWait from "./OrderWait.vue";
const online = location.protocol !== "file:";
const Board = defineAsyncComponent(() => import("./Board.vue"));
const user = (id) => db.users.find((x) => x.id === id);
const me = computed(() => user(db.uid)),
  role = computed(() => roles.indexOf(me.value?.role));
const menus = [
  ["首页", "预约服务", "我的订单", "宠物档案"],
  ["接单大厅", "我的订单", "个人中心"],
  ["统计看板", "订单监管", "审核中心", "异常处理", "服务管理"],
];
const nav = computed(() => menus[role.value] || []);
const page = ref(nav.value[0] || "登录"),
  current = ref(),
  filter = ref("全部"),
  search = ref(""),
  modal = ref(""),
  form = ref({}),
  booking = ref({}),
  auth = ref({ role: "宠主" });
const pets = computed(() => db.pets.filter((p) => p.owner === db.uid));
const messages = computed(() => db.messages.filter((m) => m.to === db.uid));
const home = computed(() => page.value === "首页");
const draft = useDrafts(
  "mock",
  computed(() => db.uid),
  booking,
  () => page.value === "填写预约",
);
const { notice } = draft;
const returning = ref(null);
const orders = computed(() =>
  db.orders.filter((o) => {
    if (page.value === "接单大厅") return o.status === "待接单";
    if (page.value === "异常处理")
      return o.events.length || o.status === "报告异议";
    if (page.value === "审核中心") return !!o.request;
    return role.value === 2 || o[role.value ? "sitter" : "owner"] === db.uid;
  }),
);
const ranked = computed(() => prioritized(orders.value, frontStatus));
const urgent = computed(() =>
  ranked.value.filter((o) => priority(frontStatus(o)) < 100),
);
const pendingReports = computed(() =>
  home.value && !urgent.value.length
    ? orders.value.filter(
        (o) => o.status === "报告待确认" && o.end && !o.request,
      )
    : [],
);
const focusReport = ref(false);
const options = computed(() => {
  const rows = filters(ranked.value, frontStatus, "全部");
  if (role.value === 2)
    rows.push({
      value: "低分抽查",
      label: "低分抽查",
      count: orders.value.filter((o) => o.score < 80).length,
    });
  return rows;
});
const visible = computed(() =>
  home.value
    ? ranked.value.slice(0, 3)
    : ranked.value.filter(
        (o) =>
          (filter.value === "全部" ||
            frontStatus(o) === filter.value ||
            (filter.value === "低分抽查" && o.score < 80)) &&
          [o.id, o.pet.name, o.area, o.service.name]
            .join(" ")
            .includes(search.value.trim()),
      ),
);
function resetSearch() {
  search.value = "";
  filter.value = "全部";
}
function go(p) {
  page.value = p;
  modal.value = "";
  filter.value = "全部";
  search.value = "";
  window.scrollTo(0, 0);
}
function login(id) {
  if (!id) draft.clear();
  returning.value = null;
  if (page.value === "填写预约") go(nav.value[0]);
  booking.value = {};
  db.uid = id;
  auth.value = { role: "宠主" };
  go(nav.value[0] || "登录");
}
function open(o, focus = false) {
  focusReport.value = focus;
  current.value = o;
  modal.value = "订单详情";
}
const clone = (x) => JSON.parse(JSON.stringify(x));
function edit(p, returnIndex = null) {
  returning.value = returnIndex;
  form.value = p
    ? clone(p)
    : { owner: db.uid, kind: "猫咪", age: 1, sex: "母", traits: [] };
  modal.value = "宠物档案";
}
async function removePet() {
  const { id, name } = form.value;
  if (
    !(await confirmAction(
      "移除宠物档案？",
      "移除后，预约时将无法再选择「" + name + "」。历史订单仍保留。",
      "移除档案",
      "保留档案",
    ))
  )
    return;
  db.pets = db.pets.filter((x) => x.id !== id);
  modal.value = "";
}
function savePet() {
  const p = form.value;
  if (!p.name?.trim() || !p.breed?.trim() || !p.age)
    return msg.warning("请完善名字、品种和年龄");
  if (p.id)
    Object.assign(
      db.pets.find((x) => x.id === p.id),
      p,
    );
  else {
    p.id = Date.now();
    db.pets.push(p);
  }
  modal.value = "";
  msg.success("档案已保存");
  if (returning.value != null) {
    const index = returning.value;
    returning.value = null;
    book(index);
  }
}
function heroBooking(walk) {
  const index = Number(walk);
  if (walk === undefined || !db.services[index]?.on) return go("预约服务");
  book(index);
}
function book(i) {
  if (me.value.status !== "已认证") {
    go("个人中心");
    return msg.warning("请先完成实名认证");
  }
  if (!pets.value.length) {
    edit(undefined, i);
    if (i) form.value.kind = "狗狗";
    return msg.info("先添加宠物，保存后继续预约");
  }
  const eligible = pets.value.filter((p) => !i || p.kind === "狗狗");
  draft.start(i, { ...fresh(), type: i, petId: eligible[0]?.id }, eligible);
  go("填写预约");
}
function resetDraft() {
  const i = booking.value.type;
  draft.discard(i);
  book(i);
}
function submit() {
  if (page.value !== "填写预约") return;
  const b = booking.value,
    p = pets.value.find((x) => x.id === b.petId);
  if (!p || (b.type && p.kind !== "狗狗"))
    return msg.warning("请选择本次服务的宠物");
  if (!b.address?.trim() || !b.area) return msg.warning("请填写完整的上门地址");
  const missing = b.health.findIndex((x) => !x?.trim());
  if (missing >= 0)
    return msg.warning("请补充宠物健康状况中的“" + health[missing] + "”");
  if (!b.time || +b.time < Date.now() - minute)
    return msg.warning("请选择当前或未来时间");
  const id = Date.now();
  db.orders.unshift({
    ...b,
    time: +b.time,
    id,
    created: id,
    owner: db.uid,
    pet: clone(p),
    service: clone(db.services[b.type]),
    status: "待接单",
    code: String(Math.floor(100000 + Math.random() * 900000)),
    checks: [],
    events: [],
    pics: [],
    logs: [],
  });
  draft.discard(b.type);
  go("我的订单");
  msg.success("预约已发布，等待宠托师接单");
}
async function sign() {
  const a = auth.value,
    reg = page.value === "注册";
  if (!/^1\d{10}$/.test(a.phone) || !a.pass || a.pass.length < 6)
    return msg.warning("请输入手机号和至少 6 位演示密码");
  const found = db.users.find((u) => u.phone === a.phone);
  const hash = Array.from(
    new Uint8Array(
      await crypto.subtle.digest(
        "SHA-256",
        new TextEncoder().encode(a.phone + a.pass),
      ),
    ),
  ).join("-");
  if (reg) {
    if (found || !a.name?.trim()) return msg.warning("手机号已使用或昵称为空");
    db.users.push({
      name: a.name,
      role: a.role,
      id: Date.now(),
      phone: a.phone,
      hash,
      status: "未认证",
      tags: [],
    });
    login(db.users.at(-1).id);
    go("个人中心");
  } else if (found?.hash === hash) login(found.id);
  else msg.error("手机号或密码错误");
}
function audit(u, status) {
  u.status = status;
  notify({}, "认证审核结果 · " + status, [u.id]);
}
const avg = computed(() => {
  const a = db.orders.filter((o) => o.sitter === db.uid && o.score != null);
  return a.length
    ? (a.reduce((s, o) => s + o.score, 0) / a.length).toFixed(1)
    : "—";
});
</script>
<template>
  <header class="app-bar" :class="{ operations: role === 2 }">
    <div class="wrap row">
      <Brand @click="go(nav[0] || '登录')" />
      <span class="city"><MapPin :size="16" />武汉</span>
      <Navigation :items="nav" :current="page" @navigate="go" />
      <template v-if="me">
        <el-dropdown trigger="click" @command="login"
          ><button class="switch"><Repeat2 :size="16" />{{ me.role }}端</button
          ><template #dropdown
            ><el-dropdown-menu
              ><el-dropdown-item v-for="(r, i) in roles" :command="i + 1"
                >演示 · {{ r }}端</el-dropdown-item
              ></el-dropdown-menu
            ></template
          ></el-dropdown
        >
        <button class="bell" aria-label="消息中心" @click="go('消息中心')">
          <Bell :size="21" /><i v-if="messages.some((m) => !m.read)" />
        </button>
        <el-dropdown
          trigger="click"
          @command="(v) => v && (v === '退出登录' ? login(null) : go(v))"
          ><button class="row account" :aria-label="me.name + '的账号菜单'">
            <b class="monogram">{{ me.name.slice(0, 1) }}</b><span>{{
              me.name
            }}</span
            ><ChevronDown :size="15" /></button
          ><template #dropdown
            ><el-dropdown-menu
              ><el-dropdown-item
                v-for="p in ['个人中心', '退出登录']"
                :command="p"
                >{{ p }}</el-dropdown-item
              ><el-dropdown-item v-if="online" divided
                ><a class="connect" href="?mode=api"
                  >连接后端</a
                ></el-dropdown-item
              ></el-dropdown-menu
            ></template
          ></el-dropdown
        >
      </template>
    </div>
  </header>
  <main
    class="wrap"
    :key="page"
    :class="{
      authPage: !me,
      dashboard: page === '统计看板',
      operations: role === 2,
      staff: role === 1,
    }"
  >
    <PriorityNotice
      v-if="home || page === '统计看板'"
      :orders="urgent"
      :status="frontStatus"
      :name="(o) => o.pet.name + ' · ' + o.service.name"
      @open="open"
    />
    <ReportShortcut
      v-if="pendingReports.length"
      :pet="pendingReports[0].pet"
      :name="pendingReports[0].pet.name"
      :service="pendingReports[0].service.name"
      :count="pendingReports.length"
      @open="open(pendingReports[0], true)"
    />
    <Hero
      v-if="home"
      :class="{ compact: pendingReports.length || urgent.length }"
      @book="heroBooking"
    />
    <div v-else class="title page-heading">
      <h2>{{ page }}</h2>
      <button
        v-if="me && !nav.includes(page)"
        @click="go(page === '填写预约' ? '预约服务' : nav[0])"
      >
        <ArrowLeft />返回
      </button>
    </div>
    <section v-if="!me" class="panel narrow stack sign-in">
      <h2>{{ page === "登录" ? "欢迎回到爪伴" : "创建爪伴账号" }}</h2>
      <p>本地演示，请使用虚构信息</p>
      <template v-if="page === '注册'"
        ><el-radio-group v-model="auth.role"
          ><el-radio value="宠主">宠主</el-radio
          ><el-radio value="宠托师">宠托师</el-radio></el-radio-group
        ><el-input placeholder="昵称" v-model="auth.name"
      /></template>
      <el-input v-model="auth.phone" placeholder="手机号码" /><el-input
        v-model="auth.pass"
        type="password"
        show-password
        placeholder="演示密码（至少 6 位）"
        @keyup.enter="sign"
      />
      <button class="primary" @click="sign">{{ page }}</button><button
        @click="go(page === '登录' ? '注册' : '登录')"
      >
        {{ page === "登录" ? "注册新账号" : "返回登录" }}
      </button>
      <div class="row">
        <button v-for="(r, i) in roles" @click="login(i + 1)">
          {{ r }}演示
        </button>
      </div>
      <a v-if="online" class="connect" href="?mode=api">连接后端</a>
    </section>
    <div :class="{ layout: home }">
      <section v-if="home || page === '预约服务'">
        <div class="title" v-if="home">
          <h2>预约服务</h2>
          <button @click="go('预约服务')">全部服务 <ChevronRight /></button>
        </div>
        <div class="grid services">
          <template v-for="(s, i) in db.services"
            ><ServiceCard
              v-if="s.on"
              :draft="draft.exists(i)"
              :service="s"
              :walk="!!i"
              @click="book(i)"
          /></template>
        </div>
        <el-empty
          v-if="!db.services.some((s) => s.on)"
          description="暂无可预约服务"
        />
        <Benefits v-if="!home" />
        <section v-if="!home" class="panel">
          <h3>预约须知</h3>
          <p v-for="s in db.services">
            {{ s.name }} · 单次至少 {{ s.min }} 分钟，预约时间起 1 小时内完成。
          </p>
          <p>
            请提前准备食物和用品。上门时宠托师将拍照核验健康状态，服务结束后请在订单中查看报告。
          </p>
        </section>
      </section>
      <section v-if="home || page === '宠物档案'">
        <div class="title">
          <h2>
            我的宠物 <em>{{ pets.length }}</em>
          </h2>
          <button @click="edit()"><Plus />添加宠物</button>
        </div>
        <PetCards v-if="!home && pets.length" :pets="pets" @edit="edit" />
        <div v-else class="panel pets">
          <button
            v-for="p in home ? pets.slice(0, 2) : pets"
            class="item"
            @click="edit(p)"
          >
            <i
              class="avatar"
              :class="{ dog: p.kind === '狗狗' }"
              :style="
                p.pic ? { background: 'url(' + p.pic + ') center/cover' } : {}
              "
            />
            <div>
              <b
                >{{ p.name }}
                <span :class="p.sex === '公' ? 'blue' : 'pink'">{{
                  p.sex === "公" ? "♂" : "♀"
                }}</span></b
              >
              <p>{{ p.breed }} · {{ p.age }} 岁</p>
            </div>
            <ChevronRight />
          </button>
          <EmptyView
            v-if="!pets.length"
            pet
            title="还没有宠物档案"
            desc="添加名字和照护信息，预约时直接选用。"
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
    <section
      v-if="
        home ||
        ['我的订单', '接单大厅', '订单监管', '审核中心', '异常处理'].includes(
          page,
        )
      "
    >
      <template v-if="page === '审核中心'"
        ><div class="panel">
          <h3>实名认证与资质</h3>
          <div
            class="item"
            v-for="u in db.users.filter((u) => u.role !== '管理员')"
          >
            <b>{{ u.name }} · {{ u.role }}</b
            ><span>{{ u.real }} {{ u.proof }} {{ u.status }}</span
            ><template v-if="u.status === '待审核'"
              ><el-button @click="audit(u, '已认证')">通过</el-button
              ><el-button @click="audit(u, '未通过')">驳回</el-button></template
            >
          </div>
        </div>
        <h3>取消与退单</h3></template
      >
      <div class="title" v-if="home">
        <h2>近期订单</h2>
        <button @click="go('我的订单')">全部订单 <ChevronRight /></button>
      </div>
      <template v-else>
        <OrderSummary
          v-if="['我的订单', '订单监管'].includes(page) && orders.length"
          :names="orders.map(frontStatus)"
        />
        <OrderTools
          v-model:query="search"
          v-model:filter="filter"
          :options="options"
          all="全部"
          placeholder="搜索订单号、宠物、区域或服务"
        />
      </template>
      <div class="panel list">
        <button
          class="item order"
          v-for="o in visible"
          :key="o.id"
          :class="{ priority: priority(frontStatus(o)) < 100 }"
          @click="open(o)"
        >
          <ServiceIcon :walk="!!o.type" />
          <div>
            <b>{{ o.service.name }} · {{ o.pet.name }}</b>
            <p># {{ o.id }}</p>
            <OrderWait v-if="o.status === '待接单'" :order="o" demo />
          </div>
          <div>
            <Clock3 :size="15" /> {{ fmt(o.time) }}
            <p>武汉市 · {{ o.area }}</p>
          </div>
          <span class="grow">{{
            page === "接单大厅"
              ? o.pet.habit || "无特殊习性"
              : user(o.sitter)?.name || "等待接单"
          }}</span>
          <b>¥{{ o.service.price }}</b
          ><em :data-state="frontStatus(o)">{{ frontStatus(o) }}</em
          ><ChevronRight />
        </button>
        <EmptyView
          v-if="!visible.length"
          :filtered="!!search || filter !== '全部'"
          :title="
            search || filter !== '全部' ? '没有匹配的订单' : '暂无相关订单'
          "
          :action="
            search || filter !== '全部'
              ? '清除筛选'
              : role === 0
                ? '预约服务'
                : ''
          "
          @action="search || filter !== '全部' ? resetSearch() : go('预约服务')"
        />
      </div>
    </section>

    <BookingNote
      v-if="page === '填写预约'"
      :notice="notice"
      @reset="resetDraft"
    />
    <section v-if="page === '填写预约'" class="grid booking">
      <div class="panel stack">
        <h3>
          <ServiceIcon :walk="!!booking.type" />
          {{ db.services[booking.type].name }} · ¥{{
            db.services[booking.type].price
          }}
        </h3>
        <PetPicker
          v-model="booking.petId"
          :pets="pets"
          :walk="!!booking.type"
        />
        <div>上门时间（服务窗口 1 小时）</div>
        <el-date-picker
          v-model="booking.time"
          type="datetime"
          value-format="x"
          format="YYYY-MM-DD HH:mm"
          aria-label="上门时间"
          style="width: 100%"
        />
        <div>上门地址 · 武汉市</div>
        <el-select v-model="booking.area"
          ><el-option
            v-for="s in '洪山 武昌 江汉 汉阳 江岸 青山 硚口 黄陂 东西湖 江夏 新洲 蔡甸 汉南'.split(
              ' ',
            )"
            :value="s + '区'"
        /></el-select>
        <el-input v-model="booking.address" placeholder="街道、小区及门牌号" />
        <div>入户方式</div>
        <el-radio-group v-model="booking.entry">
          <el-radio value="实体钥匙">实体钥匙</el-radio
          ><el-radio value="临时密码">临时密码</el-radio>
        </el-radio-group>
        <p>
          {{
            booking.entry === "临时密码"
              ? "模拟密码在核验通过后可查看，最早提前 30 分钟生效，服务结束 30 分钟后失效"
              : "请提前约定钥匙交接方式"
          }}
        </p>
      </div>
      <div class="panel stack health-panel">
        <h3>宠物当前健康状况</h3>
        <p class="hint">宠托师上门时会逐项核对，如有变化会记录并请你确认。</p>
        <label v-for="(k, i) in health"
          >{{ k }}<el-input v-model="booking.health[i]" /></label
        ><el-input
          type="textarea"
          placeholder="特殊习性、服务要求"
          v-model="booking.memo"
        />
        <div class="booking-foot">
          <div>
            <span
              >{{
                pets.find((p) => p.id === booking.petId)?.name || "请选择宠物"
              }}
              · {{ db.services[booking.type].name }}</span
            ><b>¥{{ db.services[booking.type].price }}</b>
          </div>
          <button class="primary" @click="submit">发布预约</button>
        </div>
      </div>
    </section>
    <section v-if="page === '个人中心'" class="panel stack narrow">
      <h3>{{ me.name }} · {{ me.role }} · {{ me.status }}</h3>
      <template v-if="['未认证', '未通过'].includes(me.status)">
        <p>仅供演示，请勿输入真实身份资料</p>
        <el-input v-model="me.real" placeholder="姓名" /><el-input
          v-model="me.proof"
          placeholder="认证材料说明 / 从业经历"
        /><button
          class="primary"
          @click="
            me.real?.trim() && me.proof?.trim()
              ? audit(me, '待审核')
              : msg.warning('请补充姓名与材料')
          "
        >
          提交审核
        </button></template
      >
      <template v-if="role === 1"
        ><h3>服务报告平均可信度 · {{ avg }}</h3>
        擅长标签<el-checkbox-group
          v-model="me.tags"
          :disabled="me.status !== '已认证'"
          ><el-checkbox
            v-for="t in [
              '擅长猫咪',
              '擅长大型犬',
              '照料胆小宠物',
              '老年宠物',
              '喂药护理',
            ]"
            :value="t"
            >{{ t }}</el-checkbox
          ></el-checkbox-group
        ></template
      >
      <button @click="login(null)">退出登录</button>
    </section>
    <section class="panel" v-if="page === '消息中心'">
      <button @click="messages.forEach((m) => (m.read = true))">全部已读</button
      ><button
        class="item"
        v-for="m in messages"
        @click="
          m.read = true;
          m.id && open(db.orders.find((o) => o.id === m.id));
        "
      >
        <em v-if="!m.read">新</em>{{ m.text }} · {{ fmt(m.at)
        }}<ChevronRight /></button
      ><EmptyView
        v-if="!messages.length"
        title="暂无消息"
        desc="服务进度和报告通知会显示在这里。"
      />
    </section>
    <section class="grid" v-if="page === '服务管理'">
      <div class="panel stack" v-for="s in db.services">
        <h3>{{ s.name }}</h3>
        服务介绍<el-input v-model="s.desc" />单次价格<el-input-number
          v-model="s.price"
          :min="1"
          :value-on-clear="1"
        /><el-switch
          v-model="s.on"
          active-text="开放预约"
          inactive-text="暂停"
        />修改自动保存
      </div>
    </section>
    <Board v-if="page === '统计看板'" />
  </main>
  <el-dialog
    v-if="modal === '宠物档案'"
    :model-value="true"
    @close="modal = ''"
    title="宠物档案"
    width="min(480px,94vw)"
  >
    <div class="stack">
      <el-input placeholder="名字" v-model="form.name" /><el-input
        placeholder="品种"
        v-model="form.breed"
      />
      <div class="row">
        <el-radio-group v-model="form.kind"
          ><el-radio value="猫咪">猫咪</el-radio
          ><el-radio value="狗狗">狗狗</el-radio></el-radio-group
        ><el-radio-group v-model="form.sex"
          ><el-radio value="公">公</el-radio
          ><el-radio value="母">母</el-radio></el-radio-group
        >
      </div>
      <div>
        年龄 <el-input-number v-model="form.age" :min="0.1" :max="40" /> 岁
      </div>
      <label
        >宠物照片
        <input
          type="file"
          accept="image/*"
          @change="upload($event.target.files[0], (x) => (form.pic = x))"
      /></label>
      <el-checkbox-group v-model="form.traits"
        ><el-checkbox value="胆小">胆小</el-checkbox
        ><el-checkbox value="具有攻击性"
          >具有攻击性</el-checkbox
        ></el-checkbox-group
      >
      <el-input v-model="form.habit" placeholder="特殊习性" /><el-input
        v-model="form.med"
        placeholder="喂药要求"
      /><el-input v-model="form.allergy" placeholder="过敏备注" />
      <button class="primary" @click="savePet">保存档案</button
      ><button v-if="form.id" @click="removePet">移除档案</button>
    </div></el-dialog
  >
  <el-drawer
    v-if="modal === '订单详情'"
    :model-value="true"
    @close="modal = ''"
    title="订单详情"
    size="min(560px,100vw)"
    ><Detail
      :o="current"
      :focus-report="focusReport"
      :me="me"
      :role="role"
      @close="modal = ''"
      @verify="go('个人中心')"
  /></el-drawer>
</template>
