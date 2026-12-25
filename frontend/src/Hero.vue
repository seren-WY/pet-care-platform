<script setup>
import { ref, computed, onBeforeUnmount } from "vue";
import {
  ArrowRight,
  ChevronLeft,
  ChevronRight,
  Pause,
  Play,
} from "lucide-vue-next";
import together from "./images/together.webp";
import visits from "./images/visits.webp";
import greenway from "./images/greenway.webp";
const emit = defineEmits(["book"]);
const stories = [
  {
    src: together,
    alt: "金毛和橘猫依偎在窗边的沙发上",
    tag: "PawDay Pet Care",
    title: "你出门，我来陪它",
    desc: "上门喂养与代遛，让它在熟悉的地方安心等你。",
    cta: "选择服务",
  },
  {
    src: visits,
    alt: "宠托师轻抚窗边的布偶猫",
    tag: "In-home Feeding",
    title: "饭点到，准时见",
    desc: "添粮、换水、清理猫砂，再陪它玩一会儿。",
    cta: "预约喂养",
    walk: false,
  },
  {
    src: greenway,
    alt: "宠托师带着比格犬在绿道上散步",
    tag: "Dog Walking",
    title: "去散步，闻闻风",
    desc: "系好牵引绳，陪它走一走熟悉的小路。",
    cta: "预约代遛",
    walk: true,
  },
];
const index = ref(0),
  story = computed(() => stories[index.value]);
const reduce = window.matchMedia("(prefers-reduced-motion: reduce)");
const paused = ref(reduce.matches),
  hidden = ref(document.hidden),
  over = ref(false);
const stopped = computed(() => paused.value || hidden.value || over.value);
function changeMotion() {
  paused.value = reduce.matches;
}
function visibility() {
  hidden.value = document.hidden;
}
reduce.addEventListener("change", changeMotion);
document.addEventListener("visibilitychange", visibility);
onBeforeUnmount(() => {
  reduce.removeEventListener("change", changeMotion);
  document.removeEventListener("visibilitychange", visibility);
});
function select(n, manual = true) {
  over.value = false;
  index.value = (n + stories.length) % stories.length;
  if (manual) paused.value = true;
}
const start = ref(null);
function swipe(e) {
  if (!start.value) return;
  const x = e.changedTouches[0].clientX - start.value.clientX,
    y = e.changedTouches[0].clientY - start.value.clientY;
  if (Math.abs(x) > 52 && Math.abs(x) > Math.abs(y) * 1.4)
    select(index.value - Math.sign(x));
  start.value = null;
}
</script>
<template>
  <section
    class="hero"
    :class="{ stopped }"
    aria-label="上门服务介绍"
    aria-roledescription="轮播图"
    @touchstart.passive="start = $event.touches[0]"
    @touchend.passive="swipe"
    @touchcancel="start = null"
    @keydown.left.prevent="select(index - 1)"
    @keydown.right.prevent="select(index + 1)"
  >
    <div
      class="scene"
      v-for="(s, i) in stories"
      :key="s.tag"
      :class="[{ shown: i === index }, 'photo' + i]"
      :aria-hidden="i !== index"
    >
      <img
        :src="s.src"
        :alt="s.alt"
        :fetchpriority="i === 0 ? 'high' : 'auto'"
      />
    </div>
    <div class="copy" :key="index" :aria-live="paused ? 'polite' : 'off'">
      <small>{{ story.tag }}</small>
      <h1>{{ story.title }}</h1>
      <p>{{ story.desc }}</p>
      <button
        class="primary"
        @mouseenter="over = true"
        @mouseleave="over = false"
        @focus="over = true"
        @blur="over = false"
        @click="emit('book', story.walk)"
      >
        {{ story.cta }} <ArrowRight :size="19" />
      </button>
    </div>
    <div class="reel">
      <button
        class="toggle"
        :aria-label="paused ? '播放轮播' : '暂停轮播'"
        @click="paused = !paused"
      >
        <component :is="paused ? Play : Pause" :size="13" fill="currentColor" />
      </button>
      <button
        v-for="(s, i) in stories"
        :aria-label="'查看' + s.title"
        :aria-current="i === index ? 'true' : undefined"
        @click="select(i)"
      >
        <span
          ><i
            v-if="i === index"
            :key="index"
            @animationend.self="select(index + 1, false)"
        /></span>
      </button>
    </div>
    <div class="directions">
      <button aria-label="上一张" @click="select(index - 1)">
        <ChevronLeft :size="19" />
      </button>
      <button aria-label="下一张" @click="select(index + 1)">
        <ChevronRight :size="19" />
      </button>
    </div>
  </section>
</template>
