<template>
  <view class="login-page">
    <!-- 品牌区域 -->
    <view class="brand-section">
      <view class="brand-logo">
        <text class="logo-text">T</text>
      </view>
      <view class="brand-name">TeamTask</view>
      <view class="brand-slogan">高效协作，成就团队</view>
    </view>

    <!-- 登录表单 -->
    <view class="form-card">
      <view class="form-title">欢迎回来</view>
      <view class="form-subtitle">登录后继续推进你的项目</view>

      <view class="input-group">
        <view class="input-icon">🏢</view>
        <input
          v-model="form.tenantCode"
          class="input-field"
          placeholder="租户编码"
          placeholder-class="placeholder"
        />
      </view>
      <view class="input-group">
        <view class="input-icon">👤</view>
        <input
          v-model="form.username"
          class="input-field"
          placeholder="用户名"
          placeholder-class="placeholder"
        />
      </view>
      <view class="input-group">
        <view class="input-icon">🔒</view>
        <input
          v-model="form.password"
          class="input-field"
          type="password"
          placeholder="密码"
          placeholder-class="placeholder"
          @confirm="submit"
        />
      </view>

      <button class="login-btn" :loading="loading" @click="submit">
        <text v-if="!loading">登 录</text>
        <text v-else>登录中...</text>
      </button>
    </view>

    <!-- 演示账号 -->
    <view class="demo-card">
      <view class="demo-title">演示账号</view>
      <view class="demo-item">
        <text class="demo-label">租户编码</text>
        <text class="demo-value">XZSOFT</text>
      </view>
      <view class="demo-item">
        <text class="demo-label">所有者</text>
        <text class="demo-value">owner / 123456</text>
      </view>
      <view class="demo-item">
        <text class="demo-label">成员</text>
        <text class="demo-value">dev01 / 123456</text>
      </view>
    </view>
  </view>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const loading = ref(false)
const form = reactive({
  tenantCode: 'XZSOFT',
  username: 'owner',
  password: '123456'
})

const submit = async () => {
  if (!form.tenantCode || !form.username || !form.password) {
    uni.showToast({ title: '请填写完整信息', icon: 'none' })
    return
  }
  loading.value = true
  try {
    await auth.login(form)
    uni.showToast({ title: '登录成功', icon: 'success' })
    uni.reLaunch({ url: '/pages/index/index' })
  } finally {
    loading.value = false
  }
}
</script>

<style lang="scss" scoped>
.login-page {
  min-height: 100vh;
  background: linear-gradient(180deg, #3370FF 0%, #5B8FF9 40%, #F5F6F7 100%);
  padding: 0 40rpx;
  padding-bottom: 60rpx;
}

.brand-section {
  padding-top: 120rpx;
  padding-bottom: 60rpx;
  text-align: center;
}

.brand-logo {
  width: 120rpx;
  height: 120rpx;
  border-radius: 32rpx;
  background: rgba(255, 255, 255, 0.2);
  backdrop-filter: blur(20rpx);
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0 auto 32rpx;
  box-shadow: 0 16rpx 48rpx rgba(0, 0, 0, 0.15);
}

.logo-text {
  font-size: 56rpx;
  font-weight: 800;
  color: #fff;
}

.brand-name {
  font-size: 44rpx;
  font-weight: 700;
  color: #fff;
  letter-spacing: -0.02em;
  margin-bottom: 12rpx;
}

.brand-slogan {
  font-size: 26rpx;
  color: rgba(255, 255, 255, 0.8);
  letter-spacing: 0.1em;
}

.form-card {
  background: #fff;
  border-radius: 32rpx;
  padding: 48rpx 40rpx;
  box-shadow: 0 24rpx 64rpx rgba(0, 0, 0, 0.1);
  margin-bottom: 32rpx;
}

.form-title {
  font-size: 40rpx;
  font-weight: 700;
  color: #1D2129;
  margin-bottom: 8rpx;
}

.form-subtitle {
  font-size: 26rpx;
  color: #86909C;
  margin-bottom: 40rpx;
}

.input-group {
  display: flex;
  align-items: center;
  background: #F5F6F7;
  border-radius: 16rpx;
  padding: 0 24rpx;
  margin-bottom: 24rpx;
  height: 96rpx;
}

.input-icon {
  font-size: 32rpx;
  margin-right: 16rpx;
  opacity: 0.6;
}

.input-field {
  flex: 1;
  height: 100%;
  font-size: 30rpx;
  color: #1D2129;
}

.placeholder {
  color: #C9CDD4;
}

.login-btn {
  margin-top: 16rpx;
  height: 96rpx;
  line-height: 96rpx;
  background: linear-gradient(135deg, #3370FF, #5B8FF9);
  color: #fff;
  border-radius: 16rpx;
  font-size: 32rpx;
  font-weight: 600;
  letter-spacing: 0.2em;
  border: none;
  box-shadow: 0 12rpx 32rpx rgba(51, 112, 255, 0.35);
  &::after {
    border: none;
  }
}

.demo-card {
  background: rgba(255, 255, 255, 0.85);
  border-radius: 24rpx;
  padding: 32rpx;
  backdrop-filter: blur(20rpx);
}

.demo-title {
  font-size: 24rpx;
  color: #86909C;
  margin-bottom: 20rpx;
  font-weight: 500;
}

.demo-item {
  display: flex;
  justify-content: space-between;
  padding: 12rpx 0;
  font-size: 26rpx;
}

.demo-label {
  color: #4E5969;
}

.demo-value {
  color: #3370FF;
  font-weight: 500;
}
</style>
