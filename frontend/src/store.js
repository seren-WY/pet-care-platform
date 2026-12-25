import { reactive, watch, ref } from "vue";
import { ElMessage } from "element-plus";
import photo from "./images/together.webp";
import feeding from "./images/feeding.webp";
import walking from "./images/walking.webp";
const samples = { "@sample": photo, "@feeding": feeding, "@walking": walking };
const sampleKeys = new Map(
  Object.entries(samples).map(([key, url]) => [url, key]),
);
export const minute = 60000,
  now = ref(Date.now());
export const fmt = (t) =>
  new Date(t).toLocaleString("zh-CN", {
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  });
export const roles = ["宠主", "宠托师", "管理员"];
export const tasks = (i) =>
  i === 1
    ? ["检查牵引绳", "户外遛行", "清理排泄物", "补水", "门窗检查"]
    : ["添粮", "换水", "铲屎", "门窗检查"];
const pets = [
  {
    id: 1,
    owner: 1,
    name: "奶糖",
    breed: "中华田园猫",
    kind: "猫咪",
    age: 2,
    sex: "母",
    traits: ["胆小"],
    habit: "喜欢逗猫棒，怕生，请轻声靠近",
  },
  {
    id: 2,
    owner: 1,
    name: "布丁",
    breed: "金毛寻回犬",
    kind: "狗狗",
    age: 3,
    sex: "公",
    traits: [],
    habit: "活泼亲人，出门务必系好牵引绳",
  },
];
const services = [
  {
    name: "上门喂养",
    price: 39,
    min: 20,
    desc: "添粮换水 · 铲屎清洁 · 互动陪伴",
    on: true,
  },
  {
    name: "上门代遛",
    price: 49,
    min: 30,
    desc: "户外散步 · 运动陪伴 · 足部清洁",
    on: true,
  },
];
const users = roles.map((role, i) => ({
  id: i + 1,
  name: ["林小满", "陈一诺", "周舟"][i],
  role,
  status: "已认证",
  tags: i === 1 ? ["擅长猫咪", "擅长大型犬"] : [],
}));
users.push({
  id: 4,
  name: "吴晓",
  role: "宠托师",
  status: "待审核",
  real: "吴晓",
  tags: [],
  proof: "两年养猫经验",
});
export const health = ["精神状态", "皮肤外伤", "近期呕吐或腹泻", "用药记录"];
export const fresh = () => ({
  area: "洪山区",
  address: "",
  entry: "临时密码",
  health: ["正常", "无", "无", "无"],
  time: Math.ceil(Date.now() / minute + 5) * minute,
});
const orders = [
  "已接单",
  "报告待确认",
  "待接单",
  "服务中",
  "已完成",
  "已评价",
  "已评价",
  "已评价",
  "已评价",
].map((status, i) => {
  const type = i % 2,
    time = now.value + minute * ([60, -120, 15, -32][i] ?? -1440 * (i - 2));
  const o = {
    ...fresh(),
    id: 2026109 - i,
    created: time - 120 * minute,
    time,
    owner: 1,
    sitter: i === 2 ? null : 2,
    type,
    service: services[type],
    pet: pets[type],
    address: "珞喻路 18 号 2 栋 302",
    code: "682391",
    status,
    events: [],
    logs: [],
    checks: [],
    pics: [],
  };
  if (i !== 0 && i !== 2)
    Object.assign(o, {
      handover: photo,
      start: time,
      checks: tasks(type),
      pics: [type ? walking : feeding],
      note: "精神状态良好，已补充饮水，离开前已检查门窗。",
    });
  if (i === 1 || i >= 4)
    Object.assign(o, {
      end: time + 35 * minute,
      score: i === 6 ? 75 : 100,
      pics: i === 6 ? [photo] : [type ? walking : feeding, photo],
    });
  if (i >= 4) o.confirmed = o.end + 12 * minute;
  if (i >= 5) o.review = { a: 5, b: 4, text: "细心又准时，谢谢照顾！" };
  if (i >= 6)
    o.events = [
      {
        level: i - 5,
        text: ["饮水碗打翻", "食欲不佳", "需紧急联系宠主"][i - 6],
        at: time,
        response: time + 8 * minute,
        result: "已联系宠主并处理",
      },
    ];
  return o;
});
function loadDb() {
  const fallback = () => ({
    pets,
    users,
    services,
    orders,
    uid: 1,
    messages: [
      {
        to: 1,
        text: "布丁的服务报告已送达，请确认",
        id: orders[1].id,
        at: now.value,
      },
    ],
  });
  try {
    const saved = JSON.parse(localStorage.pawday || "null", (_, v) =>
      typeof v === "string" && Object.hasOwn(samples, v) ? samples[v] : v,
    );
    return saved && Array.isArray(saved.orders) ? saved : fallback();
  } catch {
    return fallback();
  }
}
export const db = reactive(loadDb());
watch(
  db,
  () => {
    try {
      localStorage.pawday = JSON.stringify(
        db,
        (_, v) => sampleKeys.get(v) ?? v,
      );
    } catch {
      ElMessage.error("浏览器存储空间不足，本次修改未保存");
    }
  },
  { deep: true },
);
export function notify(o, text, to = [o.owner, o.sitter]) {
  for (const uid of new Set(to.filter(Boolean)))
    db.messages.unshift({ to: uid, id: o.id, text, at: Date.now() });
}
setInterval(() => {
  now.value = Date.now();
  for (const o of db.orders) {
    const e = o.events.at(-1);
    if (
      o.status === "待客服介入" &&
      e?.level === 2 &&
      !e.response &&
      now.value - e.at >= 30 * minute
    ) {
      e.escalated = true;
      o.status = "紧急挂起";
      notify(o, "L2 超时升级，订单已挂起", [3, o.owner, o.sitter]);
    }
  }
}, 1000);
export function report(o) {
  o.end = Date.now();
  o.rules = {
    "照片至少 2 张": o.pics.length >= 2,
    服务在预约一小时内: o.start >= o.time && o.end <= o.time + 60 * minute,
    时长达标: o.end - o.start >= o.service.min * minute,
    必检项齐全: o.checks.length === tasks(o.type).length,
  };
  o.score = Object.values(o.rules).filter(Boolean).length * 25;
  o.status = "报告待确认";
  notify(o, "服务报告已生成，请确认", [o.owner]);
}
export async function upload(file, done) {
  if (!file) return;
  try {
    const img = await createImageBitmap(file),
      c = document.createElement("canvas"),
      scale = Math.min(1, 600 / Math.max(img.width, img.height));
    c.width = img.width * scale;
    c.height = img.height * scale;
    c.getContext("2d").drawImage(img, 0, 0, c.width, c.height);
    done(c.toDataURL("image/jpeg", 0.68));
  } catch {
    ElMessage.error("请选择有效图片");
  }
}
