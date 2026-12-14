<template>
  <!-- 微信登录弹窗（Apple 风格底部卡片） -->
  <su-popup :show="authType !== ''" round="28" :showClose="false" @close="closeAuthModal">
    <view class="login-wrap">
      <view class="sheet-grabber" />

      <!-- 微信官方隐私保护指引授权面板（manifest 开启 __usePrivacyCheck__ 后必需）
           注意：用 v-show 隐藏原登录内容而不是销毁，被拦截的 getPhoneNumber 按钮需要保持挂载 -->
      <view v-if="privacyState.visible" class="privacy-dialog">
        <view class="privacy-title">用户隐私保护提示</view>
        <view class="privacy-content">
          登录需要使用您的手机号，请先阅读并同意
          <text class="privacy-link" @tap="openPrivacyContract">
            {{ privacyState.contractName || '《用户隐私保护指引》' }}
          </text>
        </view>
        <view class="privacy-actions">
          <button class="ss-reset-button privacy-btn privacy-btn-refuse" @tap="onRefusePrivacy">
            拒绝
          </button>
          <button
            id="privacy-agree-btn"
            class="ss-reset-button privacy-btn privacy-btn-agree"
            open-type="agreePrivacyAuthorization"
            @agreeprivacyauthorization="onAgreePrivacy"
          >
            同意
          </button>
        </view>
      </view>

      <view v-show="!privacyState.visible">
        <!-- 微信登录 wechatLogin -->
        <view v-if="authType === 'wechatLogin'" class="wechat-login">
          <view class="login-header">
            <view class="login-title">微信登录</view>
            <view class="login-subtitle">使用微信绑定的手机号一键登录</view>
          </view>

          <!-- 同意协议后拉起微信手机号授权 -->
          <button
            v-if="state.protocol === true"
            class="ss-reset-button wechat-login-btn"
            hover-class="tap-hover"
            open-type="getPhoneNumber"
            @getphonenumber="getPhoneNumber"
          >
            微信一键登录
          </button>
          <button
            v-else
            class="ss-reset-button wechat-login-btn"
            hover-class="tap-hover"
            @tap="onWechatLoginTap"
          >
            微信一键登录
          </button>

          <!-- 用户协议的勾选 -->
          <view class="protocol-section" :class="{ shake: currentProtocol }">
            <view class="protocol-caption">请阅读并选择是否同意以下协议</view>
            <view class="protocol-list">
              <!-- 同意选项 -->
              <view
                class="protocol-item"
                :class="{ 'protocol-item--active': state.protocol === true }"
                @tap="onAgree"
              >
                <view
                  class="protocol-circle"
                  :class="{ checked: state.protocol === true }"
                >
                  <text v-if="state.protocol === true" class="protocol-check">✓</text>
                </view>
                <view class="protocol-text">
                  我已阅读并同意遵守
                  <text class="protocol-link" @tap.stop="onProtocol('用户协议')"
                    >《用户协议》</text
                  >与
                  <text class="protocol-link" @tap.stop="onProtocol('隐私政策')"
                    >《隐私政策》</text
                  >
                </view>
              </view>

              <!-- 拒绝选项 -->
              <view
                class="protocol-item protocol-item--divider"
                :class="{ 'protocol-item--refuse': state.protocol === false }"
                @tap="onRefuse"
              >
                <view
                  class="protocol-circle"
                  :class="{ checked: state.protocol === false, refuse: state.protocol === false }"
                >
                  <text v-if="state.protocol === false" class="protocol-check">×</text>
                </view>
                <view class="protocol-text">
                  我拒绝遵守
                  <text class="protocol-link" @tap.stop="onProtocol('用户协议')"
                    >《用户协议》</text
                  >与
                  <text class="protocol-link" @tap.stop="onProtocol('隐私政策')"
                    >《隐私政策》</text
                  >
                </view>
              </view>
            </view>
          </view>
        </view>

        <!-- 微信小程序授权 -->
        <mp-authorization v-if="authType === 'mpAuthorization'" />
        <view class="safe-box" />
      </view>
    </view>
  </su-popup>
</template>

