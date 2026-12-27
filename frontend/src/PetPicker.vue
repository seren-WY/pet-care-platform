<script setup>
import { CircleCheck } from "lucide-vue-next";
const { pets, walk } = defineProps({ pets: Array, walk: Boolean });
const selected = defineModel();
const isDog = (p) => p.kind === "狗狗" || p.type === "DOG";
</script>
<template>
  <fieldset class="picker">
    <legend>服务宠物 <span v-if="walk">仅限狗狗</span></legend>
    <div class="options">
      <label
        v-for="p in pets"
        :key="p.id"
        :class="{ picked: p.id === selected, disabled: walk && !isDog(p) }"
      >
        <input
          type="radio"
          v-model="selected"
          :value="p.id"
          :disabled="walk && !isDog(p)"
          name="pet-choice"
        />
        <i
          class="avatar"
          :class="{ dog: isDog(p), other: p.type === 'OTHER' }"
          :style="
            p.pic ? { background: 'url(' + p.pic + ') center/cover' } : null
          "
        />
        <span>{{ p.name }}<small v-if="p.type === 'OTHER'"> · {{ p.customType || "其他" }}</small></span><CircleCheck
          v-if="selected === p.id"
          :size="18"
        />
      </label>
    </div>
    <p v-if="walk && !pets.some(isDog)">
      请先在宠物档案里添加狗狗，再预约代遛。
    </p>
  </fieldset>
</template>
<style scoped>
.picker {
  border: 0;
  padding: 0;
  margin: 0;
  min-width: 0;
}
legend {
  padding: 0;
  margin-bottom: 9px;
}
legend span {
  font-size: 12px;
  color: var(--muted);
  margin-left: 6px;
}
.options {
  display: grid;
  gap: 10px;
  grid-template-columns: repeat(auto-fit, minmax(min(140px, 100%), 1fr));
}
label {
  position: relative;
  display: flex;
  align-items: center;
  gap: 9px;
  cursor: pointer;
  border: 1px solid var(--line);
  border-radius: 14px;
  padding: 11px 14px;
  overflow: hidden;
  background: #fff;
  transition:
    background 0.3s,
    border-color 0.3s;
}
label:not(.disabled):hover {
  border-color: #94ab9a;
}
label:focus-within {
  outline: 2px solid var(--gold);
  outline-offset: 2px;
}
label.picked {
  color: var(--green);
  background: #edf2e9;
  border-color: #7c9782;
  font-weight: 600;
}
label.disabled {
  opacity: 0.53;
  cursor: default;
}
input {
  position: absolute;
  opacity: 0;
  pointer-events: none;
}
label span { overflow-wrap: anywhere; }
.avatar {
  width: 38px;
  height: 38px;
}
svg {
  margin-left: auto;
  flex-shrink: 0;
  animation: arrive 0.3s var(--smooth);
}
@media (max-width: 600px) {
  label {
    padding: 8px 9px;
    font-size: 13px;
  }
  .avatar {
    width: 30px;
    height: 30px;
  }
  .options {
    grid-template-columns: repeat(auto-fit, minmax(min(125px, 100%), 1fr));
  }
}
</style>
