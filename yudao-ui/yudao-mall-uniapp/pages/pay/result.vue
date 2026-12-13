<!-- 支付结果页面 -->
<template>
  <s-layout :bgStyle="{ color: '#FFF' }" title="支付结果">
    <view class="pay-result-box ss-flex-col ss-row-center ss-col-center">
      <!-- 信息展示 -->
      <view class="pay-waiting ss-m-b-30" v-if="payResult === 'waiting'" />
      <image
        class="pay-img ss-m-b-30"
        v-if="payResult === 'success'"
        :src="sheep.$url.static('/static/img/shop/order/order_pay_success.gif')"
      />
      <image
        class="pay-img ss-m-b-30"
        v-if="['failed', 'closed'].includes(payResult)"
        :src="sheep.$url.static('/static/img/shop/order/order_paty_fail.gif')"
      />
      <view class="tip-text ss-m-b-30" v-if="payResult === 'success'">支付成功</view>
      <view class="tip-text ss-m-b-30" v-if="payResult === 'failed'">支付失败</view>
      <view class="tip-text ss-m-b-30" v-if="payResult === 'closed'">该订单已关闭</view>
      <view class="tip-text ss-m-b-30" v-if="payResult === 'waiting'">正在查询支付结果...</view>
      <view class="pay-total-num ss-flex" v-if="payResult === 'success'">
        <view>￥{{ fen2yuan(state.orderInfo.price) }}</view>
      </view>

      <!-- 操作区 -->
      <view class="btn-box ss-flex ss-row-center ss-m-t-50">
        <button class="back-btn ss-reset-button" @tap="sheep.$router.go('/pages/maritime/index')">
          返回首页
        </button>
        <button
          class="check-btn ss-reset-button"
          v-if="payResult === 'failed'"
          @tap="
            sheep.$router.redirect('/pages/pay/index', { id: state.id, orderType: state.orderType })
          "
        >
          重新支付
        </button>
        <button class="check-btn ss-reset-button" v-if="payResult === 'success'" @tap="onOrder">
          查看订单
        </button>
      </view>
    </view>

    <!-- 报名成功后展示企业微信联系二维码 -->
    <s-maritime-contact ref="contactRef" />
  </s-layout>
</template>

