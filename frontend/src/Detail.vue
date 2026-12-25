<script setup>
import PhotoPicker from "./PhotoPicker.vue";
import { credentialView } from "./serviceView";
import OrderProgress from "./OrderProgress.vue";
import { confirmCancel } from "./confirmAction";
import VisitReport from "./VisitReport.vue";
import { ref, computed, watch } from "vue";
import ServiceChecklist from "./ServiceChecklist.vue";
import OrderWait from "./OrderWait.vue";
import { ElMessageBox } from "element-plus";
import { msg } from "./messages";
import {
  db,
  notify,
  tasks,
  minute,
  now,
  fmt,
  upload,
  report,
  health,
} from "./store";
const { o, me, role, focusReport } = defineProps([
  "o",
  "me",
  "role",
  "focusReport",
]);
const close = defineEmits(["close", "verify"]);
const owner = role === 0,
  admin = role === 2;
const sitter = computed(() => role === 1 && o.sitter === me.id);
const event = computed(() => o.events.at(-1));
const active = computed(() =>
  ["已接单", "待交接核验", "交接差异", "已核验", "凭证生效", "服务中"].includes(
    o.status,
  ),
);
const credential = computed(() => credentialView(o, now.value));
const revealed = ref(false),
  level = ref(1),
  text = ref(""),
  review = ref({ a: 5, b: 5, text: "" }),
  assign = ref();
