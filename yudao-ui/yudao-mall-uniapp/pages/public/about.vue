<!-- 关于我们（小程序内置静态页，不依赖后端文章接口） -->
<template>
  <s-layout title="关于我们" navbar="inner">
    <view class="about-wrap">
      <view class="about-title">海员培训平台</view>
      <view class="about-desc">
        海员培训平台为船员提供课程浏览、开班查询、在线报名、支付、退费及消息通知等服务。
        我们致力于让培训报名更简单、信息更透明。
      </view>
      <view class="about-desc">
        如对课程、报名、支付或退费有任何疑问，可通过以下方式联系我们：
      </view>
      <view class="about-contact">
        <view>运营主体：{{ legal.operator }}</view>
        <view>注册地址：{{ legal.address }}</view>
        <view>客服电话：{{ legal.contactPhone }}</view>
        <view>联系邮箱：{{ legal.contactEmail }}</view>
      </view>
    </view>
  </s-layout>
</template>

<script setup>
  import legal from '@/sheep/config/legal';

  defineOptions({ name: 'AboutUs' });
</script>

<style lang="scss" scoped>
  .about-wrap {
    padding: 40rpx 30rpx;
    background: #fff;
    font-size: 28rpx;
    line-height: 1.8;
    color: #333;
  }

  .about-title {
    margin-bottom: 24rpx;
    font-size: 36rpx;
    font-weight: 600;
    color: #222;
  }

  .about-desc {
    margin-bottom: 20rpx;
    color: #666;
  }

  .about-contact {
    margin-top: 24rpx;
    padding: 24rpx;
    background: #f7f8fa;
    border-radius: 16rpx;
    color: #666;
  }
</style>
