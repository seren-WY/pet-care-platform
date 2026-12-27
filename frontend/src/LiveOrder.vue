<script setup>
import { petKind } from "./serviceView";
import VisitTimer from "./VisitTimer.vue";
import PhotoPicker from "./PhotoPicker.vue";
import OrderProgress from "./OrderProgress.vue";
import { confirmAction, confirmCancel } from "./confirmAction";
import VisitReport from "./VisitReport.vue";
import { readableTime } from "./experience";
import CredentialPanel from "./CredentialPanel.vue";
import OrderWait from "./OrderWait.vue";
import ServiceChecklist from "./ServiceChecklist.vue";
import { extra, serviceFiles } from "./extensions";
import {
  taskLabels,
  dateMillis,
  checkInWindow,
  recordBody,
  photoTotal,
  verifiedUser,
} from "./serviceView";
import { ref, computed, watch, onMounted, onBeforeUnmount } from "vue";
import { msg } from "./messages";
import { api, states } from "./api";
const { o, me, title, walk, refresh, focusReport } = defineProps([
  "o",
  "me",
  "title",
  "walk",
  "refresh",
  "focusReport",
]);
const emit = defineEmits(["stage", "expired", "verify"]);
const assignId = ref("");
const candidates = ref([]);
const now = ref(Date.now());
let offset = 0,
  clock;
const currentTime = () => Date.now() + offset;
function tick() {
  now.value = currentTime();
}
watch(
  () => o.serverTime,
  (serverTime) => {
    const timestamp = dateMillis(serverTime);
    offset = Number.isFinite(timestamp) ? timestamp - Date.now() : 0;
    tick();
  },
  { immediate: true },
);
const startWarning = computed(() => {
  const limit = checkInWindow(o.appointmentTime, now.value);
  if (!limit) return "";
  const boundary = readableTime(limit.boundary);
  return (
    (limit.early
      ? boundary + " 起签到可计分。"
      : "签到计分已于 " + boundary + " 结束。") +
    "现在签到，时间项得 0 分（满分 25 分）。"
  );
});
async function startVisit() {
  tick();
  if (
    startWarning.value &&
    !(await confirmAction(
      "确认现在开始服务？",
      startWarning.value,
      "仍然开始",
      "暂不开始",
    ))
  )
    return;
  if (!["ACCESS_ACTIVE", "HANDOVER_CHECKED"].includes(state.value)) return;
  submit(() => api.start(o.id, me.id), "服务已开始");
}
let deadlineTimer;
const dispatchOpen = computed(
  () =>
    o.acceptTimeout ||
    (o.acceptDeadline && new Date(o.acceptDeadline).getTime() <= now.value),
);
const qualified = computed(
  () => verifiedUser(me) && Number(me.auditStatus) === 1,
);
async function loadCandidates() {
  if (
    me.role === "ADMIN" &&
    state.value === "PENDING_ACCEPT" &&
    dispatchOpen.value
  )
    candidates.value = (await api.users(true)).filter(
      (c) => c.id != o.previousSitterId,
    );
}
const difference = computed(
  () => o.handover?.diffDescription || o.diffDescription || "",
);
const checkPhoto = computed(
  () => o.handover?.photoUrl || o.handoverPhotoUrl || o.photoUrl || "",
);
function assignOrder() {
  if (!extra.assign || me.role !== "ADMIN") return;
  if (!/^[1-9]\d*$/.test(assignId.value))
    return msg.warning("请输入有效的宠托师编号");
  submit(
    () => extra.assign({ orderId: o.id, sitterId: assignId.value }),
    "客服派单已提交",
  );
}
function acceptOrder() {
  if (!qualified.value || me.role !== "SITTER") return;
  submit(() => api.accept(o.id, me.id), "接单成功，请进行交接核验");
}
function confirmDifference() {
  if (!owner.value || !extra.confirmDifference || state.value !== "交接差异")
    return;
  submit(
    () =>
      extra.confirmDifference({ orderId: o.id, ownerId: me.id, confirm: true }),
    "已确认交接差异，等待宠托师开始服务",
  );
}
const owner = computed(
    () => me.role === "PET_OWNER" && (!o.ownerId || o.ownerId == me.id),
  ),
  sitter = computed(() => me.role === "SITTER" && o.sitterId == me.id);
