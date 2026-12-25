<script setup>
import { onMounted, onBeforeUnmount, ref } from "vue";
import * as echarts from "./charts";
import { db, minute } from "./store";
import { chartTheme, ringLabels } from "./chartTheme";
const all = db.orders,
  reports = all.filter((o) => o.end),
  events = all.flatMap((o) => o.events);
const mean = (a) =>
  a.length ? (a.reduce((x, y) => x + y, 0) / a.length).toFixed(1) : "—";
const metrics = {
  订单总量: all.length,
  "L3 平均响应（分钟）": mean(
    events
      .filter((e) => (e.level === 3 || e.escalated) && e.response)
      .map((e) => (e.response - e.at) / minute),
  ),
  "平均确认（分钟）": mean(
    reports
      .filter((o) => o.confirmed)
      .map((o) => (o.confirmed - o.end) / minute),
  ),
  "态度 / 完成度": ["a", "b"]
    .map((k) => mean(all.filter((o) => o.review).map((o) => o.review[k])))
    .join(" / "),
};
const days = Array.from({ length: 7 }, (_, i) =>
  new Date(Date.now() - (6 - i) * 86400000).toLocaleDateString(),
);
const groups = [
  [
    "近七日订单与低分趋势",
    days.map((d) => [
      d.slice(d.indexOf("/") + 1),
      all.filter((o) => new Date(o.created).toLocaleDateString() === d),
    ]),
    "line",
  ],
  [
    "服务类型",
    db.services.map((s, i) => [s.name, all.filter((o) => o.type === i)]),
    "pie",
  ],
  [
    "可信度分布",
    ["低于 80", "80–99", "100"].map((s, i) => [
      s,
      reports.filter((o) => (o.score < 80 ? 0 : o.score < 100 ? 1 : 2) === i),
    ]),
    "bar",
  ],
  [
    "异常等级",
    ["L1", "L2", "L3"].map((s, i) => [
      s,
      events.filter((e) => e.level === i + 1),
    ]),
    "pie",
  ],
  [
    "热门服务时段",
    [0, 4, 8, 12, 16, 20].map((h) => [
      h + " 时起",
      all.filter((o) => Math.floor(new Date(o.time).getHours() / 4) * 4 === h),
    ]),
    "bar",
  ],
];
const els = ref([]),
  charts = [];
function resize() {
  charts.forEach((c) => c.resize());
}
onMounted(() => {
  groups.forEach(([title, data, type], i) => {
    const chart = echarts.init(els.value[i]);
    charts.push(chart);
    const pie = type === "pie";
    chart.setOption({
      ...chartTheme(),
      tooltip: { trigger: pie ? "item" : "axis" },
      legend: { bottom: 0 },
      grid: { left: 38, right: 24, top: 24, bottom: 60 },
      ...(!pie
        ? {
            xAxis: { type: "category", data: data.map((x) => x[0]) },
            yAxis: { type: "value", minInterval: 1 },
          }
        : {}),
      series: [
        {
          name: type === "line" ? "订单" : title,
          type,
          smooth: true,
          radius: ["43%", "65%"],
          center: ["50%", "43%"],
          ...(pie
            ? {
                ...ringLabels(),
                itemStyle: {
                  borderRadius: 5,
                  borderWidth: 3,
                  borderColor: "#fffefa",
                },
              }
            : type === "line"
              ? {
                  lineStyle: { width: 3 },
                  symbolSize: 8,
                  areaStyle: {
                    color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
                      { offset: 0, color: "#66856555" },
                      { offset: 1, color: "#66856500" },
                    ]),
                  },
                }
              : { barMaxWidth: 35, itemStyle: { borderRadius: [7, 7, 0, 0] } }),
          data: data.map(([name, a]) => ({ name, value: a.length })),
        },
        ...(type === "line"
          ? [
              {
                name: "低分",
                type,
                smooth: true,
                data: data.map((x) => x[1].filter((o) => o.score < 80).length),
              },
            ]
          : []),
      ],
    });
  });
  window.addEventListener("resize", resize);
});
onBeforeUnmount(() => {
  window.removeEventListener("resize", resize);
  charts.forEach((c) => c.dispose());
});
</script>
<template>
  <div class="metrics">
    <div class="panel metric" v-for="(n, k) in metrics">
      <p>{{ k }}</p>
      <h2>{{ n }}</h2>
    </div>
  </div>
  <div class="charts">
    <div class="panel chart" v-for="g in groups">
      <h3>{{ g[0] }}</h3>
      <div ref="els" style="height: 255px" />
    </div>
  </div>
</template>
