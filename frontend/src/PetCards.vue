<script setup>
import { ChevronRight, ShieldAlert, HeartPulse } from "lucide-vue-next";
defineProps({ pets: Array });
defineEmits(["edit"]);
const dog = (p) => p.kind === "狗狗" || p.type === "DOG";
function traits(p) {
  return (
    p.traits ??
    [
      Number(p.isTimid) === 1 ? "胆小" : "",
      Number(p.isAggressive) === 1 ? "具有攻击性" : "",
    ].filter(Boolean)
  );
}
</script>
<template>
  <div class="pet-cards">
    <button
      v-for="p in pets"
      :key="p.id"
      :class="{ canine: dog(p) }"
      @click="$emit('edit', p)"
    >
      <div class="portrait">
        <i
          class="avatar"
          :class="{ dog: dog(p) }"
          :style="
            p.pic ? { background: 'url(' + p.pic + ') center/cover' } : {}
          "
        />
        <div>
          <h3>{{ p.name }}</h3>
          <p>
            {{
              [
                p.breed || (dog(p) ? "狗狗" : "猫咪"),
                p.sex,
                p.age != null ? p.age + " 岁" : "",
              ]
                .filter(Boolean)
                .join(" · ")
            }}
          </p>
        </div>
        <ChevronRight :size="18" />
      </div>
      <div class="pet-about">
        <div v-if="traits(p).length || p.habit" class="traits">
          <em v-for="t in traits(p)" :key="t">{{ t }}</em
          >{{ p.habit }}
        </div>
        <p>
          <HeartPulse :size="16" /><span>喂药要求</span
          >{{ p.med || p.medicationNote || "未填写" }}
        </p>
        <p>
          <ShieldAlert :size="16" /><span>过敏备注</span
          >{{ p.allergy || p.allergyNote || "未填写" }}
        </p>
      </div>
    </button>
  </div>
</template>