<script setup>
  import { onHide, onLoad, onShow, onUnload } from '@dcloudio/uni-app';
  import { computed, reactive, ref } from 'vue';
  import { isEmpty } from 'lodash-es';
  import sheep from '@/sheep';
  import PayOrderApi from '@/sheep/api/pay/order';
  import { fen2yuan } from '@/sheep/hooks/usePay';

  const state = reactive({
    id: 0, // 支付单号
    orderType: 'maritime', // 订单类型
    result: 'unpaid', // 支付状态
    orderInfo: {}, // 支付订单信息
    counter: 0, // 获取结果次数
  });
  let pollTimer = null;
  const contactRef = ref();
  let contactShown = false;

  function schedulePoll(callback, delay) {
    if (pollTimer) clearTimeout(pollTimer);
    pollTimer = setTimeout(callback, delay);
  }

  function clearPoll() {
    if (pollTimer) {
      clearTimeout(pollTimer);
      pollTimer = null;
    }
  }

  // 支付结果 result => payResult
  const payResult = computed(() => {
    if (state.result === 'unpaid') {
      return 'waiting';
    }
    if (state.result === 'paid') {
      return 'success';
    }
    if (state.result === 'failed') {
      return 'failed';
    }
    if (state.result === 'closed') {
      return 'closed';
    }
  });

  function showRepayModal() {
    if (state.result !== 'failed') return;
    uni.showModal({
      title: '确认支付',
      content: '未检测到您的支付结果,请确认您是否已经支付完成？',
      cancelText: '取消',
      confirmText: '我已支付',
      success: function (res) {
        if (res.confirm) {
          state.counter = 0;
          schedulePoll(() => {
            getOrderInfo(state.id);
          }, 100);
        }
      },
    });
  }

  // 获得订单信息
  async function getOrderInfo(id) {
    state.counter++;
    // 1. 加载订单信息
    let res;
    try {
      res = await PayOrderApi.getOrder(id, true);
    } catch (e) {
      if (state.counter < 5) {
        schedulePoll(() => getOrderInfo(id), 2000);
      } else {
        state.result = 'failed';
        showRepayModal();
      }
      return;
    }
    const { data, code } = res;
    if (code === 0) {
      state.orderInfo = data;
      if (!state.orderInfo || state.orderInfo.status === 30) {
        // 支付关闭
        state.result = 'closed';
        return;
      }
      if (state.orderInfo.status !== 0) {
        // 非待支付，可能是已支付，可能是已退款
        state.result = 'paid';
        if (state.orderInfo.status === 10) {
          showPaidContact();
        } else {
          showPaidModal();
        }
        return;
      }
    }
    // 2.1 情况三一：未支付，且轮询次数小于五次，则继续轮询
    if (state.counter < 5 && state.result === 'unpaid') {
      schedulePoll(() => {
        getOrderInfo(id);
      }, 2000);
    }
    // 2.2 情况二：超过五次检测才判断为支付失败
    if (state.counter >= 5) {
      state.result = 'failed';
      showRepayModal();
    }
  }

  /** 支付成功提示（非海员报名或未配置联系信息时使用） */
  function showPaidModal() {
    // #ifdef MP
    uni.showModal({
      title: '支付结果',
      showCancel: false, // 不要取消按钮
      content: '支付成功',
    });
    // #endif
  }

  /** 海员报名支付成功后弹出企业微信联系二维码 */
  function showPaidContact() {
    if (state.orderType !== 'maritime') {
      showPaidModal();
      return;
    }
    if (contactShown) {
      return;
    }
    contactShown = true;
    // 等支付成功页渲染完成后再弹窗，避免被页面初始化遮挡
    setTimeout(() => {
      contactRef.value
        ?.open({
          mode: 'qrcode',
          title: '报名成功',
          subtitle: '长按识别二维码，添加老师企业微信，获取开班通知',
        })
        .then((shown) => {
          // 未配置联系二维码时，保留原来的支付成功提示
          if (!shown) {
            showPaidModal();
          }
        });
    }, 300);
  }

  function onOrder() {
    sheep.$router.redirect('/pages/maritime-sub/enrollment-list');
  }

  onLoad(async (options) => {
    // 支付订单号
    if (options.id) {
      state.id = options.id;
    }
    // 订单类型
    if (options.orderType) {
      state.orderType = options.orderType;
    }

    // 支付结果传值过来是失败，则直接显示失败界面
    if (options.payState === 'fail') {
      state.result = 'failed';
    } else {
      // 轮询五次检测订单支付结果
      await getOrderInfo(state.id);
    }
  });

  onShow(() => {
    if (isEmpty(state.orderInfo)) {
      return;
    }
    getOrderInfo(state.id);
  });

  onHide(() => {
    clearPoll();
    state.result = 'unpaid';
    state.counter = 0;
  });

  onUnload(() => {
    clearPoll();
  });
</script>

<style lang="scss" scoped>
  @keyframes rotation {
    0% {
      transform: rotate(0deg);
    }

    100% {
      transform: rotate(360deg);
    }
  }

  .score-img {
    width: 36rpx;
    height: 36rpx;
    margin: 0 4rpx;
  }

  .pay-result-box {
    padding: 60rpx 0;

    .pay-waiting {
      margin-top: 20rpx;
      width: 60rpx;
      height: 60rpx;
      border: 10rpx solid rgb(233, 231, 231);
      border-bottom-color: rgb(204, 204, 204);
      border-radius: 50%;
      display: inline-block;
      // -webkit-animation: rotation 1s linear infinite;
      animation: rotation 1s linear infinite;
    }

    .pay-img {
      width: 130rpx;
      height: 130rpx;
    }

    .tip-text {
      font-size: 30rpx;
      font-weight: bold;
      color: #333333;
    }

    .pay-total-num {
      font-size: 36rpx;
      font-weight: 500;
      color: #333333;
      font-family: OPPOSANS;
    }

    .btn-box {
      width: 100%;

      .back-btn {
        width: 190rpx;
        height: 70rpx;
        font-size: 28rpx;
        border: 2rpx solid #dfdfdf;
        border-radius: 35rpx;
        font-weight: 400;
        color: #595959;
      }

      .check-btn {
        width: 190rpx;
        height: 70rpx;
        font-size: 28rpx;
        border: 2rpx solid #dfdfdf;
        border-radius: 35rpx;
        font-weight: 400;
        color: #595959;
        margin-left: 32rpx;
      }
    }

    .subscribe-box {
      .subscribe-img {
        width: 44rpx;
        height: 44rpx;
      }

      .subscribe-title {
        font-weight: 500;
        font-size: 32rpx;
        line-height: 36rpx;
        color: #434343;
      }

      .subscribe-start {
        color: var(--ui-BG-Main);
        font-weight: 700;
        font-size: 32rpx;
        line-height: 36rpx;
      }
    }
  }
</style>
