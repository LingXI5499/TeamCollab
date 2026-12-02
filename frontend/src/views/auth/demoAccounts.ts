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

// 仅用于本地种子数据演示，点击后直接进入对应角色页面。
export const demoAccounts: DemoAccount[] = [
  {
    id: 'tenant-owner',
    role: '组长 / 所有者',
    name: '林知远 · OWNER',
    account: 'lin.zhiyuan@xingzhou.com',
    principalType: 'TENANT_MEMBER',
    landingPath: '/workbench',
    summary: '团队唯一组长，团队、项目、账单与审计全权限'
  },
  {
    id: 'tenant-admin',
    role: '团队管理员',
    name: '周予安 · ADMIN',
    account: 'zhou.yuan@xingzhou.com',
    principalType: 'TENANT_MEMBER',
    landingPath: '/workbench',
    summary: '查看团队管理与项目交付视角'
  },
  {
    id: 'tenant-member',
    role: '普通成员',
    name: '陈放 · MEMBER',
    account: 'chen.fang@xingzhou.com',
    principalType: 'TENANT_MEMBER',
    landingPath: '/workbench',
    summary: '任务、计划与日常协作视角'
  },
  {
    id: 'tenant-viewer',
    role: '团队成员（项目观察员）',
    name: '顾言 · MEMBER',
    account: 'gu.yan@xingzhou.com',
    principalType: 'TENANT_MEMBER',
    landingPath: '/workbench',
    summary: '团队身份是成员；在部分项目内是观察员，只读项目内容'
  },
  {
    id: 'platform-super',
    role: '平台超管',
    name: '陆沉 · SUPER',
    account: 'admin',
    principalType: 'PLATFORM_ADMIN',
    landingPath: '/platform/dashboard',
    summary: '平台账号、权限、套餐与退款'
  },
  {
    id: 'platform-support',
    role: '平台客服',
    name: '顾棠 · SUPPORT',
    account: 'support',
    principalType: 'PLATFORM_ADMIN',
    landingPath: '/platform/tickets',
    summary: '工单服务与退款初审工作台'
  }
]
