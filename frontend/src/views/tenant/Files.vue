<template>
  <div class="page">
    <div class="page-header">
      <div>
        <h2>资料库</h2>
        <p>沉淀项目过程资料，支持分目录管理与上传下载</p>
      </div>
      <el-select v-model="projectId" placeholder="选择项目" filterable style="width: 240px" @change="onChange">
        <el-option v-for="project in projects" :key="project.id" :label="project.name" :value="project.id" />
      </el-select>
    </div>

    <FilePanel v-if="projectId" :key="projectId" :project-id="projectId" />
    <div v-else class="card empty-wrap">
      <el-empty description="请选择项目查看资料库" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { tenantApi } from '@/api'
import FilePanel from '@/components/FilePanel.vue'

const projects = ref<any[]>([])
const projectId = ref<number | null>(null)

const onChange = () => {
  // FilePanel 通过 key 重新加载
}

onMounted(async () => {
  projects.value = await tenantApi.projects({})
  if (projects.value.length) {
    projectId.value = projects.value[0].id
  }
})
</script>

<style scoped>
.empty-wrap {
  min-height: 320px;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
