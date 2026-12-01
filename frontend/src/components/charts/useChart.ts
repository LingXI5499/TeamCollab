import { onBeforeUnmount, onMounted, ref, shallowRef, type Ref } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import {
  GridComponent,
  TooltipComponent,
  LegendComponent,
  TitleComponent,
  DataZoomComponent
} from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import type { EChartsOption } from 'echarts'

/**
 * ECharts 封装：全项目唯一入口。
 *
 * 三条硬约束（AGENTS.md 5.2）：
 * 1. **按需引入**，不 `import * as echarts` 全量打包
 * 2. 必须能自适应（ResizeObserver），且在卸载时 dispose，否则内存泄漏
 * 3. 空数据渲染空态，不留一块空白画布
 *
 * 用法：
 *   const { el, setOption } = useChart()
 *   <div ref="el" style="height:300px" />
 *   setOption({ xAxis: {...}, series: [...] })
 */
echarts.use([
  BarChart,
  LineChart,
  PieChart,
  GridComponent,
  TooltipComponent,
  LegendComponent,
  TitleComponent,
  DataZoomComponent,
  CanvasRenderer
])

export interface UseChartReturn {
  el: Ref<HTMLElement | undefined>
  setOption: (option: EChartsOption) => void
  setEmpty: (text?: string) => void
  resize: () => void
}

export function useChart(): UseChartReturn {
  const el = ref<HTMLElement>()
  const chart = shallowRef<echarts.ECharts>()
  let observer: ResizeObserver | undefined

  function init() {
    if (!el.value) return
    chart.value = echarts.init(el.value, undefined, { renderer: 'canvas' })
  }

  function setOption(option: EChartsOption) {
    if (!chart.value) init()
    // notMerge=true：避免上一次的 series 残留串到新数据里
    chart.value?.setOption(option, true)
  }

  /** 空态：显示一句提示而不是空白画布 */
  function setEmpty(text = '暂无数据') {
    if (!chart.value) init()
    chart.value?.clear()
    chart.value?.setOption({
      title: {
        text,
        left: 'center',
        top: 'middle',
        textStyle: { color: '#94a3b8', fontSize: 13, fontWeight: 'normal' }
      }
    })
  }

  function resize() {
    chart.value?.resize()
  }

  onMounted(() => {
    init()
    if (el.value) {
      // 容器尺寸变化（侧栏折叠、窗口缩放）都要跟着重排
      observer = new ResizeObserver(() => resize())
      observer.observe(el.value)
    }
  })

  onBeforeUnmount(() => {
    observer?.disconnect()
    chart.value?.dispose()
    chart.value = undefined
  })

  return { el, setOption, setEmpty, resize }
}

/** 从 CSS 变量取色，保证图表与设计变量一致，不写死十六进制 */
export function chartColor(name: string, fallback: string): string {
  if (typeof window === 'undefined') return fallback
  const value = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
  return value || fallback
}
