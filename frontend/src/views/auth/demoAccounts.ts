import type { PrincipalType } from '@/types/api'

export const DEMO_PASSWORD = 'TeamCollab@2026'

export interface DemoAccount {
  id: string
  role: string
  name: string
  account: string
  principalType: PrincipalType
  landingPath: string
}

// 仅用于本地种子数据演示，只保留四种身份：组长、队员、平台超管、平台客服。
export const demoAccounts: DemoAccount[] = [
  {
    id: 'tenant-owner',
    role: '组长',
    name: '林知远',
    account: 'lin.zhiyuan@xingzhou.com',
    principalType: 'TENANT_MEMBER',
    landingPath: '/workbench'
  },
  {
    id: 'tenant-member',
    role: '成员',
    name: '陈放',
    account: 'chen.fang@xingzhou.com',
    principalType: 'TENANT_MEMBER',
    landingPath: '/workbench'
  },
  {
    id: 'platform-super',
    role: '平台超管',
    name: '陆沉',
    account: 'admin',
    principalType: 'PLATFORM_ADMIN',
    landingPath: '/platform/tenants'
  },
  {
    id: 'platform-support',
    role: '平台客服',
    name: '顾棠',
    account: 'support',
    principalType: 'PLATFORM_ADMIN',
    landingPath: '/platform/tickets'
  }
]