const uploading = ref(0);
watch(
  () => credential.value?.valid,
  (valid) => {
    if (!valid) revealed.value = false;
  },
);
async function addPhotos(event, kind) {
  const files = Array.from(event.target.files);
  event.target.value = "";
  for (const file of files) {
    uploading.value++;
    try {
      await upload(file, (x) => {
        if (kind === "handover" && o.status === "待交接核验") o.handover = x;
        if (kind === "service" && o.status === "服务中") o.pics.push(x);
      });
    } finally {
      uploading.value--;
    }
  }
}
function move(s) {
  o.status = s;
  const text = s === "凭证生效" ? "交接核验完成" : s;
  notify(o, o.pet.name + " · " + text);
  if (!["凭证生效", "已核验"].includes(s)) msg.success(text);
}
async function cancelBooking() {
  if ((await confirmCancel(o.id)) && o.status === "待接单") move("已取消");
}
function accept(id) {
  if (o.status !== "待接单") return;
  if (
    !db.users.some(
      (x) => x.id === id && x.role === "宠托师" && x.status === "已认证",
    )
  )
    return msg.warning("请先选择已认证宠托师");
  o.sitter = id;
  move("已接单");
}
function reveal() {
  if (revealed.value || !sitter.value || !credential.value?.valid) return;
  revealed.value = true;
  o.logs.push({ uid: me.id, at: Date.now() });
}
function check() {
  if (!o.handover) return msg.warning("请上传核验照片");
  if (o.diff?.trim()) {
    move("交接差异");
    return;
  }
  approveCheck();
}
function approveCheck() {
  if (owner && o.status !== "交接差异") return;
  move(o.entry === "临时密码" ? "凭证生效" : "已核验");
  msg.success(
    owner
      ? "差异已确认，等待宠托师开始服务"
      : credential.value?.valid
        ? "核验完成，凭证已生效"
        : "核验完成，可以开始服务",
  );
}
function begin() {
  if (!sitter.value || !["已核验", "凭证生效"].includes(o.status)) return;
  o.start = Date.now();
  move("服务中");
}
function incident() {
  if (!text.value.trim()) return msg.warning("请描述异常情况");
  const n = level.value;
  o.events.push({ at: Date.now(), text: text.value, level: n });
  if (n > 1) {
    o.status = n === 2 ? "待客服介入" : "紧急挂起";
    notify(o, "L" + n + " · " + text.value, n === 2 ? [3] : [3, o.owner]);
  }
  text.value = "";
  msg.success("异常已记录");
}
async function reason(fn) {
  try {
    const r = await ElMessageBox.prompt("请填写具体说明", "操作确认", {
      inputPattern: /\S/,
      inputErrorMessage: "请填写说明",
    });
    fn(r.value);
  } catch {}
}
function requeue() {
  o.history ??= [];
  o.history.push({
    sitter: o.sitter,
    handover: o.handover,
    pics: o.pics,
    note: o.note,
    start: o.start,
  });
  Object.assign(o, {
    code: String(Math.floor(100000 + Math.random() * 900000)),
    sitter: null,
    pendingSince: Date.now(),
    handover: null,
    start: null,
    diff: "",
    pics: [],
    checks: [],
    note: "",
  });
  move("待接单");
}
function resolve(action) {
  reason((r) => {
    event.value.result = action + " · " + r;
    action === "重新派单" ? requeue() : move(action);
  });
}
function decide(pass) {
  const r = o.request;
  o.decisions ??= [];
  o.decisions.push(r + " · " + (pass ? "通过" : "驳回"));
  o.request = null;
  notify(o, o.decisions.at(-1));
  if (pass) r.startsWith("退单") ? requeue() : move("已取消");
}
</script>
<template>
  <div class="stack detail">
    <div class="row">
      <h2>{{ o.pet.name }} · {{ o.service.name }}</h2>
      <em :data-state="o.status">{{
        o.status === "凭证生效" ? "已核验" : o.status
      }}</em>
    </div>
    <div>
      #{{ o.id }}　¥{{ o.service.price }} ·
      {{ o.confirmed ? "已结算" : "未结算" }}
    </div>
    <OrderProgress :status="o.status" :pending="!!o.request" />
    <section>
      <b>{{ fmt(o.time) }} — {{ fmt(o.time + 60 * minute) }}</b>
      <p>武汉市 {{ o.area }} {{ admin || owner || sitter ? o.address : "" }}</p>
      <p>
        {{ o.pet.breed }} · {{ o.pet.age }} 岁 · {{ o.pet.sex }}　{{
          o.pet.traits.join("、")
        }}
      </p>
      {{ o.pet.habit }} {{ o.memo }}
      <template v-if="admin || owner || sitter"
        ><p>
          喂药 · {{ o.pet.med || "无" }}　过敏 · {{ o.pet.allergy || "无" }}
        </p>
        <div v-if="o.sitter">
          宠托师 · {{ db.users.find((u) => u.id === o.sitter)?.name }}　{{
            db.users.find((u) => u.id === o.sitter)?.tags.join(" / ")
          }}
        </div></template
      >
    </section>
    <template v-if="o.status === '待接单'">
      <OrderWait :order="o" detail demo />
      <button
        v-if="role === 1 && me.status !== '已认证'"
        class="primary"
        @click="close('verify')"
      >
        前往实名认证
      </button>
      <button class="primary" v-else-if="role === 1" @click="accept(me.id)">
        确认接单
      </button>
      <button v-if="owner" @click="cancelBooking">取消预约</button>
      <template v-if="admin"
        ><el-select v-model="assign" placeholder="选择认证宠托师"
          ><el-option
            v-for="u in db.users.filter(
              (u) => u.role === '宠托师' && u.status === '已认证',
            )"
            :label="u.name"
            :value="u.id" /></el-select
        ><button class="primary" :disabled="!assign" @click="accept(assign)">
          客服派单
        </button></template
      ></template
    >
    <template v-if="admin || owner || sitter">
      <section>
        <h3>宠物当前健康状况 · {{ o.entry }}</h3>
        <p v-for="(h, i) in health">{{ h }}　{{ o.health[i] }}</p>
        <el-image
          v-if="o.handover"
          class="handover-preview"
          alt="交接核验照片"
          fit="cover"
          preview-teleported
          :src="o.handover"
          :preview-src-list="[o.handover]"
        />
        <p v-if="o.diff">交接差异 · {{ o.diff }}</p>
        <template v-if="credential">
          <div class="entry-window">
            <b>{{ credential.label }}</b>
            <span
              >{{ fmt(credential.from) }} 至 {{ fmt(credential.to)
              }}{{ o.end ? "" : "（预计）" }}</span
            >
          </div>
          <button
            v-if="sitter && credential.valid"
            @click="revealed ? (revealed = false) : reveal()"
          >
            {{ revealed ? o.code + " · 隐藏密码" : "查看模拟密码" }}
          </button>
          <p v-if="admin" v-for="l in o.logs">
            用户 {{ l.uid }} 于 {{ fmt(l.at) }} 查看凭证
          </p></template
        >
      </section>
      <p v-for="d in o.decisions">{{ d }}</p>
      <template v-if="o.request"
        ><b>等待审核 · {{ o.request }}</b>
        <div v-if="admin" class="row">
          <button @click="decide(true)">通过申请</button
          ><button @click="decide(false)">驳回申请</button>
        </div></template
      >
      <template v-else>
        <button
          class="primary"
          v-if="sitter && o.status === '已接单'"
          @click="move('待交接核验')"
        >
          前往交接核验
        </button>
        <button
          class="primary"
          v-if="sitter && ['凭证生效', '已核验'].includes(o.status)"
          @click="begin"
        >
          开始服务
        </button>
        <template v-if="sitter && o.status === '待交接核验'">
          <PhotoPicker
            :count="o.handover ? 1 : 0"
            :reading="uploading > 0"
            @pick="addPhotos($event, 'handover')"
          />
          <el-input
            v-model="o.diff"
            placeholder="与预约时的健康状况有差异请说明，提交后等待宠主确认"
          />
          <button class="primary" :disabled="uploading > 0" @click="check">
            {{ uploading ? "正在处理照片…" : "提交核验" }}
          </button></template
        >
        <button
          class="primary"
          v-if="owner && o.status === '交接差异'"
          @click="approveCheck"
        >
          确认差异，允许继续服务
        </button>
        <template v-if="sitter && o.status === '服务中'">
          <h3>
            执行服务 · 已进行
            {{ Math.max(0, Math.floor((now - o.start) / minute)) }} 分钟
          </h3>
          <ServiceChecklist
            :items="tasks(o.type)"
            :done="o.checks"
            :photos="o.pics.length"
            :reading="!!uploading"
          />
          <el-checkbox-group v-model="o.checks"
            ><el-checkbox v-for="k in tasks(o.type)" :value="k">{{
              k
            }}</el-checkbox></el-checkbox-group
          >
          <PhotoPicker
            multiple
            :count="o.pics.length"
            :reading="uploading > 0"
            @pick="addPhotos($event, 'service')"
          />
          <div v-if="o.pics.length" class="photo-edit">
            <figure v-for="(p, i) in o.pics">
              <el-image
                :src="p"
                fit="cover"
                :preview-src-list="o.pics"
                :initial-index="i"
                preview-teleported
                :alt="'照片 ' + (i + 1)"
              />
              <button
                :aria-label="'移除照片 ' + (i + 1)"
                @click="o.pics.splice(i, 1)"
              >
                ×
              </button>
            </figure>
          </div>
          <p role="status" v-if="uploading">正在处理照片…</p>
          <el-input type="textarea" v-model="o.note" placeholder="服务备注" />
          <button
            class="primary"
            :disabled="uploading > 0"
            @click="
              o.pics.length ? report(o) : msg.warning('至少上传一张服务照片')
            "
          >
            结束服务并生成报告
          </button>
          <h3 class="incident-label">异常上报</h3>
          <el-radio-group v-model="level"
            ><el-radio v-for="(k, i) in ['轻微', '中等', '严重']" :value="i + 1"
              >L{{ i + 1 }} {{ k }}</el-radio
            ></el-radio-group
          >
          <el-input v-model="text" placeholder="现场情况与已采取措施" /><button
            @click="incident"
          >
            上报异常
          </button>
        </template>
        <button
          v-if="active && !admin"
          @click="
            reason((r) => {
              o.request = (owner ? '取消' : '退单') + ' · ' + r;
              notify(o, o.request, [3]);
            })
          "
        >
          {{ owner ? "申请取消" : "申请退单" }}
        </button>
      </template>
      <section
        v-for="e in o.events"
        class="incident-item"
        :class="{ warning: e.level >= 2 && !e.result }"
      >
        <b
          >{{
            admin
              ? "L" + e.level
              : ["", "轻微异常", "中等异常", "严重异常"][e.level]
          }}
          {{ e.escalated ? "超时升级" : "" }} · {{ fmt(e.at) }}</b
        >
        {{ e.text }}
        <p>
          {{
            e.result ||
            (e.response
              ? "客服已介入"
              : e.level === 2
                ? admin
                  ? "请在 30 分钟内介入"
                  : "等待客服介入"
                : "")
          }}
        </p>
      </section>
      <template
        v-if="
          admin &&
          ['待客服介入', '紧急挂起', '客服处理中', '紧急处理中'].includes(
            o.status,
          )
        "
      >
        <button
          v-if="!event.response"
          @click="
            event.response = Date.now();
            move(o.status === '紧急挂起' ? '紧急处理中' : '客服处理中');
          "
        >
          立即介入
        </button>
        <div v-else class="row">
          <button
            @click="resolve(o.status === '紧急处理中' ? '重新派单' : '服务中')"
          >
            {{
              o.status === "紧急处理中" ? "重新派单" : "恢复服务"
            }}</button><button @click="resolve('已关闭')">关闭订单</button>
        </div></template
      >
      <template v-if="o.end">
        <VisitReport
          :data="o"
          :focus-report="focusReport"
          :expected="tasks(o.type)"
        />
        <button
          v-if="admin && o.score < 80"
          @click="reason((r) => (o.audit = '抽查意见 · ' + r))"
        >
          记录抽查意见
        </button>
        <template v-if="owner && o.status === '报告待确认'"
          ><button
            class="primary"
            @click="
              o.confirmed = Date.now();
              move('已完成');
            "
          >
            确认服务完成</button
          ><button
            @click="
              reason((r) => {
                o.objection = '异议 · ' + r;
                move('报告异议');
                notify(o, r, [3]);
              })
            "
          >
            提出异议
          </button></template
        >
        <button
          v-if="admin && o.status === '报告异议'"
          @click="
            reason((r) => {
              o.reply = '客服回复 · ' + r;
              move('报告待确认');
            })
          "
        >
          回复异议
        </button>
        <template v-if="owner && o.status === '已完成'"
          >服务态度<el-rate v-model="review.a" />任务完成度<el-rate
            v-model="review.b"
          /><el-input v-model="review.text" placeholder="写下服务体验" /><button
            class="primary"
            @click="
              review.text.trim()
                ? ((o.review = review), move('已评价'))
                : msg.warning('请填写评价')
            "
          >
            提交评价
          </button></template
        >
        <p v-if="o.review">
          服务态度 {{ o.review.a }} 星 · 任务完成度 {{ o.review.b }} 星<br />{{
            o.review.text
          }}
        </p>
      </template></template
    >
  </div>
</template>
