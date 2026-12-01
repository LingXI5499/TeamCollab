<template>
  <el-table v-loading="loading" :data="data" border stripe size="default" style="width: 100%">
    <slot />
  </el-table>

  <div v-if="showPager" class="pager">
    <el-pagination
      :current-page="page"
      :page-size="size"
      :page-sizes="[10, 20, 50, 100]"
      :total="total"
      layout="total, sizes, prev, pager, next, jumper"
      background
      @update:current-page="(v: number) => emit('update:page', v)"
      @update:page-size="onSizeChange"
    />
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'

/**
 * 统一分页表格。
 *
 * 为什么必须有这个组件：分页口径（page 从 1 开始、size 上限 100、返回 {page,size,total,pages,items}）
 * 已经定死在后端，如果每个列表页各写一套 el-table + el-pagination，迟早有人写成 offset 分页。
 *
 * 用法：
 *   <AppTable :data="rows" :total="total" v-model:page="page" v-model:size="size" :loading="loading">
 *     <el-table-column prop="taskTitle" label="任务" />
 *   </AppTable>
 */
const props = withDefaults(
  defineProps<{
    data: unknown[]
    total?: number
    page?: number
    size?: number
    loading?: boolean
    showPager?: boolean
  }>(),
  {
    total: 0,
    page: 1,
    size: 20,
    loading: false,
    showPager: true
  }
)

const emit = defineEmits<{
  (e: 'update:page', value: number): void
  (e: 'update:size', value: number): void
}>()

const showPager = computed(() => props.showPager && props.total > 0)

function onSizeChange(newSize: number) {
  emit('update:size', newSize)
  // 改每页条数后回到第 1 页，否则可能落在空白页
  emit('update:page', 1)
}
</script>

<style scoped>
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>