const state = computed(() => o.state),
  busy = ref(false),
  uploading = ref(false),
  error = ref(""),
  waitForSync = ref(null),
  report = ref(null),
  reportMissing = ref(false),
  reason = ref(""),
  level = ref("L1"),
  desc = ref(""),
  remark = ref(""),
  review = ref({ attitudeScore: 5, completionScore: 5, content: "" });
const pair = { orderId: o.id, sitterId: me.id };
const check = ref({ checkResult: "SAME", diffDescription: "", photoUrl: "" });
const keys = computed(() => taskLabels(walk));
const record = ref({
  photoCount: o.photoCount,
  remark: o.remark || "",
});
const checks = ref(
  Object.fromEntries(Object.keys(keys.value).map((k) => [k, false])),
);
const photos = ref([]);
const originals = [];
const savedPhotos = ref(false);
const uploadingBatch = ref(false);
function removePhoto(i) {
  photos.value.splice(i, 1);
  originals.splice(i, 1);
  record.value.photoCount = photos.value.length;
  savedPhotos.value = false;
}
const finished = ref(null);
const countedPhotos = computed({
  get: () => photoTotal(photos.value, record.value.photoCount),
  set: (value) => {
    if (!photos.value.length) record.value.photoCount = value;
  },
});
const readImage = (file) =>
  new Promise((resolve, reject) => {
    if (!["image/jpeg", "image/webp", "image/png"].includes(file.type))
      return reject(Error("请选择 JPG、PNG 或 WebP 照片"));
    if (file.size > 6 * 1024 * 1024)
      return reject(Error("每张照片不得超过 6 MB"));
    const reader = new FileReader();
    reader.onload = () => {
      const image = new Image();
      image.onload = () => resolve(reader.result);
      image.onerror = () => reject(Error("无法读取这张照片，请选择有效图片"));
      image.src = reader.result;
    };
    reader.onerror = () => reject(Error("照片读取失败"));
    reader.readAsDataURL(file);
  });
