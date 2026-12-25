<script setup>
import { computed, ref, onMounted } from "vue";
import {
  Clock3,
  Camera,
  Check,
  X,
  NotebookText,
  ShieldCheck,
} from "lucide-vue-next";
import { checklist, readableTime } from "./experience";
const { data, expected, walk, focusReport } = defineProps({
  data: Object,
  expected: Array,
  walk: Boolean,
  focusReport: Boolean,
});

const root = ref(null);
onMounted(() => {
  if (focusReport)
    requestAnimationFrame(() => root.value?.scrollIntoView({ block: "start" }));
});
const score = computed(
  () => data.trustScore ?? data.credibilityScore ?? data.score,
);
const scored = computed(
  () =>
    score.value != null &&
    score.value !== "" &&
    Number.isFinite(Number(score.value)),
);
const times = computed(() =>
  [data.startTime ?? data.start, data.endTime ?? data.end]
    .filter((t) => t != null)
    .map(readableTime)
    .join(" — "),
);
const duration = computed(() => {
  if (data.duration != null) return data.duration;
  const start = data.startTime ?? data.start,
    end = data.endTime ?? data.end;
  if (start == null || end == null) return null;
  const elapsed = new Date(end) - new Date(start);
  return elapsed >= 0 ? Math.floor(elapsed / 60000) : null;
});
const photos = computed(
  () =>
    [data.pics, data.photoUrls, data.photos].find(
      (v) => Array.isArray(v) && v.length,
    ) || [],
);
const tasks = computed(() =>
  expected && Array.isArray(data.checks)
    ? expected.map((k) => [k, data.checks.includes(k)])
    : checklist(data.checklistJson ?? data.checks, walk),
);
const rules = computed(() =>
  Object.entries(data.rules ?? {}).filter(([, v]) => typeof v === "boolean"),
);
const info = computed(() =>
  [
    ["生成时间", readableTime(data.createdAt ?? data.createTime)],
    ["宠托师编号", data.sitterId],
    ["报告编号", data.reportId ?? (expected ? null : data.id)],
    ["订单编号", data.orderId ?? (expected ? data.id : null)],
    [
      "异常记录",
      Array.isArray(data.events)
        ? data.events.length
          ? data.events.length + " 次"
          : "无"
        : null,
    ],
    [
      "低分标记",
      data.lowScoreFlag == null
        ? null
        : Number(data.lowScoreFlag)
          ? "是"
          : "否",
    ],
  ].filter(([, v]) => v != null && v !== ""),
);
</script>
<template>
  <section class="visit" ref="root">
    <div class="visit-head">
      <div>
        <h3><NotebookText :size="19" />服务报告</h3>
        <p v-if="times">{{ times }}</p>
        <div class="counts">
          <span v-if="duration != null"
            ><Clock3 :size="15" />{{ duration }} 分钟</span
          >
          <span v-if="data.photoCount != null || photos.length"
            ><Camera :size="15" />{{
              data.photoCount ?? photos.length
            }}
            张照片</span
          >
        </div>
      </div>
      <div v-if="scored" class="score-block">
        <div class="gauge" :aria-label="'服务报告可信度 ' + score + ' 分'">
          <svg viewBox="0 0 100 100" aria-hidden="true">
            <circle cx="50" cy="50" r="45" />
            <circle
              class="sweep"
              cx="50"
              cy="50"
              r="45"
              pathLength="100"
              :style="{
                '--percent': Math.min(100, Math.max(0, Number(score))),
              }"
            />
          </svg>
          <b>{{ score }}</b>
        </div>
        <span>服务报告可信度</span>
      </div>
    </div>
    <div class="visit-body">
      <div v-if="rules.length">
        <h4><ShieldCheck :size="16" />评分依据</h4>
        <p v-for="[rule, ok] in rules" class="rule">
          <span>{{ rule }}</span><b :class="{ miss: !ok }">{{
            ok ? "已达标" : "未达标"
          }}</b>
        </p>
      </div>
      <div v-if="tasks.length">
        <h4>
          服务清单
          <span
            >{{ tasks.filter((t) => t[1]).length }} / {{ tasks.length }}</span
          >
        </h4>
        <div class="checks">
          <span v-for="[task, done] in tasks" :class="{ miss: !done }"
            ><component :is="done ? Check : X" :size="15" />{{ task
            }}<span v-if="!done">未勾选</span></span
          >
        </div>
      </div>
      <p v-else-if="data.checklistJson">暂无可展示的清单明细</p>
      <div v-if="photos.length" class="photos">
        <el-image
          v-for="(p, i) in photos"
          :src="p"
          :initial-index="i"
          :preview-src-list="photos"
          preview-teleported
          fit="cover"
          :alt="'服务照片 ' + (i + 1)"
        />
      </div>
      <div v-if="data.remark || data.note">
        <h4>服务备注</h4>
        <p>{{ data.remark || data.note }}</p>
      </div>
      <div v-if="info.length">
        <p class="rule" v-for="[k, v] in info">
          <span>{{ k }}</span>{{ v }}
        </p>
      </div>
      <p
        v-for="note in [data.objection, data.reply, data.audit].filter(Boolean)"
      >
        {{ note }}
      </p>
    </div>
  </section>
</template>
