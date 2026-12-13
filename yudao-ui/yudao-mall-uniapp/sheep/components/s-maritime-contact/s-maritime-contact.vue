<!--
  海员联系弹窗
  - mode=customer-service：优先一键打开企业微信「微信客服」；失败时降级展示联系二维码
  - mode=qrcode：直接展示联系二维码（报名成功使用）
-->
<template>
  <su-popup :show="visible" type="center" round="16" :showClose="true" @close="close">
    <view class="contact-popup ss-flex-col ss-col-center">
      <view class="contact-title">{{ title }}</view>
      <view v-if="subtitle" class="contact-subtitle">{{ subtitle }}</view>

      <image
        v-if="config.contactQrCodeUrl"
        class="contact-qr"
        :src="config.contactQrCodeUrl"
        mode="widthFix"
        :show-menu-by-longpress="true"
        @tap="previewQr"
      />
      <view v-if="config.contactQrCodeUrl" class="contact-tip">长按识别二维码，添加老师企业微信</view>

      <view v-if="!config.contactQrCodeUrl && !canCustomerService" class="contact-empty">
        客服信息配置中，请稍后再试
      </view>

      <button
        v-if="showCustomerServiceButton"
        class="contact-btn ss-reset-button"
        @tap="clickCustomerService"
      >
        一键联系客服
      </button>
      <button class="contact-close ss-reset-button" @tap="close">我知道了</button>
    </view>
  </su-popup>
</template>

<script setup>
  import { computed, onMounted, reactive, ref } from 'vue';
  import ContactApi from '@/sheep/api/maritime/contact';

  const CONFIG_CACHE_TTL = 5 * 60 * 1000;
  const config = reactive({
    customerServiceCorpId: '',
    customerServiceUrl: '',
    contactQrCodeUrl: '',
  });
  const visible = ref(false);
  const mode = ref('qrcode');
  const title = ref('报名成功');
  const subtitle = ref('长按识别二维码，添加老师企业微信，获取开班通知');

  let cachedAt = 0;
  let loadingPromise = null;

  const canCustomerService = computed(() => {
    // #ifdef MP-WEIXIN
    return !!(
      config.customerServiceCorpId &&
      config.customerServiceUrl &&
      typeof wx !== 'undefined' &&
      wx.openCustomerServiceChat
    );
    // #endif
    return false;
  });

  const hasContactConfig = computed(
    () =>
      !!config.contactQrCodeUrl ||
      !!(config.customerServiceCorpId && config.customerServiceUrl),
  );

  // 报名成功优先展示二维码；「我的-联系客服」入口优先一键会话，失败时展示二维码
  // 只配置了微信客服、没有二维码时，报名成功弹窗也提供一键客服入口
  const showCustomerServiceButton = computed(
    () =>
      canCustomerService.value &&
      (mode.value === 'customer-service' || !config.contactQrCodeUrl),
  );

  async function loadConfig(force = false) {
    if (!force && cachedAt && Date.now() - cachedAt < CONFIG_CACHE_TTL) {
      return config;
    }
    if (loadingPromise) {
      return loadingPromise;
    }
    loadingPromise = ContactApi.getConfig()
      .then((res) => {
        if (res.code === 0 && res.data) {
          Object.assign(config, res.data);
        }
        cachedAt = Date.now();
        return config;
      })
      .catch((e) => {
        console.warn('[s-maritime-contact] 获取联系配置失败', e);
        return config;
      })
      .finally(() => {
        loadingPromise = null;
      });
    return loadingPromise;
  }

  /**
   * 打开联系弹窗 / 一键客服
   *
   * @param {Object} options { mode: 'qrcode' | 'customer-service', title, subtitle }
   * @returns {Promise<boolean>} 是否有可展示的联系方式
   */
  function open(options = {}) {
    mode.value = options.mode === 'customer-service' ? 'customer-service' : 'qrcode';
    title.value = options.title || (mode.value === 'customer-service' ? '联系客服' : '报名成功');
    subtitle.value =
      options.subtitle ||
      (mode.value === 'customer-service'
        ? '添加老师企业微信，有问题随时沟通'
        : '长按识别二维码，添加老师企业微信，获取开班通知');

    logOpenState();

    // 配置已预加载时，直接调起微信客服，避免异步请求丢失用户手势
    if (mode.value === 'customer-service' && canCustomerService.value) {
      openCustomerServiceChat();
      return Promise.resolve(true);
    }

    // 需要的配置缺失时强制刷新，避免后台刚配置完被 5 分钟缓存挡住
    const needRefresh =
      mode.value === 'customer-service' ? !canCustomerService.value : !config.contactQrCodeUrl;
    return loadConfig(needRefresh).then(() => {
      logOpenState();
      if (mode.value === 'customer-service' && canCustomerService.value) {
        openCustomerServiceChat();
        return true;
      }
      if (!hasContactConfig.value) {
        if (mode.value === 'customer-service') {
          uni.showToast({ title: '客服暂未配置，请稍后再试', icon: 'none' });
        }
        return false;
      }
      visible.value = true;
      return true;
    });
  }

  function hasCustomerServiceApi() {
    // #ifdef MP-WEIXIN
    return typeof wx !== 'undefined' && !!wx.openCustomerServiceChat;
    // #endif
    return false;
  }

  /** 排查用：只输出布尔值，不输出 corpId / 客服链接内容 */
  function logOpenState() {
    console.log('[s-maritime-contact] open state', {
      mode: mode.value,
      hasCorpId: !!config.customerServiceCorpId,
      hasServiceUrl: !!config.customerServiceUrl,
      hasQrCode: !!config.contactQrCodeUrl,
      hasCustomerServiceApi: hasCustomerServiceApi(),
      canCustomerService: canCustomerService.value,
    });
  }

  function clickCustomerService() {
    if (!canCustomerService.value) {
      return;
    }
    openCustomerServiceChat();
  }

  function openCustomerServiceChat() {
    // #ifdef MP-WEIXIN
    if (!canCustomerService.value) {
      visible.value = true;
      return;
    }
    wx.openCustomerServiceChat({
      corpId: config.customerServiceCorpId,
      extInfo: {
        url: config.customerServiceUrl,
      },
      success: () => {
        visible.value = false;
      },
      fail: (err) => {
        console.error('[s-maritime-contact] 打开微信客服失败，降级展示二维码', err);
        uni.showToast({
          title: (err && err.errMsg) || '打开微信客服失败，请长按识别二维码',
          icon: 'none',
          duration: 3000,
        });
        visible.value = true;
      },
    });
    // #endif
    // #ifndef MP-WEIXIN
    visible.value = true;
    // #endif
  }

  function previewQr() {
    if (!config.contactQrCodeUrl) {
      return;
    }
    uni.previewImage({ urls: [config.contactQrCodeUrl] });
  }

  function close() {
    visible.value = false;
  }

  // 页面加载时预取配置，保证点击「联系客服」时能同步调起微信客服
  onMounted(() => {
    loadConfig();
  });

  defineExpose({ open, close, loadConfig });
