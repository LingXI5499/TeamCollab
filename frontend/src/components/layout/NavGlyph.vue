<template>
  <svg
    class="glyph"
    viewBox="0 0 24 24"
    :width="size"
    :height="size"
    fill="none"
    stroke="currentColor"
    :stroke-width="strokeWidth"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <path v-for="(d, i) in paths" :key="i" :d="d" />
  </svg>
</template>

<script setup lang="ts">
import { computed } from 'vue'

/**
 * 侧栏图标：手写线性图标，不引图标库，避免多一套依赖和默认风格。
 * 只按路径绘制，名称对不上时退回一个小圆点，不空着。
 */
const props = withDefaults(defineProps<{ name: string; size?: number; strokeWidth?: number }>(), {
  size: 18,
  strokeWidth: 1.6
})

const GLYPHS: Record<string, string[]> = {
  home: ['M3 10.5 12 3l9 7.5V21H3z', 'M9 21v-6h6v6'],
  folder: ['M3 6.5h6l2 2h10V20H3z'],
  check: ['M4 4h16v16H4z', 'm8 12 3 3 5-6'],
  calendar: ['M4 6h16v15H4z', 'M4 10h16', 'M8 3v4', 'M16 3v4'],
  users: [
    'M12 8.2a3.2 3.2 0 1 0 0 6.4 3.2 3.2 0 0 0 0-6.4',
    'M2.5 20c0-3.6 2.9-6 6.5-6s6.5 2.4 6.5 6',
    'M17 11a3 3 0 1 0 0-6',
    'M18.5 20c0-2.3-.8-4.1-2.2-5.3'
  ],
  bell: ['M6 9a6 6 0 1 1 12 0c0 5 2 6 2 6H4s2-1 2-6', 'M10 20a2 2 0 0 0 4 0'],
  card: ['M3 5.5h18v13H3z', 'M3 10h18', 'M7 15h4'],
  lifebuoy: [
    'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18',
    'M12 8.4a3.6 3.6 0 1 0 0 7.2 3.6 3.6 0 0 0 0-7.2',
    'm6 6 3.2 3.2',
    'm14.8 14.8 3.2 3.2',
    'm18 6-3.2 3.2',
    'm9.2 14.8-3.2 3.2'
  ],
  shield: ['M12 3l8 3v6c0 5-3.4 8.2-8 9-4.6-.8-8-4-8-9V6z', 'm9 12 2 2 4-4'],
  download: ['M12 3v12', 'm7 10 5 5 5-5', 'M4 21h16'],
  building: ['M4 3h16v18H4z', 'M8 7h3', 'M13 7h3', 'M8 11h3', 'M13 11h3', 'M8 15h3', 'M10 21v-3h4v3'],
  sliders: ['M4 6h9', 'M17 6h3', 'M4 12h3', 'M11 12h9', 'M4 18h9', 'M17 18h3', 'M15 6a2 2 0 1 0 0 .01', 'M9 12a2 2 0 1 0 0 .01', 'M15 18a2 2 0 1 0 0 .01'],
  file: ['M6 3h8l4 4v14H6z', 'M14 3v4h4', 'M9 13h6', 'M9 17h4'],
  message: ['M4 5h16v11H9l-5 4z'],
  dot: ['M11 12a1 1 0 1 0 2 0 1 1 0 1 0-2 0']
}

const paths = computed(() => GLYPHS[props.name] || GLYPHS.dot)
</script>

<style scoped>
.glyph {
  flex: none;
  display: block;
}
</style>