<script setup>
  import { computed, reactive, ref } from 'vue';
  import sheep from '@/sheep';
  import mpAuthorization from './components/mp-authorization.vue';
  import { closeAuthModal } from '@/sheep/hooks/useModal';
  import {
    privacyState,
    agreePrivacy,
    disagreePrivacy,
    openPrivacyContract,
    requestPrivacyAuthorization,
  } from '@/sheep/hooks/privacy';

  const modalStore = sheep.$store('modal');
  // 授权弹窗类型
  const authType = computed(() => modalStore.auth);

  const state = reactive({
    protocol: null, // null表示未选择，true表示同意，false表示拒绝
  });

  const currentProtocol = ref(false);

  // 同意微信隐私保护指引（按钮 open-type="agreePrivacyAuthorization"）
  function onAgreePrivacy() {
    const resumed = agreePrivacy();
    if (!resumed) {
      // 没有待恢复的隐私接口调用，提示用户重新点击登录
      sheep.$helper.toast('已同意隐私保护指引，请重新点击登录');
    }
  }

  // 拒绝微信隐私保护指引
  function onRefusePrivacy() {
    disagreePrivacy();
    sheep.$helper.toast('需要同意隐私保护指引后才能微信登录');
  }

  // 同意协议
  function onAgree() {
    state.protocol = true;
  }

  // 拒绝协议
  function onRefuse() {
    state.protocol = false;
  }

  // 查看协议：使用小程序内置静态页，避免依赖后端文章接口导致空白
  function onProtocol(title) {
    closeAuthModal();
    const path = String(title || '').includes('隐私')
      ? '/pages/public/privacy-policy'
      : '/pages/public/user-agreement';
    sheep.$router.go(path);
  }

  // 未同意/已拒绝协议时点击登录
  function onWechatLoginTap() {
    currentProtocol.value = true;
    setTimeout(() => {
      currentProtocol.value = false;
    }, 1000);
    sheep.$helper.toast(
      state.protocol === false ? '您已拒绝协议，无法继续登录' : '请选择是否同意协议',
    );
  }

  // 隐私保护指引未声明手机号接口（errno 104）：属于后台配置问题，授权多少次都不会成功
  function isNotDeclared(detail) {
    const errMsg = (detail && detail.errMsg) || '';
    return (detail && detail.errno === 104) || errMsg.includes('declared');
  }

  // 处理隐私授权被拦截：先确认用户是否真的还没同意，避免已同意后反复弹窗死循环
  function handlePrivacyError(detail) {
    // #ifdef MP-WEIXIN
    if (typeof wx !== 'undefined' && typeof wx.getPrivacySetting === 'function') {
      wx.getPrivacySetting({
        success: (res) => {
          if (res.needAuthorization) {
            requestPrivacyAuthorization();
          } else {
            // 用户已同意隐私协议但仍被拦截，基本是隐私保护指引配置未生效/未声明手机号
            console.warn('[微信登录] 已同意隐私协议仍被拦截，请检查隐私保护指引:', detail, res);
            sheep.$helper.toast('微信隐私校验未通过，请联系管理员检查隐私保护指引');
          }
        },
        fail: () => requestPrivacyAuthorization(),
      });
      return;
    }
    // #endif
    requestPrivacyAuthorization();
  }

  // 微信小程序的“手机号快速验证”：https://developers.weixin.qq.com/miniprogram/dev/framework/open-ability/getPhoneNumber.html
  const getPhoneNumber = async (e) => {
    const detail = e.detail || {};
    if (detail.errMsg !== 'getPhoneNumber:ok') {
      console.warn('[微信登录] getPhoneNumber 失败:', detail);
      const errMsg = detail.errMsg || '';
      if (errMsg.includes('user deny')) {
        sheep.$helper.toast('已取消微信授权');
      } else if (isNotDeclared(detail)) {
        console.warn('[微信登录] 隐私保护指引未声明手机号接口:', detail);
        sheep.$helper.toast('隐私保护指引未声明手机号，请联系管理员配置');
      } else if (errMsg.includes('privacy')) {
        handlePrivacyError(detail);
      } else if (errMsg.includes('no permission') || errMsg.includes('access denied')) {
        sheep.$helper.toast('小程序未开通手机号快速验证权限');
      } else if (errMsg.includes('devtools') || errMsg.includes('not supported')) {
        sheep.$helper.toast('开发者工具不支持，请真机调试');
      } else {
        sheep.$helper.toast(`微信登录失败：${errMsg || '未知错误'}`);
      }
      return;
    }
    if (!detail.code) {
      console.warn('[微信登录] 未返回手机号 code:', detail);
      sheep.$helper.toast('未获取到手机号授权码，请升级微信后重试');
      return;
    }
    // 登录前必须先同意用户协议/隐私协议
    if (state.protocol !== true) {
      onWechatLoginTap();
      return;
    }
    const result = await sheep.$platform.useProvider().mobileLogin(e.detail);
    if (result) {
      await sheep.$store('user').getInfo();
      closeAuthModal();
      uni.$emit('auth:success');
    }
  };
</script>