</script>

<style lang="scss" scoped>
  .contact-popup {
    width: 600rpx;
    padding: 50rpx 36rpx 36rpx;
  }

  .contact-title {
    font-size: 36rpx;
    font-weight: 600;
    color: #12161f;
    line-height: 50rpx;
  }

  .contact-subtitle {
    margin-top: 12rpx;
    font-size: 26rpx;
    color: #5b6472;
    line-height: 38rpx;
    text-align: center;
  }

  .contact-qr {
    width: 380rpx;
    margin-top: 30rpx;
    border-radius: 12rpx;
  }

  .contact-tip {
    margin-top: 18rpx;
    font-size: 24rpx;
    color: #8a93a3;
    text-align: center;
  }

  .contact-empty {
    margin-top: 40rpx;
    font-size: 26rpx;
    color: #8a93a3;
    text-align: center;
  }

  .contact-btn {
    width: 100%;
    height: 84rpx;
    line-height: 84rpx;
    margin-top: 36rpx;
    border-radius: 42rpx;
    background: linear-gradient(90deg, var(--ui-BG-Main), var(--ui-BG-Main-gradient));
    color: #fff;
    font-size: 30rpx;
  }

  .contact-close {
    width: 100%;
    height: 80rpx;
    line-height: 80rpx;
    margin-top: 20rpx;
    border-radius: 40rpx;
    background: #f2f4f7;
    color: #5b6472;
    font-size: 28rpx;
  }
</style>
