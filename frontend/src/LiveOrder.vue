<script setup>
import PhotoPicker from "./PhotoPicker.vue";
import OrderProgress from "./OrderProgress.vue";
import { confirmCancel } from "./confirmAction";
import VisitReport from "./VisitReport.vue";
import { readableTime } from "./experience";
import CredentialPanel from "./CredentialPanel.vue";
import OrderWait from "./OrderWait.vue";
import ServiceChecklist from "./ServiceChecklist.vue";
import { extra, serviceFiles } from "./extensions";
import {
  taskLabels,
  recordBody,
  photoTotal,
  verifiedUser,
} from "./serviceView";
import { ref, computed, onMounted } from "vue";
import { msg } from "./messages";
import { api, states, order } from "./api";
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
  if (!verifiedUser(me) || me.role !== "SITTER") return;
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
  duration: o.duration,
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
    if (!file.type.startsWith("image/")) return reject(Error("请选择图片文件"));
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
// A successful POST must never be retried just because the subsequent GET failed.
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
  if (!/^data:image\//i.test(url)) {
    try {
      const userUrl = new URL(url);
      if (!["https:", "http:"].includes(userUrl.protocol)) throw Error();
    } catch {
      return msg.warning("请填写有效的核验照片链接");
    }
  }
  const different = check.value.checkResult === "DIFFERENT";
  if (different && !extra.confirmDifference)
    return msg.warning("交接存在差异，请暂停服务并联系宠主和平台");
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
  execute(async () => {
    const result = order(await send()).state;
    emit("stage", o.id, result || "ACCESS_ACTIVE");
    msg.success("交接核验已提交");
  });
}
function finish() {
  if (uploading.value) return msg.warning("照片仍在读取中");
  if (
    !finished.value &&
    state.value === "IN_SERVICE" &&
    photos.value.length === 0
  )
    return msg.warning("请至少添加 1 张服务照片");
  if (
    !finished.value &&
    (!Number.isInteger(record.value.duration) || record.value.duration < 1)
  )
    return msg.warning("请填写实际服务时长");
  if (
    !finished.value &&
    (record.value.duration == null || countedPhotos.value == null)
  )
    return msg.warning("请输入实际时长和照片数量");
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
        await api.finish(body);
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
  if (focusReport && owner.value && state.value === "REPORT_PENDING")
    showReport();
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
      #{{ o.id }}　¥{{ o.amount }}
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
        {{ o.pet.isTimid ? "胆小 " : ""
        }}{{ o.pet.isAggressive ? "有攻击性 " : "" }} 喂药 ·
        {{ o.pet.medicationNote }}　过敏 · {{ o.pet.allergyNote }}
      </p>
      <p v-if="o.health?.mentalState">
        精神 · {{ o.health.mentalState }}　外伤 · {{ o.health.skinWound
        }}<br />呕吐腹泻 · {{ o.health.vomitDiarrhea }}　用药 ·
        {{ o.health.medicationRecord }}
      </p>
      <p v-if="o.trustScore != null">服务报告可信度 · {{ o.trustScore }}</p>
    </section>
    <template v-if="waitForSync">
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
          <template v-if="extra.assign">
            <label
              >认证宠托师编号<el-input
                v-model.trim="assignId"
                inputmode="numeric"
                placeholder="输入宠托师编号"
            /></label>
            <button class="primary" @click="assignOrder">客服派单</button>
          </template>
          <p v-else class="photo-note">
            当前平台尚未接入客服派单，请关注接单进度。
          </p>
        </template>
        <template v-if="me.role === 'SITTER' && !verifiedUser(me)">
          <p>完成实名认证后即可接单。</p>
          <button class="primary" @click="emit('verify')">前往实名认证</button>
        </template>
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
          :src="checkPhoto"
          :preview-src-list="[checkPhoto]"
          preview-teleported
          fit="cover"
        />
        <template v-if="owner">
          <button
            v-if="extra.confirmDifference && difference"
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
        v-if="
          extra.credential &&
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
      <template v-if="sitter && before">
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
          <el-alert
            v-if="check.checkResult === 'DIFFERENT' && !extra.confirmDifference"
            type="warning"
            :closable="false"
            title="暂不支持在线确认差异，请暂停服务并联系宠主和平台。"
          />
          <el-input
            v-if="check.checkResult !== 'SAME' && extra.confirmDifference"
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
          <el-input
            v-else
            v-model.trim="check.photoUrl"
            placeholder="或填写核验照片链接"
          />
          <button
            class="primary"
            :disabled="
              uploading ||
              (check.checkResult === 'DIFFERENT' && !extra.confirmDifference)
            "
            @click="handover"
          >
            提交核验
          </button></template
        >
        <button
          v-else
          class="primary"
          @click="submit(() => api.start(o.id, me.id), '服务已开始')"
        >
          开始服务
        </button>
      </template>
      <template
        v-if="
          [
            'REPORT_PENDING',
            'COMPLETED',
            'EVALUATED',
            'REPORT_CONFIRMED',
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
          ><el-input v-model="remark" placeholder="确认备注或异议说明" />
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
          <label
            >服务时长（分钟）
            <el-input-number v-model="record.duration" :min="1" :precision="0"
          /></label>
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
          <p v-else class="photo-note">
            所选照片仅在本页预览，提交时记录照片数量。
          </p>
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
            v-model="record.remark"
            placeholder="服务备注"
        /></template>
        <button class="primary" :disabled="uploading || busy" @click="finish">
          {{ state === "IN_SERVICE" ? "结束服务并生成报告" : "重新生成报告" }}
        </button>
        <template v-if="state === 'IN_SERVICE'">
          <h3 class="incident-label">上报异常</h3>
          <el-radio-group v-model="level"
            ><el-radio v-for="n in [1, 2, 3]" :value="'L' + n"
              >L{{ n }} {{ ["轻微", "中等", "严重"][n - 1] }}</el-radio
            ></el-radio-group
          >
          <el-input v-model="desc" placeholder="异常描述" /><button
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
          ['ACCEPTED', 'L2_WAITING_CS', 'L3_SUSPENDED'].includes(state)
        "
      >
        <el-input v-model="reason" placeholder="取消或退单原因" />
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
        <el-input v-model="review.content" placeholder="写下服务体验" />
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
