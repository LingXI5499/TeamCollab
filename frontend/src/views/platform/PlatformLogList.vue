<template>
  <div class="log-page">
    <div class="page-head">
      <div>
        <h1>{{ isAudit ? '审计日志' : '操作日志' }}</h1>
        <p>{{ isAudit ? '跨租户审计取证，只读，不提供修改与删除。' : '平台与租户的关键操作留痕，只读。' }}</p>
      </div>
      <el-button :loading="loading" @click="load">刷新</el-button>
    </div>

    <section class="table-card">
      <div class="toolbar">
        <el-input v-model="query.action" placeholder="操作编码，如 TENANT_CREATE" clearable style="width: 230px" @keyup.enter="reload" />
        <el-select v-model="query.actorType" placeholder="操作者类型" clearable style="width: 150px" @change="reload">
          <el-option label="平台账号" value="PLATFORM_ADMIN" />
          <el-option label="团队成员" value="TENANT_MEMBER" />
          <el-option label="系统" value="SYSTEM" />
        </el-select>
        <el-date-picker
          v-model="range"
          type="datetimerange"
          value-format="YYYY-MM-DD HH:mm:ss"
          start-placeholder="开始时间"
          end-placeholder="结束时间"
          style="width: 340px"
          @change="reload"
        />
        <el-button @click="reload">查询</el-button>
      </div>

      <AppTable
        :data="rows"
        :total="total"
        v-model:page="page"
        v-model:size="size"
        :loading="loading"
        @update:page="load"
        @update:size="load"
      >
        <el-table-column label="时间" width="160">
          <template #default="{ row }">{{ timeText(row.createTime) }}</template>
        </el-table-column>
        <el-table-column prop="action" label="操作" min-width="180" show-overflow-tooltip />
        <el-table-column label="操作者" min-width="140">
          <template #default="{ row }">
            <b>{{ row.actorName || row.actorId || '系统' }}</b>
            <small class="muted">{{ actorLabel(row.actorType) }}</small>
          </template>
        </el-table-column>
        <el-table-column label="租户" min-width="130">
          <template #default="{ row }">{{ row.tenantName || row.tenantId || '平台' }}</template>
        </el-table-column>
        <el-table-column label="对象" min-width="150">
          <template #default="{ row }">
            <span v-if="row.targetType || row.targetId">{{ row.targetType }} {{ row.targetId }}</span>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="结果" width="86">
          <template #default="{ row }">
            <el-tag size="small" :type="row.result === 'FAIL' ? 'danger' : 'success'">
              {{ row.result === 'FAIL' ? '失败' : '成功' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="IP" width="130" prop="ip" />
      </AppTable>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import AppTable from '@/components/AppTable.vue'
import { platformLogApi, type PlatformLogVO } from '@/api/platform'
import { HttpError } from '@/api/http'

/**
 * 平台日志：操作日志与审计日志复用同一张表与接口。
 * 两者都只读；页面差异只体现在默认 logType 与标题。
 */
const route = useRoute()
const isAudit = computed(() => route.meta.logType === 'AUDIT')
const loading = ref(false)
const rows = ref<PlatformLogVO[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(20)
const range = ref<[string, string] | null>(null)
const query = reactive({ action: '', actorType: '' })

function actorLabel(value?: string) {
  return ({ PLATFORM_ADMIN: '平台', TENANT_MEMBER: '团队', SYSTEM: '系统' } as Record<string, string>)[value || ''] || value || '-'
}

function timeText(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 19) : '-'
}

async function load() {
  loading.value = true
  try {
    const result = await platformLogApi.query({
      logType: isAudit.value ? 'AUDIT' : 'OPERATION',
      action: query.action || undefined,
      actorType: query.actorType || undefined,
      from: range.value?.[0],
      to: range.value?.[1],
      page: page.value,
      size: size.value
    })
    rows.value = result.items
    total.value = result.total
  } catch (e) {
    ElMessage.error(e instanceof HttpError ? e.message : '日志加载失败')
  } finally {
    loading.value = false
  }
}

function reload() {
  page.value = 1
  void load()
}

onMounted(load)
</script>

<style scoped>
.log-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
}

.page-head h1 {
  margin: 0;
  font-size: 26px;
  letter-spacing: -0.02em;
}

.page-head p {
  margin: 6px 0 0;
  color: var(--tc-text-secondary);
  font-size: 13px;
}

.table-card {
  padding: 16px;
  border: 1px solid #eaecf0;
  border-radius: var(--tc-radius);
  background: #fff;
}

.toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}

.muted {
  display: block;
  color: var(--tc-text-muted);
  font-size: 12px;
}
</style>