async function addPhotos(event) {
  const files = Array.from(event.target.files || []);
  event.target.value = "";
  if (!files.length) return;
  if (
    originals.length + files.length > 12 ||
    [...originals, ...files].reduce((total, f) => total + f.size, 0) >
      11 * 1024 * 1024
  )
    return msg.warning("最多选择 12 张照片，总大小不能超过 11 MB");
  uploading.value = true;
  try {
    const batch = await Promise.all(files.map(readImage));
    photos.value.push(...batch);
    originals.push(...files);
    savedPhotos.value = false;
    record.value.photoCount = photos.value.length;
  } catch (e) {
    msg.error(e.message);
  } finally {
    uploading.value = false;
  }
}
async function addHandoverPhoto(event) {
  const file = event.target.files?.[0];
  event.target.value = "";
  if (!file) return;
  uploading.value = true;
  try {
    check.value.photoUrl = await readImage(file);
  } catch (e) {
    msg.error(e.message);
  } finally {
    uploading.value = false;
  }
}
const before = computed(() =>
  [
    "ACCEPTED",
    "PENDING_HANDOVER",
    "HANDOVER_CHECKED",
    "ACCESS_ACTIVE",
  ].includes(state.value),
);
async function execute(fn) {
  if (busy.value) return;
  error.value = "";
  busy.value = true;
  try {
    await fn();
  } catch (e) {
    if (e.status === 401 || Number(e.code) === 401) emit("expired");
    else error.value = e.message;
  } finally {
    busy.value = false;
  }
}
// 提交成功后若读取失败，只重试查询。
async function sync() {
  const { previous, message } = waitForSync.value;
  await refresh(o.id, previous);
  waitForSync.value = null;
  msg.success(message);
}
function submit(fn, message, previous = state.value) {
  if (waitForSync.value) return;
  execute(async () => {
    await fn();
    waitForSync.value = { previous, message };
    await sync();
  });
}
async function cancelBooking() {
  if (await confirmCancel(o.id)) submit(() => api.cancel(o.id), "预约已取消");
}
function handover() {
  if (uploading.value) return msg.warning("核验照片还在读取中");
  const url = check.value.photoUrl?.trim() || "";
  if (!url) return msg.warning("请先添加核验照片");
  const different = check.value.checkResult === "DIFFERENT";
  if (different && !check.value.diffDescription.trim())
    return msg.warning("请填写差异说明");
  const send = () =>
    api.check({
      ...pair,
      ...check.value,
      diffDescription: different ? check.value.diffDescription.trim() : "",
    });
  if (different)
    return submit(async () => {
      await send();
      emit("stage", o.id, "交接差异");
    }, "交接差异已提交，等待宠主确认");
  submit(send, "交接核验已提交");
}
function finish() {
  if (uploading.value) return msg.warning("照片仍在读取中");
  if (
    !finished.value &&
    state.value === "IN_SERVICE" &&
    photos.value.length === 0
  )
    return msg.warning("请至少添加 1 张服务照片");
  if (!finished.value && countedPhotos.value == null)
    return msg.warning("请核对照片数量");
  submit(
    async () => {
      const body =
        finished.value ||
        recordBody(o.id, me.id, record.value, checks.value, photos.value);
      if (state.value === "IN_SERVICE" && !finished.value) {
        if (extra.servicePhotos && !savedPhotos.value) {
          uploadingBatch.value = true;
          try {
            await extra.servicePhotos(serviceFiles(o.id, me.id, originals));
            savedPhotos.value = true;
          } finally {
            uploadingBatch.value = false;
          }
        }
        const receipt = await api.finish(body);
        if (receipt?.status === "FINISHED") {
          reportMissing.value = false;
          return;
        }
        finished.value = body;
        emit("stage", o.id, "REPORT_PENDING");
      }
      try {
        await api.generate(body);
        reportMissing.value = false;
        finished.value = null;
      } catch (e) {
        reportMissing.value = true;
        throw e;
      }
    },
    "服务报告已生成",
    "IN_SERVICE",
  );
}
function confirm(ok) {
  if (!ok && !remark.value.trim()) return msg.warning("请填写异议说明");
  submit(
    () =>
      api.confirm({
        orderId: o.id,
        confirm: ok,
        remark: remark.value || (ok ? "确认" : ""),
      }),
    ok ? "服务已确认，可以评价了" : "异议已提交，等待处理",
    ok ? state.value : null,
  );
}
function showReport() {
  execute(async () => {
    try {
      const result = await api.report(o.id);
      if (
        !result ||
        typeof result !== "object" ||
        !Object.keys(result).length
      ) {
        reportMissing.value = true;
        throw Error("服务报告尚未生成");
      }
      report.value = result;
      reportMissing.value = false;
    } catch (e) {
      if (
        (e.status === 404 || [404, 500].includes(Number(e.code))) &&
        /报告.*(不存在|未生成|未找到)/.test(e.message)
      )
        reportMissing.value = true;
      throw e;
    }
  });
}
onMounted(() => {
  if (sitter.value) {
    clock = setInterval(tick, 1000);
    document.addEventListener("visibilitychange", tick);
  }
  if (me.role === "ADMIN" && state.value === "PENDING_ACCEPT") {
    if (dispatchOpen.value) execute(loadCandidates);
    else if (o.acceptDeadline)
      deadlineTimer = setTimeout(
        () => {
          tick();
          execute(loadCandidates);
        },
        new Date(o.acceptDeadline) - now.value + 50,
      );
  }
  if (focusReport && owner.value && state.value === "REPORT_PENDING")
    showReport();
});
onBeforeUnmount(() => {
  clearTimeout(deadlineTimer);
  clearInterval(clock);
  document.removeEventListener("visibilitychange", tick);
});
</script>
<template>
  <div class="stack detail" v-loading="busy">
    <div class="row">
      <h3>{{ title }}</h3>
      <em :data-state="states[state] || state">{{ states[state] || state }}</em>
    </div>
    <OrderProgress :status="states[state] || state" />
    <section>
      #{{ o.id }}<template v-if="o.amount != null">　¥{{ o.amount }}</template>
      <p>
        {{ readableTime(o.appointmentTime) }} ·
        {{
          o.accessMethod === "PASSWORD"
            ? "临时密码"
            : o.accessMethod === "KEY"
              ? "实体钥匙"
              : o.accessMethod
        }}
      </p>
      <p v-if="o.pet">
        {{ petKind(o.pet) }}{{ o.pet.isTimid ? " · 胆小" : "" }}{{ o.pet.isAggressive ? " · 有攻击性" : "" }}
        <br />喂养要求 · {{ o.pet.medicationNote || "未填写" }}
        <br />备注 · {{ o.pet.allergyNote || "未填写" }}
      </p>
      <p v-if="o.health?.mentalState">
        精神 · {{ o.health.mentalState }}　外伤 · {{ o.health.skinWound
        }}<br />呕吐腹泻 · {{ o.health.vomitDiarrhea }}　用药 ·
        {{ o.health.medicationRecord }}
      </p>
      <p
        v-if="
          o.settleStatus != null && ['COMPLETED', 'EVALUATED'].includes(state)
        "
      >
        结算状态 · {{ o.settleStatus === 1 ? "已结算" : "待结算" }}
      </p>
      <p v-if="o.originalOrderId">由订单 #{{ o.originalOrderId }} 重新派发</p>
      <p v-if="o.replacementOrderId">
        已重新派单 · 新订单 #{{ o.replacementOrderId }}
      </p>
      <p v-if="o.trustScore != null">服务报告可信度 · {{ o.trustScore }}</p>
    </section>
    <section v-if="o.handover && state !== '交接差异'">
      <h3>交接核验</h3>
      <p>
        {{ difference ? "已确认差异 · " + difference : "健康状况与快照一致" }}
      </p>
      <el-image
        v-if="checkPhoto"
        style="height: 100px; width: 140px; border-radius: 12px"
        :src="checkPhoto"
        alt="核验照片"
        :preview-src-list="[checkPhoto]"
        preview-teleported
        fit="cover"
      />
    </section>
    <section v-if="me.role === 'ADMIN' && o.credentialViews?.length">
      <h3>入户凭证查看记录</h3>
      <p v-for="(v, i) in o.credentialViews" :key="i">
        {{ readableTime(v.viewedAt) }} · 宠托师 #{{ v.sitterId }}
      </p>
    </section>
    <section v-if="o.events?.length">
      <h3>异常与异议</h3>
      <p v-for="(event, i) in o.events" :key="i">
        {{ event.level }} · {{ event.description }} ·
        {{
          event.handleResult ||
          (event.status === "PROCESSING" ? "客服已介入" : "等待平台处理")
        }}
      </p>
    </section>
    <section v-if="o.applications?.length">
      <h3>取消与退单</h3>
      <p v-for="(a, i) in o.applications" :key="i">
        {{ a.applyRole === "PET_OWNER" ? "宠主取消" : "宠托师退单" }} ·
        {{ a.reason }} ·
        {{
          { PENDING: "等待审核", APPROVED: "通过", REJECTED: "驳回" }[a.status]
        }}
        {{ a.auditRemark }}
      </p>
    </section>
    <el-alert
      v-if="o.cancelPending"
      title="取消或退单正在审核，请等待审核结果"
      :closable="false"
      type="warning"
    />
    <button
      v-if="
        !waitForSync &&
        (state === '交接差异' ||
          state === '报告异议' ||
          state === 'L2_WAITING_CS' ||
          state === 'L3_SUSPENDED' ||
          state === 'L2_PROCESSING' ||
          state === 'L3_PROCESSING' ||
          o.cancelPending)
      "
      @click="execute(() => refresh(o.id, null))"
    >
      更新进度</button
    ><template v-if="waitForSync">
      <el-alert
        v-if="error"
        type="warning"
        title="操作已提交，订单进度暂未同步"
        :description="error + '。请刷新进度，无需重新提交。'"
        :closable="false"
      />
      <button v-if="error" class="primary" @click="execute(sync)">
        刷新订单进度
      </button>
    </template>
    <template v-else>
      <el-alert v-if="error" type="error" :title="error" :closable="false" />
      <template v-if="state === 'PENDING_ACCEPT'">
        <OrderWait :order="o" detail />
        <template v-if="me.role === 'ADMIN'">
          <template v-if="dispatchOpen">
            <el-select
              v-model="assignId"
              placeholder="选择已审核的宠托师"
              filterable
              no-data-text="暂时没有已审核的宠托师"
            >
              <el-option
                v-for="c in candidates"
                :value="c.id"
                :label="c.username + ' #' + c.id"
                :key="c.id"
              />
            </el-select>
            <button class="primary" :disabled="!assignId" @click="assignOrder">
              客服派单
            </button>
          </template>
        </template>
        <template v-if="me.role === 'SITTER' && !verifiedUser(me)">
          <p>完成实名并通过资质审核后即可接单。</p>
          <button class="primary" @click="emit('verify')">前往实名认证</button>
        </template>
        <p v-else-if="me.role === 'SITTER' && !qualified">
          {{
            me.auditStatus === 2
              ? "资质审核未通过，请联系平台。"
              : "资质待审核，通过后即可接单。"
          }}
        </p>
        <button
          v-else-if="me.role === 'SITTER'"
          class="primary"
          @click="acceptOrder"
        >
          确认接单
        </button>
        <button v-if="owner" @click="cancelBooking">取消预约</button></template
      >
      <section v-if="state === '交接差异'">
        <h3>交接情况有变化</h3>
        <p>{{ difference || "暂未收到详细说明，请联系宠托师核实。" }}</p>
        <el-image
          v-if="checkPhoto"
          class="handover-preview"
          style="height: 142px; border-radius: 12px"
          alt="交接核验照片"
          aria-label="交接核验照片"
          :src="checkPhoto"
          :preview-src-list="[checkPhoto]"
          preview-teleported
          fit="cover"
        />
        <template v-if="owner">
          <button
            v-if="extra.confirmDifference && difference && !o.cancelPending"
            class="primary"
            @click="confirmDifference"
          >
            确认差异，允许继续服务
          </button>
          <p v-else class="photo-note">
            请联系平台确认交接差异。确认前，服务将保持暂停。
          </p>
        </template>
      </section>
      <CredentialPanel
        :now="now"
        :before-start="before"
        :status="o.credentialStatus"
        :from="o.credentialFrom"
        :until="o.credentialUntil"
        v-if="
          extra.credential &&
          !o.cancelPending &&
          sitter &&
          verifiedUser(me) &&
          o.accessMethod === 'PASSWORD' &&
          [
            'HANDOVER_CHECKED',
            'ACCESS_ACTIVE',
            'IN_SERVICE',
            'REPORT_PENDING',
            'COMPLETED',
            'EVALUATED',
            '报告异议',
          ].includes(state)
        "
        :id="o.id"
        @expired="emit('expired')"
      />
      <template v-if="sitter && before && !o.cancelPending">
        <template v-if="['ACCEPTED', 'PENDING_HANDOVER'].includes(state)">
          <h3>交接核验</h3>
          <p class="photo-note">
            {{
              o.health?.mentalState
                ? "请逐项核验宠物健康状况。"
                : "订单未返回健康快照，请先联系宠主核实宠物情况。"
            }}若有差异，请暂停服务。
          </p>
          <el-radio-group v-model="check.checkResult"
            ><el-radio value="SAME">一致</el-radio
            ><el-radio value="DIFFERENT">存在差异</el-radio></el-radio-group
          >

          <el-input
            v-if="check.checkResult !== 'SAME' && extra.confirmDifference"
            maxlength="500"
            v-model="check.diffDescription"
            placeholder="差异说明"
          />
          <PhotoPicker
            :count="check.photoUrl ? 1 : 0"
            :reading="uploading"
            :disabled="busy"
            @pick="addHandoverPhoto"
          />
          <el-image
            v-if="check.photoUrl"
            :src="check.photoUrl"
            fit="cover"
            style="width: 120px; height: 90px"
            :preview-src-list="[check.photoUrl]"
            preview-teleported
          />
          <button
            v-if="check.photoUrl.startsWith('data:')"
            @click="check.photoUrl = ''"
          >
            移除核验照片
          </button>

          <button
            class="primary"
            :disabled="
              uploading ||
              (check.checkResult === 'DIFFERENT' &&
                !check.diffDescription.trim()) ||
              o.cancelPending
            "
            @click="handover"
          >
            提交核验
          </button></template
        >
        <template v-else>
          <p class="window-warning" v-if="startWarning" role="status">
            {{ startWarning }}
          </p>
          <button class="primary" :disabled="busy" @click="startVisit">
            开始服务
          </button>
        </template>
      </template>
      <template
        v-if="
          [
            'REPORT_PENDING',
            'COMPLETED',
            'EVALUATED',
            'REPORT_CONFIRMED',
            '报告异议',
          ].includes(state)
        "
      >
        <button v-if="!report" class="primary" @click="showReport">
          查看服务报告
        </button>
        <VisitReport
          v-if="report"
          :data="report"
          :walk="walk"
          :focus-report="focusReport"
        />
        <template v-if="owner && state === 'REPORT_PENDING' && report"
          ><el-input
            maxlength="500"
            v-model="remark"
            placeholder="确认备注或异议说明"
          />
          <div class="row">
            <button @click="confirm(false)">提出异议</button
            ><button class="primary" @click="confirm(true)">
              确认服务完成
            </button>
          </div></template
        >
      </template>
      <template
        v-if="
          sitter &&
          (state === 'IN_SERVICE' ||
            (state === 'REPORT_PENDING' && reportMissing && !report))
        "
      >
        <h3>{{ state === "IN_SERVICE" ? "服务执行" : "重新生成报告" }}</h3>
        <p v-if="state === 'REPORT_PENDING'">
          {{
            finished
              ? "服务已结束，可用原记录重试生成报告。"
              : "请按本次服务的实际记录填写。"
          }}
        </p>
        <template v-if="!finished">
          <ServiceChecklist
            :standard="3"
            :items="Object.values(keys)"
            :done="
              Object.keys(keys)
                .filter((k) => checks[k])
                .map((k) => keys[k])
            "
            :photos="countedPhotos || 0"
            :reading="uploading" />
          <VisitTimer
            v-if="state === 'IN_SERVICE'"
            :seconds="o.activeSeconds" />
          <PhotoPicker
            multiple
            :count="photos.length"
            :reading="uploading"
            :disabled="busy"
            @pick="addPhotos" />
          <div v-if="photos.length" class="photo-edit">
            <figure v-for="(p, i) in photos" :key="i">
              <el-image
                :src="p"
                fit="cover"
                :preview-src-list="photos"
                :initial-index="i"
                preview-teleported
                :alt="'照片 ' + (i + 1)"
              />
              <button
                type="button"
                :aria-label="'移除照片 ' + (i + 1)"
                @click="removePhoto(i)"
                :disabled="busy || uploading"
              >
                ×
              </button>
            </figure>
          </div>
          <p v-if="uploading" role="status">正在读取照片…</p>
          <p
            v-else-if="state === 'IN_SERVICE' && extra.servicePhotos"
            class="photo-note"
            role="status"
          >
            {{
              uploadingBatch
                ? "正在上传服务照片…"
                : savedPhotos
                  ? "照片已上传"
                  : "结束服务时将上传所选照片。"
            }}
          </p>
          <p v-else class="photo-note">服务照片随订单保存。</p>
          <label v-if="state === 'REPORT_PENDING' && !photos.length"
            >原服务照片数量
            <el-input-number
              v-model="countedPhotos"
              :disabled="uploading"
              :min="0"
              :precision="0"
          /></label>
          <div>
            <el-checkbox v-for="(v, k) in keys" v-model="checks[k]" :key="k">{{
              v
            }}</el-checkbox>
          </div>
          <el-input
            type="textarea"
            maxlength="500"
            v-model="record.remark"
            placeholder="服务备注"
        /></template>
        <button
          class="primary"
          :disabled="uploading || busy || o.cancelPending"
          @click="finish"
        >
          {{ state === "IN_SERVICE" ? "结束服务并生成报告" : "重新生成报告" }}
        </button>
        <template v-if="state === 'IN_SERVICE'">
          <h3 class="incident-label">上报异常</h3>
          <el-radio-group v-model="level"
            ><el-radio v-for="n in [1, 2, 3]" :value="'L' + n"
              >L{{ n }} {{ ["轻微", "中等", "严重"][n - 1] }}</el-radio
            ></el-radio-group
          >
          <el-input
            maxlength="500"
            v-model="desc"
            placeholder="异常描述"
          /><button
            @click="
              desc.trim()
                ? submit(
                    async () => {
                      await api.incident({ ...pair, level, description: desc });
                      desc = '';
                    },
                    '异常已上报',
                    null,
                  )
                : msg.warning('请描述异常')
            "
          >
            提交异常
          </button>
        </template></template
      >
      <template
        v-if="
          (owner || sitter) &&
          !o.cancelPending &&
          [
            'ACCEPTED',
            'PENDING_HANDOVER',
            '交接差异',
            'ACCESS_ACTIVE',
            'IN_SERVICE',
            'L2_WAITING_CS',
            'L3_SUSPENDED',
            'L2_PROCESSING',
            'L3_PROCESSING',
          ].includes(state)
        "
      >
        <el-input
          maxlength="500"
          v-model="reason"
          placeholder="取消或退单原因"
        />
        <button
          @click="
            reason.trim()
              ? submit(
                  async () => {
                    await api.apply({
                      orderId: o.id,
                      applyUserId: me.id,
                      applyRole: me.role,
                      reason,
                    });
                    reason = '';
                  },
                  owner ? '取消申请已提交' : '退单申请已提交',
                  null,
                )
              : msg.warning('请填写原因')
          "
        >
          {{ owner ? "申请取消" : "申请退单" }}
        </button>
      </template>
      <template v-if="owner && state === 'COMPLETED'">
        服务态度<el-rate v-model="review.attitudeScore" />任务完成度<el-rate
          v-model="review.completionScore"
        />
        <el-input
          maxlength="500"
          v-model="review.content"
          placeholder="写下服务体验"
        />
        <button
          class="primary"
          @click="
            review.content.trim() && o.sitterId
              ? submit(
                  () =>
                    api.evaluate({
                      orderId: o.id,
                      ownerId: me.id,
                      sitterId: o.sitterId,
                      ...review,
                    }),
                  '评价已提交，感谢你的反馈',
                )
              : msg.warning('请检查宠托师编号和评价内容')
          "
        >
          提交评价
        </button></template
      >
    </template>
  </div>
</template>