<style lang="scss" scoped>
  .login-wrap {
    box-sizing: border-box;
    min-height: 720rpx;
    padding: 20rpx 48rpx 48rpx;
    background: #ffffff;
    font-family:
      -apple-system,
      BlinkMacSystemFont,
      'SF Pro Text',
      'PingFang SC',
      'Helvetica Neue',
      Arial,
      sans-serif;
    -webkit-font-smoothing: antialiased;
  }

  .sheet-grabber {
    width: 72rpx;
    height: 8rpx;
    margin: 0 auto 48rpx;
    border-radius: 4rpx;
    background: #d2d2d7;
  }

  .shake {
    animation: shake 0.05s linear 4 alternate;
  }

  @keyframes shake {
    from {
      transform: translateX(-10rpx);
    }
    to {
      transform: translateX(10rpx);
    }
  }

  /* 登录头部 */
  .wechat-login {
    padding-top: 8rpx;
  }

  .login-header {
    margin-bottom: 72rpx;
  }

  .login-title {
    font-size: 52rpx;
    font-weight: 700;
    line-height: 1.2;
    letter-spacing: -1rpx;
    color: #1d1d1f;
  }

  .login-subtitle {
    margin-top: 16rpx;
    font-size: 28rpx;
    line-height: 1.4;
    color: #86868b;
  }

  // 点击反馈，与班期详情页报名按钮一致
  .tap-hover {
    opacity: 0.6;
  }

  /* 主按钮：与班期详情页「报名」按钮格式一致 */
  .wechat-login-btn {
    display: flex;
    align-items: center;
    justify-content: center;
    box-sizing: border-box;
    width: 100%;
    height: 80rpx;
    line-height: 80rpx;
    padding: 0;
    font-size: 28rpx;
    color: #fff;
    background: linear-gradient(90deg, var(--ui-BG-Main), var(--ui-BG-Main-gradient));
    border-radius: 40rpx;
  }

  /* 协议区域：iOS 分组列表样式 */
  .protocol-section {
    margin-top: 56rpx;
  }

  .protocol-caption {
    margin-bottom: 20rpx;
    font-size: 24rpx;
    line-height: 1.4;
    color: #86868b;
    text-align: center;
  }

  .protocol-list {
    padding: 4rpx 28rpx;
    border-radius: 28rpx;
    background: #f5f5f7;
  }

  .protocol-item {
    display: flex;
    align-items: center;
    padding: 26rpx 0;
  }

  .protocol-item--divider {
    border-top: 1rpx solid rgba(60, 60, 67, 0.12);
  }

  .protocol-circle {
    display: flex;
    align-items: center;
    justify-content: center;
    flex-shrink: 0;
    box-sizing: border-box;
    width: 36rpx;
    height: 36rpx;
    margin-right: 20rpx;
    border: 2rpx solid #c7c7cc;
    border-radius: 50%;
    background: #ffffff;
    transition:
      background-color 0.15s ease,
      border-color 0.15s ease;
  }

  .protocol-circle.checked {
    border-color: #0071e3;
    background: #0071e3;
  }

  .protocol-circle.checked.refuse {
    border-color: #ff3b30;
    background: #ff3b30;
  }

  .protocol-check {
    font-size: 22rpx;
    line-height: 1;
    font-weight: 700;
    color: #ffffff;
  }

  .protocol-text {
    flex: 1;
    font-size: 26rpx;
    line-height: 1.5;
    color: #1d1d1f;
    word-break: break-all;
  }

  .protocol-link {
    color: #0071e3;
    font-weight: 500;
  }

  .safe-box {
    height: calc(constant(safe-area-inset-bottom) / 5 * 3);
    height: calc(env(safe-area-inset-bottom) / 5 * 3);
  }

  /* 微信隐私保护提示 */
  .privacy-dialog {
    box-sizing: border-box;
    width: 100%;
    padding: 8rpx 0 10rpx;
  }

  .privacy-title {
    margin-bottom: 24rpx;
    font-size: 40rpx;
    font-weight: 700;
    line-height: 1.25;
    letter-spacing: -0.5rpx;
    color: #1d1d1f;
    text-align: center;
  }

  .privacy-content {
    padding: 0 8rpx;
    font-size: 28rpx;
    line-height: 1.65;
    color: #6e6e73;
    text-align: center;
  }

  .privacy-link {
    color: #0071e3;
    font-weight: 500;
  }

  .privacy-actions {
    display: flex;
    justify-content: space-between;
    margin-top: 56rpx;
  }

  .privacy-btn {
    display: flex;
    flex: 1;
    align-items: center;
    justify-content: center;
    box-sizing: border-box;
    height: 96rpx;
    border-radius: 48rpx;
    font-size: 32rpx;
    font-weight: 600;
    line-height: normal;
  }

  .privacy-btn-refuse {
    margin-right: 20rpx;
    background: #f5f5f7;
    color: #1d1d1f;
  }

  .privacy-btn-agree {
    background: linear-gradient(90deg, var(--ui-BG-Main), var(--ui-BG-Main-gradient));
    color: #fff;
  }
</style>
