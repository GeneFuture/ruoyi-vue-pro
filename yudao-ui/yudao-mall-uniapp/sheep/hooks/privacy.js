import { reactive } from 'vue';

// 微信官方隐私保护指引授权全局状态
export const privacyState = reactive({
  visible: false,
  contractName: '',
});

// 被微信拦截的隐私接口调用的 resolve，同意/拒绝后调用以恢复/终止该调用
let pendingResolve = null;
let initialized = false;

function loadPrivacyContractName() {
  // #ifdef MP-WEIXIN
  if (typeof wx !== 'undefined' && typeof wx.getPrivacySetting === 'function') {
    wx.getPrivacySetting({
      success: (res) => {
        privacyState.contractName = res.privacyContractName || '';
      },
    });
  }
  // #endif
}

/**
 * 在 App onLaunch 中调用一次，全局注册微信隐私授权监听。
 * 不要放在页面组件里 onMounted/onUnmounted 注册注销，否则页面切换时容易把监听注销掉。
 */
export function initPrivacyAuthorization() {
  // #ifdef MP-WEIXIN
  if (initialized) return;
  initialized = true;
  if (typeof wx !== 'undefined' && typeof wx.onNeedPrivacyAuthorization === 'function') {
    wx.onNeedPrivacyAuthorization((resolve) => {
      pendingResolve = resolve;
      privacyState.visible = true;
      loadPrivacyContractName();
    });
  }
  // #endif
}

// 兜底：未注册/未触发 onNeedPrivacyAuthorization 时直接展示隐私授权面板
export function showPrivacyDialog() {
  privacyState.visible = true;
  loadPrivacyContractName();
}

/**
 * 主动触发微信隐私授权流程（需在用户点击事件中调用）。
 * 会触发 onNeedPrivacyAuthorization，由用户点击 agreePrivacyAuthorization 按钮后调用 resolve，
 * 这样微信才会真正记录用户已同意隐私保护指引。
 */
export function requestPrivacyAuthorization() {
  // #ifdef MP-WEIXIN
  if (typeof wx !== 'undefined' && typeof wx.requirePrivacyAuthorize === 'function') {
    wx.requirePrivacyAuthorize({
      success: () => {
        // 兜底流程中原来的 getPhoneNumber 调用已结束，需要用户再次点击登录按钮
        uni.showToast({
          title: '已同意，请再次点击登录',
          icon: 'none',
        });
      },
      fail: (err) => {
        console.warn('[微信隐私] 请求隐私授权失败:', err);
      },
    });
    return;
  }
  // #endif
  showPrivacyDialog();
}

// 打开微信官方隐私保护指引页面
export function openPrivacyContract() {
  // #ifdef MP-WEIXIN
  if (typeof wx !== 'undefined' && typeof wx.openPrivacyContract === 'function') {
    wx.openPrivacyContract({
      fail: (err) => {
        console.warn('[微信隐私] 打开隐私保护指引失败:', err);
      },
    });
  }
  // #endif
}

/**
 * 同意隐私保护指引
 * @returns {boolean} 是否恢复了被拦截的隐私接口调用
 */
export function agreePrivacy() {
  privacyState.visible = false;
  if (!pendingResolve) {
    return false;
  }
  const resolve = pendingResolve;
  pendingResolve = null;
  // buttonId 必须与实际点击的按钮 id 一致
  resolve({ buttonId: 'privacy-agree-btn', event: 'agree' });
  return true;
}

// 拒绝隐私保护指引
export function disagreePrivacy() {
  privacyState.visible = false;
  if (!pendingResolve) {
    return;
  }
  const resolve = pendingResolve;
  pendingResolve = null;
  resolve({ event: 'disagree' });
}
