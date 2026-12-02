import type { PrincipalType } from '@/types/api'

export const DEMO_PASSWORD = 'TeamCollab@2026'

export interface DemoAccount {
  id: string
  role: string
  name: string
  account: string
  principalType: PrincipalType
  landingPath: string
  summary: string
}

// 仅用于本地种子数据演示，只保留四种身份：组长、队员、平台超管、平台客服。
export const demoAccounts: DemoAccount[] = [
  {
    id: 'tenant-owner',
    role: '组长 / 所有者',
    name: '林知远 · OWNER',
    account: 'lin.zhiyuan@xingzhou.com',
    principalType: 'TENANT_MEMBER',
    landingPath: '/workbench',
    summary: '团队唯一组长，管理成员、项目与计划'
  },
  {
    id: 'tenant-member',
    role: '团队成员',
    name: '陈放 · MEMBER',
    account: 'chen.fang@xingzhou.com',
    principalType: 'TENANT_MEMBER',
    landingPath: '/workbench',
    summary: '任务、计划与日常协作视角'
  },
  {
    id: 'platform-super',
    role: '平台超管',
    name: '陆沉 · SUPER',
    account: 'admin',
    principalType: 'PLATFORM_ADMIN',
    landingPath: '/platform/tenants',
    summary: '平台账号、租户与工单总览'
  },
  {
    id: 'platform-support',
    role: '平台客服',
    name: '顾棠 · SUPPORT',
    account: 'support',
    principalType: 'PLATFORM_ADMIN',
    landingPath: '/platform/tickets',
    summary: '租户开通、工单服务与平台运营'
  }
]
