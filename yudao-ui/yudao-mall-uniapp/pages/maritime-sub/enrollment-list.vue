<!-- 我的报名 -->
<template>
  <s-layout title="我的报名" navbar="inner">
    <!-- 快捷入口 -->
    <view class="quick-nav ss-flex ss-m-20">
      <view class="nav-item ss-flex-1" @tap="sheep.$router.go('/pages/maritime/index')">
        <text class="cicon-search nav-icon" />
        <text class="ss-m-l-10">课程列表</text>
      </view>
    </view>

    <view class="ss-p-x-20 ss-p-t-20">
      <view
        v-for="item in state.list"
        :key="item.id"
        class="enroll-card ss-m-b-20 ss-p-30"
        @tap="goDetail(item.id)"
      >
        <view class="ss-flex ss-row-between ss-col-center">
          <view class="session-name ss-line-1">{{ item.sessionName || item.sessionCode }}</view>
          <view class="status-tag" :class="statusClass(item)">
            {{ statusText(item) }}
          </view>
        </view>
        <view class="meta-row ss-m-t-16" v-if="item.startDate">
          {{ item.startDate }} 开班<text v-if="item.city"> · {{ item.city }}</text>
        </view>
        <view class="meta-row ss-m-t-10">报名单号 {{ item.enrollmentNo }}</view>
        <view v-if="item.selectedOptionalFees?.length" class="selected-row ss-m-t-10">
          <text class="selected-text ss-line-2">已选：{{ selectedText(item) }}</text>
        </view>
        <view v-if="item.refundApplyStatus" class="refund-row ss-flex ss-col-center ss-m-t-10">
          <text class="refund-label">退费</text>
          <text class="refund-status" :class="refundClass(item.refundApplyStatus)">
            {{ refundText(item.refundApplyStatus) }}
          </text>
          <text v-if="item.refundAmount" class="refund-amount">
            ¥{{ Number(item.refundAmount).toFixed(2) }}
          </text>
        </view>
        <view
          v-if="Number(item.balanceDiscountAmount || 0) > 0"
          class="refund-row ss-flex ss-col-center ss-m-t-10"
        >
          <text class="refund-label">尾款优惠</text>
          <text class="refund-status tag-success">
            -¥{{ Number(item.balanceDiscountAmount).toFixed(2) }}
          </text>
        </view>
        <view class="ss-flex ss-row-between ss-col-center ss-m-t-16">
          <text class="time-text">{{
            sheep.$helper.timeFormat(item.createTime, 'yyyy-mm-dd hh:MM')
          }}</text>
          <text class="deposit-num">
            {{ item.fullPayment ? '全款' : '定金' }} ¥{{
              Number(
                (item.fullPayment ? item.totalAmount : item.depositAmountSnapshot) || 0,
              ).toFixed(2)
            }}
          </text>
        </view>
      </view>
    </view>

    <s-empty
      v-if="!state.loading && state.list.length === 0"
      text="暂无报名记录"
      icon="/static/data-empty.png"
    >
      <button
        class="ss-reset-button go-course-btn"
        @tap="sheep.$router.go('/pages/maritime/index')"
      >
        去看看课程
      </button>
    </s-empty>
  </s-layout>
</template>

