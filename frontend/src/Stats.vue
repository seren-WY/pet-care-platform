<script setup>
import { ref, onMounted, onBeforeUnmount } from "vue";
import * as echarts from "./charts";
import { states, distributions, trend, normalizeState } from "./api";
import { chartTheme, ringLabels } from "./chartTheme";
const { data = {} } = defineProps(["data"]);
const labels = {
  totalOrders: "订单总数",
  orderCount: "订单总数",
  totalOrderCount: "订单总数",
  completedOrders: "已完成",
  avgScore: "平均可信度",
  lowScoreCount: "低分订单",
  lowScoreOrders: "低分订单",
  l2Exceptions: "L2 异常",
  l3Exceptions: "L3 异常",
  exceptionCount: "异常次数",
  avgL3ResponseTime: "L3 平均首次响应（分钟）",
  avgAttitude: "服务态度均分",
  avgCompletion: "任务完成度均分",
  avgConfirmTime: "平均确认时长（分钟）",
};
const values = Object.keys(labels)
  .filter((k) => Object.hasOwn(data, k))
  .map((k) => [k, data[k]]);
const graphType = trend(data).length === 1 ? "bar" : "line";
const charts = [],
  containers = new Map(),
  trendEl = ref(null),
  groups = distributions(data)
    .map(([name, rows]) => [name, rows.filter(([, qty]) => Number(qty) > 0)])
    .filter(([, rows]) => rows.length),
  trendData = trend(data);
function resize() {
  charts.forEach((c) => c.resize());
}
onMounted(() => {
  groups.forEach(([title, rows]) => {
    const c = echarts.init(containers.get(title));
    charts.push(c);
    c.setOption({
      tooltip: { trigger: "item", formatter: "{b} · {c}（{d}%）" },
      legend: { bottom: 0 },
      ...chartTheme(),
      series: [
        {
          type: "pie",
          ...ringLabels(),
          itemStyle: {
            borderRadius: 5,
            borderWidth: 3,
            borderColor: "#fffefa",
          },
          radius: ["36%", "64%"],
          center: ["50%", "44%"],
          data: rows.map(([k, value]) => ({
            name: states[normalizeState(k)] || normalizeState(k) || k,
            value,
          })),
        },
      ],
    });
  });
  if (trendData.length) {
    const c = echarts.init(trendEl.value);
    charts.push(c);
    c.setOption({
      tooltip: { trigger: "axis" },
      legend: { top: 0 },
      grid: { left: 42, right: 16, bottom: 30, top: 46 },
      ...chartTheme(),
      xAxis: {
        type: "category",
        data: trendData.map(([date]) =>
          String(date)
            .replace(/^\d{4}[-/]/, "")
            .slice(0, 11),
        ),
      },
      yAxis: { type: "value", minInterval: 1 },
      series: [
        {
          name: "订单数",
          type: graphType,
          barMaxWidth: 60,
          smooth: true,
          areaStyle: {},
          data: trendData.map(([, count]) => count),
        },
        ...(data.dailyLow
          ? [
              {
                name: "低分订单",
                type: graphType,
                barMaxWidth: 60,
                smooth: true,
                data: trendData.map(([date]) => data.dailyLow[date] ?? 0),
              },
            ]
          : []),
      ],
    });
  }
  window.addEventListener("resize", resize);
});
onBeforeUnmount(() => {
  window.removeEventListener("resize", resize);
  charts.forEach((c) => c.dispose());
});
</script>
<template>
  <div class="metrics" :class="{ full: values.length === 10 }">
    <div class="panel metric" v-for="[k, v] in values">
      <p>{{ labels[k] || k }}</p>
      <h2>{{ v ?? "—" }}</h2>
    </div>
  </div>
  <div class="charts summary">
    <div class="panel chart" v-for="[name] in groups" :key="name">
      <h3>{{ name }}</h3>
      <div
        :ref="(el) => (el ? containers.set(name, el) : containers.delete(name))"
        :aria-label="name"
        role="img"
        style="height: 280px"
      />
    </div>
    <div class="panel chart trend" v-if="trendData.length">
      <h3>订单趋势</h3>
      <p v-if="data.dailyLow">订单总量与低分订单 · 按下单日期统计</p>
      <div
        ref="trendEl"
        aria-label="订单趋势"
        role="img"
        style="height: 280px"
      />
    </div>
    <div class="panel trend" v-if="!groups.length && !trendData.length">
      <el-empty description="暂无统计图表数据" :image-size="86" />
    </div>
  </div>
</template>
<style scoped>
.metrics.full {
  gap: 14px;
}
.metrics.full .metric {
  min-height: 108px;
  gap: 12px;
  margin-top: 0;
}
@media (min-width: 1200px) {
  .metrics.full {
    grid-template-columns: repeat(5, minmax(0, 1fr));
  }
}
@media (max-width: 1199px) {
  .metrics.full {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
