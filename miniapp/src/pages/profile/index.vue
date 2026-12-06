<template>
  <view class="page-container">
    <!-- 用户信息 -->
    <view class="user-card">
      <view class="user-avatar">
        <text>{{ (user?.nickname || 'U').slice(0, 1) }}</text>
      </view>
      <view class="user-info">
        <view class="user-name">{{ user?.nickname || user?.username || '-' }}</view>
        <view class="user-meta">{{ user?.tenantName || '-' }}</view>
        <view class="user-role">{{ roleLabel(user?.role) }}</view>
      </view>
    </view>

    <!-- 功能菜单 -->
    <view class="menu-card">
      <view class="menu-item" @click="navTo('/pages/notifications/index')">
        <view class="menu-icon primary">🔔</view>
        <view class="menu-label">通知</view>
        <view v-if="unread" class="menu-badge">{{ unread > 99 ? '99+' : unread }}</view>
        <view class="menu-arrow">›</view>
      </view>
      <view class="menu-item" @click="showTenantInfo">
        <view class="menu-icon success">🏢</view>
        <view class="menu-label">企业信息</view>
        <view class="menu-arrow">›</view>
      </view>
      <view class="menu-item" @click="showSubscription">
        <view class="menu-icon warning">📦</view>
        <view class="menu-label">当前套餐</view>
        <view class="menu-arrow">›</view>
      </view>
      <view class="menu-item" @click="changePassword">
        <view class="menu-icon info">🔒</view>
        <view class="menu-label">修改密码</view>
        <view class="menu-arrow">›</view>
      </view>
      <view class="menu-item" @click="about">
        <view class="menu-icon info">ℹ️</view>
        <view class="menu-label">关于</view>
        <view class="menu-arrow">›</view>
      </view>
    </view>

    <!-- 退出登录 -->
    <button class="logout-btn" @click="logout">退出登录</button>
  </view>
</template>

<script setup lang="ts">
import { ref } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { tenantApi } from '@/api'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const user = ref<any>(auth.user)
const unread = ref(0)
const tenant = ref<any>({})
const subscription = ref<any>(null)

const roleLabel = (role: string) => ({ OWNER: '所有者', ADMIN: '管理员', MEMBER: '成员' }[role] || '成员')

const navTo = (url: string) => uni.navigateTo({ url })

const load = async () => {
  try {
    const [unreadData, tenantData, subData] = await Promise.all([
      tenantApi.unreadCount(),
      tenantApi.current(),
      tenantApi.billingSubscription()
    ])
    unread.value = unreadData || 0
    tenant.value = tenantData.tenant || {}
    subscription.value = subData
  } catch (e) {
    console.error(e)
  }
}

const showTenantInfo = () => {
  uni.showModal({
    title: '企业信息',
    content: `企业名称：${tenant.value.name || '-'}\n租户编码：${tenant.value.code || '-'}\n联系人：${tenant.value.contactName || '-'}\n成员上限：${tenant.value.seatLimit || '-'}\n项目上限：${tenant.value.projectLimit || '-'}`,
    showCancel: false
  })
}

const showSubscription = () => {
  if (!subscription.value) {
    uni.showToast({ title: '暂无订阅信息', icon: 'none' })
    return
  }
  uni.showModal({
    title: '当前套餐',
    content: `套餐：${subscription.value.packageName || '试用版'}\n状态：${subscription.value.status === 'TRIAL' ? '试用中' : subscription.value.status === 'ACTIVE' ? '有效' : '已过期'}\n有效期至：${subscription.value.endAt || '-'}`,
    showCancel: false
  })
}

const changePassword = () => {
  uni.showToast({ title: '请联系管理员重置密码', icon: 'none' })
}

const about = () => {
  uni.showModal({
    title: '关于 TeamTask',
    content: '多租户团队任务协作系统\n版本：0.0.1\nBS 管理端 + 微信小程序用户端',
    showCancel: false
  })
}

const logout = () => {
  uni.showModal({
    title: '确认退出',
    content: '确定要退出登录吗？',
    success: (res) => {
      if (res.confirm) {
        auth.logout()
      }
    }
  })
}

onShow(() => {
  user.value = auth.user
  load()
})
</script>

<style lang="scss" scoped>
.user-card {
  background: linear-gradient(135deg, #3370FF, #5B8FF9);
  border-radius: 28rpx;
  padding: 48rpx 40rpx;
  margin-bottom: 32rpx;
  display: flex;
  align-items: center;
  gap: 28rpx;
  color: #fff;
  box-shadow: 0 16rpx 48rpx rgba(51, 112, 255, 0.3);
}

.user-avatar {
  width: 120rpx;
  height: 120rpx;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.25);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 48rpx;
  font-weight: 700;
  backdrop-filter: blur(20rpx);
}

.user-info {
  flex: 1;
}

.user-name {
  font-size: 40rpx;
  font-weight: 700;
  margin-bottom: 8rpx;
}

.user-meta {
  font-size: 26rpx;
  opacity: 0.9;
  margin-bottom: 12rpx;
}

.user-role {
  display: inline-flex;
  padding: 8rpx 20rpx;
  background: rgba(255, 255, 255, 0.2);
  border-radius: 999rpx;
  font-size: 22rpx;
  font-weight: 500;
}

.menu-card {
  background: #fff;
  border-radius: 24rpx;
  overflow: hidden;
  margin-bottom: 32rpx;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.06);
}

.menu-item {
  display: flex;
  align-items: center;
  gap: 24rpx;
  padding: 32rpx;
  border-bottom: 1rpx solid #F2F3F5;
  &:last-child {
    border-bottom: none;
  }
}

.menu-icon {
  width: 72rpx;
  height: 72rpx;
  border-radius: 20rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 32rpx;
  &.primary { background: #F0F5FF; }
  &.success { background: #E8FFEA; }
  &.warning { background: #FFF7E8; }
  &.info { background: #F2F3F5; }
}

.menu-label {
  flex: 1;
  font-size: 30rpx;
  color: #1D2129;
  font-weight: 500;
}

.menu-badge {
  min-width: 40rpx;
  height: 40rpx;
  line-height: 40rpx;
  text-align: center;
  background: #F53F3F;
  color: #fff;
  border-radius: 999rpx;
  font-size: 22rpx;
  padding: 0 12rpx;
  font-weight: 600;
}

.menu-arrow {
  font-size: 40rpx;
  color: #C9CDD4;
}

.logout-btn {
  height: 96rpx;
  line-height: 96rpx;
  background: #fff;
  color: #F53F3F;
  border-radius: 20rpx;
  font-size: 32rpx;
  font-weight: 600;
  border: none;
  box-shadow: 0 8rpx 32rpx rgba(0, 0, 0, 0.06);
  &::after {
    border: none;
  }
}
</style>