<script setup>
  import { reactive } from 'vue';
  import { onLoad, onPullDownRefresh } from '@dcloudio/uni-app';
  import sheep from '@/sheep';
  import EnrollmentApi from '@/sheep/api/maritime/enrollment';

  const state = reactive({
    loading: false,
    list: [],
  });

  const STATUS_TEXT = {
    PENDING_DEPOSIT: '待付定金',
    DEPOSITED: '已付定金',
    PAID_OFF: '已付清/待开班',
    MANUAL_PROCESSING: '人工处理',
    COMPLETED: '已完成',
    CANCELLED: '已取消',
  };

  function statusText(item) {
    if (item.fullPayment) {
      if (item.enrollmentStatus === 'PENDING_DEPOSIT') return '待付全款';
      if (item.enrollmentStatus === 'PAID_OFF') return '已付全款/待开班';
    }
    return STATUS_TEXT[item.enrollmentStatus] || item.enrollmentStatus;
  }

  function statusClass(item) {
    const status = item.enrollmentStatus;
    if (['PENDING_DEPOSIT', 'MANUAL_PROCESSING'].includes(status)) return 'tag-warning';
    if (status === 'CANCELLED') return 'tag-default';
    if (status === 'COMPLETED') return 'tag-success';
    return 'tag-primary';
  }

  const REFUND_STATUS_TEXT = {
    PENDING: '审核中',
    APPROVED: '退款中',
    REFUNDED: '已退款',
    REJECTED: '已拒绝',
  };

  function refundText(status) {
    return REFUND_STATUS_TEXT[status] || status;
  }

  function refundClass(status) {
    if (status === 'REFUNDED') return 'tag-success';
    if (status === 'REJECTED') return 'tag-default';
    return 'tag-warning';
  }

  function periodLabel(period) {
    if (period === 'AM') return '上午';
    if (period === 'PM') return '下午';
    return '全天';
  }

  function selectedText(item) {
    return (item.selectedOptionalFees || [])
      .map((fee) => {
        const start = fee.date ? fee.date.slice(5) : '';
        const dateText = fee.endDate ? `${start}~${fee.endDate.slice(5)}` : start;
        return `${fee.code} ${dateText} ${periodLabel(fee.period)}`;
      })
      .join('、');
  }

  async function getList() {
    state.loading = true;
    try {
      const { code, data } = await EnrollmentApi.getMyEnrollments();
      if (code !== 0) return;
      state.list = data || [];
    } catch (e) {
      // 请求层已提示，保留旧列表
    } finally {
      state.loading = false;
      uni.stopPullDownRefresh();
    }
  }

  function goDetail(id) {
    sheep.$router.go('/pages/maritime-sub/enrollment-detail', { id });
  }

  onLoad(() => {
    getList();
  });

  onPullDownRefresh(() => {
    getList();
  });
</script>

<style lang="scss" scoped>
  .quick-nav {
    background: #fff;
    border-radius: 16rpx;
    padding: 24rpx 0;
  }

  .nav-item {
    justify-content: center;
    align-items: center;
    font-size: 26rpx;
    color: #333;
  }

  .nav-icon {
    color: var(--ui-BG-Main);
    font-size: 32rpx;
  }

  .enroll-card {
    background: #fff;
    border-radius: 16rpx;
  }

  .session-name {
    font-size: 28rpx;
    font-weight: 600;
    color: #222;
    max-width: 480rpx;
  }

  .status-tag {
    font-size: 22rpx;
    padding: 4rpx 14rpx;
    border-radius: 8rpx;
    flex-shrink: 0;
  }

  .tag-warning {
    color: #ff9900;
    background: rgba(255, 153, 0, 0.1);
  }

  .tag-primary {
    color: var(--ui-BG-Main);
    background: rgba(255, 90, 95, 0.1);
  }

  .tag-success {
    color: #19be6b;
    background: rgba(25, 190, 107, 0.1);
  }

  .tag-default {
    color: #999;
    background: #f5f5f5;
  }

  .refund-row {
    gap: 12rpx;
  }

  .refund-label {
    color: #999;
    font-size: 22rpx;
  }

  .refund-status {
    padding: 2rpx 10rpx;
    font-size: 22rpx;
    border-radius: 6rpx;
  }

  .refund-amount {
    color: #f83528;
    font-size: 24rpx;
    font-weight: 600;
  }

  .meta-row {
    font-size: 24rpx;
    color: #999;
  }

  .selected-row {
    padding: 10rpx 16rpx;
    background: #f7f8fa;
    border-radius: 8rpx;
  }

  .selected-text {
    font-size: 22rpx;
    color: #666;
    line-height: 1.5;
  }

  .time-text {
    font-size: 22rpx;
    color: #bbb;
  }

  .deposit-num {
    font-size: 26rpx;
    color: #f83528;
    font-weight: 500;
  }

  .go-course-btn {
    margin-top: 30rpx;
    width: 300rpx;
    height: 76rpx;
    line-height: 76rpx;
    font-size: 26rpx;
    color: #fff;
    background: linear-gradient(90deg, var(--ui-BG-Main), var(--ui-BG-Main-gradient));
    border-radius: 38rpx;
  }
</style>
