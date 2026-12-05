<!-- 合格证更新报名
     一个入口选 1–3 个证书，每个证书选一个日期，合并生成一张全款订单。 -->
<template>
  <s-layout title="合格证更新" navbar="inner">
    <view class="page">
      <!-- 月班信息 -->
      <view class="hero">
        <text class="hero-title">{{ session.title || '合格证更新' }}</text>
        <text v-if="session.startDate" class="hero-sub">
          {{ session.startDate }} ~ {{ session.endDate }} · 剩余
          {{ session.remainingCount ?? 0 }} 单
        </text>
        <view v-if="state.batches.length > 1" class="batch-row">
          <text class="batch-label">切换批次</text>
          <picker mode="selector" :range="batchLabels" @change="onBatchChange">
            <text class="batch-current">{{ currentBatchLabel }} ›</text>
          </picker>
        </view>
      </view>

      <view v-if="state.loading" class="loading">加载中...</view>

      <template v-else-if="items.length">
        <!-- 学员信息提示 -->
        <view v-if="!studentInfoComplete" class="student-tip" @tap="goStudentInfo">
          报名需要完整的姓名、身份证号和手机号，去完善 ›
        </view>

        <!-- 课程简介 -->
        <view v-if="courseBlocks.length" class="info-card">
          <view class="info-title">课程简介</view>
          <view v-for="block in courseBlocks" :key="block.code" class="course-block">
            <view class="course-head">
              <text class="course-code">{{ block.code }}</text>
              <text class="course-name">{{ block.name }}</text>
            </view>
            <view v-if="block.description" class="rich-content">
              <mp-html :content="block.description" :tag-style="RICH_TAG_STYLE" />
            </view>
          </view>
        </view>

        <!-- 报名条件 -->
        <view v-if="conditionItems.length" class="info-card">
          <view class="info-title">报名条件</view>
          <view v-for="(condition, index) in conditionItems" :key="index" class="condition-row">
            <text class="condition-index">{{ index + 1 }}</text>
            <text class="condition-text">{{ condition }}</text>
          </view>
        </view>

        <!-- 学校信息：名称右侧「详情」下滑弹出学校概况/教学/住宿 -->
        <view v-if="hasCampus" class="venue-card">
          <view class="venue-head">
            <text v-if="venue.campusName" class="venue-name">{{ venue.campusName }}</text>
            <text v-if="hasVenueDetail" class="venue-detail-link" @tap="venueDetailVisible = true">
              详情 ›
            </text>
          </view>
          <view v-if="addressText" class="venue-row" hover-class="tap-hover" @tap="copyAddress">
            <text class="venue-row-label">地址</text>
            <text class="venue-row-value">{{ addressText }}</text>
            <text class="venue-row-hint">复制</text>
          </view>
          <view v-if="hasCoordinate" class="venue-row" hover-class="tap-hover" @tap="openLocation">
            <text class="venue-row-label">位置</text>
            <text class="venue-row-value">在地图中查看</text>
            <text class="venue-row-hint">导航</text>
          </view>
          <view
            v-if="venue.contactPhone"
            class="venue-row"
            hover-class="tap-hover"
            @tap="callCampus"
          >
            <text class="venue-row-label">电话</text>
            <text class="venue-row-value">{{ venue.contactPhone }}</text>
            <text class="venue-row-hint">拨打</text>
          </view>
        </view>

        <!-- 学费展示：按证书列价，无需下拉选择 -->
        <view class="info-card">
          <view class="info-title">学费</view>
          <view v-for="item in items" :key="item.code" class="fee-row">
            <text class="fee-code">{{ item.code }}</text>
            <text class="fee-name">{{ item.name }}</text>
            <text v-if="selectedFor(item)" class="fee-selected">
              {{ selectionText(selectedFor(item)) }}
            </text>
            <text class="fee-amount">¥{{ yuan(item.amount) }}</text>
          </view>
          <view class="fee-total">
            <text class="fee-total-label">按所选证书合计</text>
            <text class="fee-total-amount">¥{{ yuan(totalAmount) }}</text>
          </view>
          <text class="fee-tip">点「提交订单」选择上课日期，确认后提交</text>
        </view>

        <!-- 退费说明 -->
        <view v-if="refundPolicyText" class="info-card">
          <view class="info-title">退费说明</view>
          <text class="policy-text">{{ refundPolicyText }}</text>
        </view>

        <view class="bottom-space" />

        <!-- 底部提交栏 -->
        <su-fixed bottom placeholder bg="bg-white">
          <view class="foot-box ss-flex ss-col-center ss-p-x-30 ss-p-y-16">
            <view class="foot-price-box ss-flex-1">
              <text class="foot-price">¥{{ yuan(totalAmount) }}</text>
              <text class="foot-label">合计</text>
            </view>
            <button
              class="ss-reset-button submit-btn"
              :disabled="state.submitting"
              @tap="openDatePanel()"
            >
              {{ state.submitting ? '提交中...' : '提交订单' }}
            </button>
          </view>
        </su-fixed>
      </template>

      <view v-else-if="!state.loading && state.loadError" class="load-error" @tap="loadCurrent">
        加载失败，点击重试
      </view>

      <s-empty
        v-else-if="!state.loading"
        :text="state.emptyMsg || '暂无可报名的证书日期'"
        icon="/static/data-empty.png"
      />
    </view>

    <!-- 日期选择：点「提交订单」后从底部弹出 -->
    <su-popup
      :show="datePanelVisible"
      round="10"
      :showClose="true"
      @close="datePanelVisible = false"
    >
      <view class="date-panel">
        <view class="date-panel-title">选择上课日期</view>
        <scroll-view scroll-y class="date-panel-scroll" :scroll-into-view="dateScrollTarget">
          <!-- 同周建议 -->
          <view
            v-if="items.length > 1"
            class="week-tip"
            :class="selectedWeeks.length > 1 ? 'is-warning' : allSameWeek ? 'is-ok' : ''"
          >
            <view class="week-tip-text">
              <template v-if="selectedWeeks.length > 1">
                当前所选日期跨了 {{ selectedWeeks.length }} 周（{{
                  selectedWeekLabels
                }}），建议调整到同一周，减少交通/住宿往返。
              </template>
              <template v-else-if="allSameWeek">
                已选在同一周（{{ weekLabel(selectedWeeks[0]) }}），往返更方便。
              </template>
              <template v-else>
                建议 Z01/Z02/Z04 选在同一周（周一~周日）完成，减少交通/住宿往返。
                <text v-if="!selectedWeeks.length && recommendedWeek">
                  最早可选：{{ weekLabel(recommendedWeek) }} 当周。
                </text>
              </template>
            </view>
            <button
              v-if="!allSameWeek"
              class="ss-reset-button week-tip-btn"
              :disabled="!recommendedWeek"
              @tap="applyWeekRecommendation"
            >
              {{ selectedWeeks.length > 1 ? '改到同一周' : '一键选同周' }}
            </button>
          </view>

          <view
            v-for="item in items"
            :id="'date-block-' + item.code"
            :key="item.code"
            class="date-block"
            :class="{ 'is-focus': panelFocusCode === item.code }"
          >
            <view class="date-block-head">
              <text class="date-block-code">{{ item.code }}</text>
              <text class="date-block-name">{{ item.name }}</text>
              <text class="date-block-price">¥{{ yuan(item.amount) }}</text>
            </view>
            <view class="date-list">
              <view
                v-for="option in item.dateOptions"
                :key="option.date + option.period"
                class="date-chip"
                :class="{ active: isSelected(item.code, option) }"
                @tap="selectDate(item, option)"
              >
                <text class="date-main">{{ option.date.slice(5) }}</text>
                <text class="date-sub">
                  {{ weekday(option.date) }} {{ periodLabel(option.period) }}
                </text>
              </view>
            </view>
            <text v-if="!selectedFor(item)" class="date-block-hint">
              点击日期选择，再点一次取消{{ item.code === 'Z01' ? '；周四/周五自动成对' : '' }}
            </text>
          </view>
        </scroll-view>
        <view class="consent-row ss-flex ss-m-x-30 ss-m-b-10" @tap="state.agree = !state.agree">
          <text
            :class="state.agree ? 'cicon-check-round agree-checked' : 'cicon-circle'"
            class="agree-icon"
          />
          <view class="consent-text ss-m-l-10">
            我已阅读并同意
            <text class="agreement-link" @tap.stop="openAgreement('user')">《用户服务协议》</text>
            和
            <text class="agreement-link" @tap.stop="openAgreement('privacy')">《隐私政策》</text>
          </view>
        </view>
        <view class="date-panel-foot">
          <view class="foot-price-box ss-flex-1">
            <text class="foot-price">¥{{ yuan(totalAmount) }}</text>
            <text class="foot-label">合计</text>
          </view>
          <button
            class="ss-reset-button submit-btn"
            :disabled="!canSubmit || state.submitting"
            @tap="submit"
          >
            {{ state.submitting ? '提交中...' : '确认并提交' }}
          </button>
        </view>
      </view>
    </su-popup>

    <!-- 学校详细：点击「详情」从底部滑出 -->
    <su-popup
      :show="venueDetailVisible"
      round="10"
      :showClose="true"
      @close="venueDetailVisible = false"
    >
      <view class="venue-detail-panel">
        <view class="venue-detail-title">{{ venue.campusName || '学校信息' }}</view>
        <scroll-view scroll-y class="venue-detail-scroll">
          <view v-if="campusIntroContent" class="detail-section">
            <view class="detail-section-title">学校概况</view>
            <mp-html :content="campusIntroContent" :tag-style="RICH_TAG_STYLE" />
          </view>
          <view v-if="classroomContent" class="detail-section">
            <view class="detail-section-title">教学条件</view>
            <mp-html :content="classroomContent" :tag-style="RICH_TAG_STYLE" />
          </view>
          <view v-if="accommodationContent" class="detail-section">
            <view class="detail-section-title">住宿条件</view>
            <mp-html :content="accommodationContent" :tag-style="RICH_TAG_STYLE" />
          </view>
        </scroll-view>
      </view>
    </su-popup>
  </s-layout>
</template>

<script setup>
  import { computed, nextTick, reactive, ref } from 'vue';
  import { onLoad, onShow } from '@dcloudio/uni-app';
  import sheep from '@/sheep';
  import CertUpdateApi from '@/sheep/api/maritime/certUpdate';
  import EnrollmentApi from '@/sheep/api/maritime/enrollment';
  import StudentInfoApi from '@/sheep/api/maritime/studentInfo';
  import {
    RICH_TAG_STYLE,
    fullAddress,
    normalizeRichText,
    parseConditionItems,
    yuan,
  } from '@/utils/maritime';

  const ID_CARD_RE = /^[1-9]\d{5}(18|19|20)\d{2}(0[1-9]|1[0-2])(0[1-9]|[12]\d|3[01])\d{3}[0-9Xx]$/;
  const PHONE_RE = /^1[3-9]\d{9}$/;
  const WEEKDAYS = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];

  const state = reactive({
    loading: true,
    session: {},
    batches: [],
    batchId: null,
    selected: {}, // code -> { date, period }
    studentInfo: {},
    submitting: false,
    agree: false,
    presetCode: '',
    initialId: null,
    loadError: false,
    emptyMsg: '',
  });

  const session = computed(() => state.session || {});
  const items = computed(() => state.session.items || []);
  const venue = computed(() => state.session.venue || {});
  const addressText = computed(() => fullAddress(venue.value));

  /** 经纬度必须成对才可用于导航，只配了一个视为未配置 */
  const hasCoordinate = computed(
    () =>
      Number.isFinite(toCoordinate(venue.value.latitude)) &&
      Number.isFinite(toCoordinate(venue.value.longitude)),
  );

  const hasCampus = computed(
    () =>
      hasCoordinate.value ||
      !!addressText.value ||
      ['campusName', 'contactPhone'].some((key) => String(venue.value[key] ?? '').trim()),
  );

  /** 学校详细（富文本）：点击学校卡片右上角「详情」从底部滑出 */
  const campusIntroContent = computed(() => normalizeRichText(venue.value.campusIntro));
  const classroomContent = computed(() => normalizeRichText(venue.value.classroomIntro));
  const accommodationContent = computed(() => normalizeRichText(venue.value.accommodationIntro));
  const venueDetailVisible = ref(false);
  const hasVenueDetail = computed(
    () => !!(campusIntroContent.value || classroomContent.value || accommodationContent.value),
  );

  /** 日期选择面板：点「提交订单」或证书卡片里的「选择」时从底部弹出 */
  const datePanelVisible = ref(false);
  const panelFocusCode = ref('');
  const dateScrollTarget = ref('');

  function selectedFor(item) {
    return state.selected[item.code];
  }

  async function openDatePanel(code) {
    panelFocusCode.value = code || '';
    dateScrollTarget.value = '';
    datePanelVisible.value = true;
    if (code) {
      await nextTick();
      dateScrollTarget.value = `date-block-${code}`;
    }
  }

  /**
   * 课程简介富文本自带「课程简介」小标题，和区块标题重复，展示时去掉；
   * 课程名里的（Z01）和左侧代号重复，标题优先用证书名称。
   */
  function stripLeadingTitle(html) {
    return String(html || '').replace(/^\s*<h[1-6][^>]*>\s*课程简介\s*<\/h[1-6]>/i, '');
  }

  /** 每个证书关联的课程信息：封面、简介 */
  const courseBlocks = computed(() =>
    items.value
      .map((item) => ({
        code: item.code,
        name: item.name,
        course: item.course || {},
        description: stripLeadingTitle(normalizeRichText(item.course?.description)),
      }))
      .filter((block) => block.course.id && block.description),
  );

  /** 报名条件：合并各证书的条件并去重 */
  const conditionItems = computed(() => {
    const seen = new Set();
    const result = [];
    for (const item of items.value) {
      for (const condition of parseConditionItems(item.course?.enrollmentConditionText)) {
        if (!seen.has(condition)) {
          seen.add(condition);
          result.push(condition);
        }
      }
    }
    return result;
  });

  /** 退费说明：后台可配置，未配置时使用默认文案 */
  const DEFAULT_REFUND_POLICY = '开班前可申请退费，开班后不支持退费。具体以培训机构通知为准。';
  const refundPolicyText = computed(
    () => String(state.session.refundPolicyText || '').trim() || DEFAULT_REFUND_POLICY,
  );

  const batchLabels = computed(() =>
    state.batches.map((batch) => `${batch.title}（${batch.startDate}~${batch.endDate}）`),
  );
  const currentBatchLabel = computed(() => {
    const batch = state.batches.find((item) => item.id === state.batchId);
    return batch ? batch.title : '选择批次';
  });

  const studentInfoComplete = computed(
    () => !!(state.studentInfo.realName && state.studentInfo.idCard && state.studentInfo.phone),
  );

  const selectedItems = computed(() => {
    const result = [];
    for (const item of items.value) {
      const selected = state.selected[item.code];
      if (!selected) continue;
      const option = (item.dateOptions || []).find(
        (opt) => opt.date === selected.date && opt.period === selected.period,
      );
      if (!option) continue;
      result.push({
        code: item.code,
        name: item.name,
        amount: item.amount,
        date: selected.date,
        endDate: selected.endDate,
        period: selected.period,
      });
    }
    return result;
  });

  const totalAmount = computed(() =>
    selectedItems.value.reduce((sum, item) => sum + Number(item.amount || 0), 0),
  );
  const canSubmit = computed(() => selectedItems.value.length > 0);

  function weekday(date) {
    const value = new Date(`${date}T00:00:00`).getDay();
    return WEEKDAYS[value] || '';
  }

  /** 后端经纬度是 BigDecimal，序列化后可能是字符串，转数字后再交给地图；非法值返回 NaN */
  function toCoordinate(value) {
    if (value === undefined || value === null || value === '') return NaN;
    return Number(value);
  }

  function copyAddress() {
    sheep.$helper.copyText(addressText.value);
  }

  /** 打开微信内置地图查看学校位置，并可直接发起导航 */
  function openLocation() {
    if (!hasCoordinate.value) return;
    uni.openLocation({
      latitude: toCoordinate(venue.value.latitude),
      longitude: toCoordinate(venue.value.longitude),
      name: String(venue.value.campusName || ''),
      address: addressText.value,
      fail: (err) => {
        console.error('[openLocation] 打开地图失败:', err);
        const address = addressText.value;
        uni.showModal({
          title: '打开地图失败',
          content: `${
            err?.errMsg || '当前环境不支持打开地图'
          }\n\n可复制学校地址，在地图 App 中搜索：\n${address || '未填写地址'}`,
          confirmText: address ? '复制地址' : '知道了',
          showCancel: !!address,
          success: (res) => {
            if (res.confirm && address) sheep.$helper.copyText(address);
          },
        });
      },
    });
  }

  function callCampus() {
    const phone = String(venue.value.contactPhone || '');
    if (phone) {
      uni.makePhoneCall({ phoneNumber: phone });
    }
  }

  function periodLabel(period) {
    if (period === 'AM') return '上午';
    if (period === 'PM') return '下午';
    return '全天';
  }

  function formatDate(date) {
    const month = String(date.getMonth() + 1).padStart(2, '0');
    const day = String(date.getDate()).padStart(2, '0');
    return `${date.getFullYear()}-${month}-${day}`;
  }

  /** 2 天课程：找同一周内相邻的另一天（目前用于 Z01 周四+周五，时段为全天） */
  function findPairOption(item, option) {
    if (option.period !== 'ALL') return null;
    const day = toDate(option.date);
    const candidates = [];
    for (const offset of [-1, 1]) {
      const candidate = new Date(day);
      candidate.setDate(day.getDate() + offset);
      candidates.push(formatDate(candidate));
    }
    return (item.dateOptions || []).find(
      (opt) =>
        opt.period === option.period &&
        candidates.includes(opt.date) &&
        weekStart(opt.date) === weekStart(option.date),
    );
  }

  /** 把点击的日期转换为选择项；2 天课程自动带上同周相邻的另一天 */
  function buildSelection(item, option) {
    const pair = findPairOption(item, option);
    if (!pair) {
      return { date: option.date, period: option.period };
    }
    const [first, second] = [option.date, pair.date].sort();
    return { date: first, endDate: second, period: option.period };
  }

  function isSelected(code, option) {
    const selected = state.selected[code];
    return (
      !!selected &&
      selected.period === option.period &&
      (selected.date === option.date || selected.endDate === option.date)
    );
  }

  function selectDate(item, option) {
    if (isSelected(item.code, option)) {
      delete state.selected[item.code];
      return;
    }
    state.selected[item.code] = buildSelection(item, option);
  }

  function selectionText(selected) {
    if (!selected) return '';
    const dateText = selected.endDate
      ? `${selected.date.slice(5)}~${selected.endDate.slice(5)}`
      : selected.date.slice(5);
    return `${dateText} ${periodLabel(selected.period)}`;
  }

  // ==================== 同周建议 ====================
  // Z02/Z04 在周三（上午/下午），Z01 在周四/周五，同一周内可以一趟跑完，
  // 因此页面上给「同一周完成」的建议，并在跨周下单时二次确认。

  function toDate(date) {
    return new Date(`${date}T00:00:00`);
  }

  /** 周一为一周起点，返回 YYYY-MM-DD */
  function weekStart(date) {
    const day = toDate(date);
    const offset = (day.getDay() + 6) % 7; // 周一 = 0
    day.setDate(day.getDate() - offset);
    const month = String(day.getMonth() + 1).padStart(2, '0');
    const dateOfMonth = String(day.getDate()).padStart(2, '0');
    return `${day.getFullYear()}-${month}-${dateOfMonth}`;
  }

  /** 周标签：12/01~12/07 */
  function weekLabel(start) {
    const first = toDate(start);
    const last = new Date(first);
    last.setDate(first.getDate() + 6);
    return `${first.getMonth() + 1}/${first.getDate()}~${last.getMonth() + 1}/${last.getDate()}`;
  }

  /** 每个证书的可报日期按周分组：证书代号 -> (周起点 -> 日期选项) */
  const weeksByItem = computed(() => {
    const result = new Map();
    for (const item of items.value) {
      const weekMap = new Map();
      for (const option of item.dateOptions || []) {
        const key = weekStart(option.date);
        if (!weekMap.has(key)) weekMap.set(key, []);
        weekMap.get(key).push(option);
      }
      result.set(item.code, weekMap);
    }
    return result;
  });

  /** 所有证书都有日期的公共周（升序） */
  const commonWeeks = computed(() => {
    const maps = [...weeksByItem.value.values()];
    if (!maps.length) return [];
    return [...maps[0].keys()].filter((week) => maps.every((map) => map.has(week))).sort();
  });

  /** 当前已选日期涉及的周（去重、升序） */
  const selectedWeeks = computed(() => {
    const weeks = new Set();
    for (const item of items.value) {
      const selected = state.selected[item.code];
      if (selected) weeks.add(weekStart(selected.date));
    }
    return [...weeks].sort();
  });

  const selectedWeekLabels = computed(() => selectedWeeks.value.map(weekLabel).join('、'));

  /** 推荐周：已选时取选择最多的周（并列取靠前），未选时取最早公共周 */
  const recommendedWeek = computed(() => {
    if (!selectedWeeks.value.length) {
      return commonWeeks.value[0] || null;
    }
    const counts = new Map();
    for (const item of items.value) {
      const selected = state.selected[item.code];
      if (!selected) continue;
      const week = weekStart(selected.date);
      counts.set(week, (counts.get(week) || 0) + 1);
    }
    return [...counts.entries()].sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]))[0][0];
  });

  /** 三个证书都已选，且都在同一周 */
  const allSameWeek = computed(
    () => selectedWeeks.value.length === 1 && selectedItems.value.length === items.value.length,
  );

  /** 一键把每个证书都选到推荐周内：每个证书取该周最早的一天/时段 */
  function applyWeekRecommendation() {
    const week = recommendedWeek.value;
    if (!week) {
      sheep.$helper.toast('暂无可报的同一周日期');
      return;
    }
    const next = {};
    const missing = [];
    for (const item of items.value) {
      const options = (weeksByItem.value.get(item.code)?.get(week) || [])
        .slice()
        .sort((a, b) => `${a.date}${a.period}`.localeCompare(`${b.date}${b.period}`));
      if (!options.length) {
        missing.push(item.code);
        continue;
      }
      next[item.code] = buildSelection(item, options[0]);
    }
    state.selected = next;
    if (missing.length) {
      sheep.$helper.toast(`本周没有 ${missing.join('/')} 的可报日期`);
    } else {
      sheep.$helper.toast(`已按 ${weekLabel(week)} 当周选好`);
    }
  }

  /** 跨周下单前的二次确认（只提示，不强制） */
  function confirmDifferentWeeks() {
    return new Promise((resolve) => {
      if (selectedWeeks.value.length <= 1) {
        resolve(true);
        return;
      }
      uni.showModal({
        title: '所选日期不在同一周',
        content: `当前所选证书分布在 ${selectedWeeks.value.length} 个周（${selectedWeekLabels.value}），可能需要多跑几趟。建议调整到同一周完成，是否仍要提交？`,
        confirmText: '仍要提交',
        cancelText: '调整日期',
        success: (res) => resolve(!!res.confirm),
        fail: () => resolve(false),
      });
    });
  }

  async function loadBatches() {
    const { code, data } = await CertUpdateApi.getSessionList().catch(() => ({}));
    if (code === 0) {
      state.batches = data || [];
    }
  }

  function setSession(data) {
    state.session = data || {};
    state.batchId = data?.id || null;
    state.selected = {};
    venueDetailVisible.value = false;
    datePanelVisible.value = false;
    panelFocusCode.value = '';
    dateScrollTarget.value = '';
  }

  async function loadSession(id) {
    const { code, data } = await CertUpdateApi.getSession(id).catch(() => ({}));
    if (code === 0 && data) {
      setSession(data);
      return true;
    }
    return false;
  }

  async function loadCurrent() {
    state.loading = true;
    state.loadError = false;
    state.emptyMsg = '';
    try {
      await loadBatches();
      // 从开班计划点进来时，按指定的月班加载
      if (state.initialId && (await loadSession(state.initialId))) {
        return;
      }
      const { code, data, msg } = await CertUpdateApi.getCurrentSession().catch(() => ({}));
      if (code === 0 && data) {
        setSession(data);
        return;
      }
      if (state.batches.length > 0) {
        // 列表有数据说明接口通，回退加载第一个批次；失败则按接口异常提示重试
        state.loadError = !(await loadSession(state.batches[0].id));
        return;
      }
      // code 为空说明请求本身失败（网络 / 后端未部署 / 401 等）；
      // code 非 0 是后端明确返回，除了“暂无月班”外把具体原因展示出来（如租户头未传）
      state.loadError = code === undefined;
      state.emptyMsg = code && code !== 1009016000 ? msg || '' : '';
    } finally {
      state.loading = false;
    }
  }

  function onBatchChange(event) {
    const index = Number(event.detail.value);
    const batch = state.batches[index];
    if (batch && batch.id !== state.batchId) {
      loadSession(batch.id);
    }
  }

  async function loadStudentInfo() {
    const { code, data } = await StudentInfoApi.getStudentInfo().catch(() => ({}));
    if (code !== 0) return;
    state.studentInfo = data || {};
  }

  function goStudentInfo() {
    sheep.$router.go('/pages/maritime-sub/student-info');
  }

  function promptCompleteStudentInfo() {
    uni.showModal({
      title: '请先完善学员信息',
      content: '报名需要姓名、身份证号和手机号，是否前往学员信息页填写？',
      confirmText: '去填写',
      success: (res) => {
        if (res.confirm) goStudentInfo();
      },
    });
  }

  function openAgreement(type) {
    sheep.$router.go(
      type === 'privacy' ? '/pages/public/privacy-policy' : '/pages/public/user-agreement',
    );
  }

  async function submit() {
    if (state.submitting || !canSubmit.value) return;
    if (!studentInfoComplete.value) {
      promptCompleteStudentInfo();
      return;
    }
    if (!state.agree) {
      sheep.$helper.toast('请先阅读并同意《用户服务协议》《隐私政策》');
      return;
    }
    if (!ID_CARD_RE.test(state.studentInfo.idCard)) {
      sheep.$helper.toast('身份证号格式不正确，请到学员信息中修改');
      return;
    }
    if (!PHONE_RE.test(state.studentInfo.phone)) {
      sheep.$helper.toast('手机号格式不正确，请到学员信息中修改');
      return;
    }

    // 跨周提交前提醒：同一周完成可以少跑一趟
    if (!(await confirmDifferentWeeks())) {
      return;
    }

    state.submitting = true;
    try {
      const { code, data } = await EnrollmentApi.createEnrollment({
        sessionId: state.session.id,
        realName: state.studentInfo.realName.trim(),
        idCard: state.studentInfo.idCard.trim(),
        phone: state.studentInfo.phone.trim(),
        selectedFees: selectedItems.value.map((item) => ({
          code: item.code,
          date: item.date,
          endDate: item.endDate,
          period: item.period,
        })),
      });
      if (code !== 0) return;
      datePanelVisible.value = false;
      sheep.$router.redirect('/pages/maritime-sub/enrollment-pay', {
        orderId: data.orderId,
        enrollmentId: data.enrollmentId,
        type: 'full',
      });
    } finally {
      state.submitting = false;
    }
  }

  onLoad((options) => {
    state.presetCode = options?.code || '';
    state.initialId = options?.id ? Number(options.id) : null;
    loadCurrent();
  });

  // 从学员信息页返回时刷新；页面停留在空状态时（如后台刚改为招生中）回到前台自动重试
  onShow(() => {
    loadStudentInfo();
    if (!state.loading && !state.session.id) {
      loadCurrent();
    }
  });
</script>

<style lang="scss" scoped>
  $ink: #12161f;
  $ink-2: #5b6472;
  $ink-3: #8a93a3;
  $line: #e8ebf0;
  $band: #f5f7fa;
  $white: #ffffff;
  $radius: 32rpx;

  .page {
    min-height: 100vh;
    padding: 24rpx 24rpx 0;
    background: $band;
    box-sizing: border-box;
  }

  .hero {
    padding: 28rpx;
    margin-bottom: 20rpx;
    background: $white;
    border-radius: $radius;
  }

  .hero-title {
    display: block;
    color: $ink;
    font-size: 36rpx;
    font-weight: 600;
  }

  .hero-sub {
    display: block;
    margin-top: 12rpx;
    color: $ink-2;
    font-size: 24rpx;
  }

  .batch-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding-top: 20rpx;
    margin-top: 20rpx;
    border-top: 1rpx solid $line;
  }

  .batch-label {
    color: $ink-3;
    font-size: 24rpx;
  }

  .batch-current {
    color: var(--ui-BG-Main);
    font-size: 24rpx;
  }

  .loading {
    padding: 80rpx 0;
    color: $ink-3;
    font-size: 26rpx;
    text-align: center;
  }

  .load-error {
    padding: 80rpx 0;
    color: var(--ui-BG-Main);
    font-size: 26rpx;
    text-align: center;
  }

  .student-tip {
    padding: 20rpx 24rpx;
    margin-bottom: 20rpx;
    color: #b26a00;
    font-size: 24rpx;
    background: #fff7e6;
    border-radius: 16rpx;
  }

  .venue-card {
    padding: 24rpx;
    margin-bottom: 20rpx;
    background: $white;
    border-radius: $radius;
  }

  .week-tip {
    display: flex;
    align-items: center;
    gap: 16rpx;
    padding: 20rpx 24rpx;
    margin-bottom: 20rpx;
    color: $ink-2;
    font-size: 24rpx;
    line-height: 1.5;
    background: #f5f7fa;
    border-radius: 16rpx;

    &.is-warning {
      color: #b26a00;
      background: #fff7e6;
    }

    &.is-ok {
      color: #1f6f43;
      background: #effaf3;
    }
  }

  .week-tip-text {
    flex: 1;
  }

  .week-tip-btn {
    flex-shrink: 0;
    padding: 8rpx 20rpx;
    color: $white;
    font-size: 22rpx;
    line-height: 1.4;
    background: var(--ui-BG-Main);
    border-radius: 24rpx;

    &[disabled] {
      opacity: 0.5;
      color: $white;
    }
  }

  // ---- 课程介绍 / 学校详细 ----
  .info-card {
    padding: 24rpx;
    margin-bottom: 20rpx;
    background: $white;
    border-radius: $radius;
  }

  .info-title {
    margin-bottom: 16rpx;
    color: $ink;
    font-size: 30rpx;
    font-weight: 600;
  }

  .course-block + .course-block {
    padding-top: 24rpx;
    margin-top: 24rpx;
    border-top: 1rpx solid $line;
  }

  .course-head {
    display: flex;
    align-items: center;
    margin-bottom: 12rpx;
  }

  .course-code {
    padding: 2rpx 10rpx;
    margin-right: 10rpx;
    color: var(--ui-BG-Main);
    font-size: 22rpx;
    background: var(--ui-BG-Main-opacity);
    border-radius: 8rpx;
  }

  .course-name {
    flex: 1;
    color: $ink;
    font-size: 28rpx;
    font-weight: 500;
  }

  .rich-content {
    margin-top: 8rpx;
  }

  .course-conditions {
    padding-top: 16rpx;
    margin-top: 16rpx;
    border-top: 1rpx solid $line;
  }

  .course-conditions-title {
    display: block;
    margin-bottom: 12rpx;
    color: $ink;
    font-size: 26rpx;
    font-weight: 500;
  }

  .condition-row {
    display: flex;
    align-items: flex-start;
    margin-bottom: 8rpx;
  }

  .condition-index {
    flex-shrink: 0;
    width: 34rpx;
    height: 34rpx;
    margin-right: 12rpx;
    color: var(--ui-BG-Main);
    font-size: 20rpx;
    line-height: 34rpx;
    text-align: center;
    background: var(--ui-BG-Main-opacity);
    border-radius: 50%;
  }

  .condition-text {
    flex: 1;
    color: $ink-2;
    font-size: 26rpx;
    line-height: 1.6;
  }

  // ---- 学费 / 退费说明 ----
  .fee-row {
    display: flex;
    align-items: center;
    padding: 14rpx 0;
    border-bottom: 1rpx solid $line;
  }

  .fee-code {
    padding: 2rpx 10rpx;
    margin-right: 10rpx;
    color: var(--ui-BG-Main);
    font-size: 22rpx;
    background: var(--ui-BG-Main-opacity);
    border-radius: 8rpx;
  }

  .fee-name {
    flex: 1;
    color: $ink-2;
    font-size: 26rpx;
  }

  .fee-selected {
    margin-right: 16rpx;
    color: var(--ui-BG-Main);
    font-size: 22rpx;
  }

  .fee-amount {
    color: #f83528;
    font-size: 30rpx;
    font-weight: 600;
  }

  .fee-total {
    display: flex;
    align-items: baseline;
    justify-content: space-between;
    padding-top: 18rpx;
  }

  .fee-total-label {
    color: $ink-3;
    font-size: 24rpx;
  }

  .fee-total-amount {
    color: #f83528;
    font-size: 32rpx;
    font-weight: 700;
  }

  .fee-tip {
    display: block;
    margin-top: 10rpx;
    color: $ink-3;
    font-size: 22rpx;
  }

  .policy-text {
    color: $ink-2;
    font-size: 26rpx;
    line-height: 1.7;
    white-space: pre-wrap;
  }

  .venue-head {
    display: flex;
    align-items: center;
    justify-content: space-between;
  }

  .venue-name {
    flex: 1;
    color: $ink;
    font-size: 32rpx;
    font-weight: 600;
  }

  .venue-detail-link {
    flex-shrink: 0;
    margin-left: 16rpx;
    color: var(--ui-BG-Main);
    font-size: 24rpx;
  }

  .venue-row {
    display: flex;
    align-items: baseline;
    margin-top: 20rpx;
  }

  .venue-row-label {
    width: 80rpx;
    flex-shrink: 0;
    color: $ink-3;
    font-size: 26rpx;
  }

  .venue-row-value {
    flex: 1;
    color: $ink-2;
    font-size: 28rpx;
    line-height: 1.5;
  }

  .venue-row-hint {
    flex-shrink: 0;
    margin-left: 16rpx;
    color: var(--ui-BG-Main);
    font-size: 24rpx;
  }

  // ---- 学校详细弹层 ----
  .venue-detail-panel {
    display: flex;
    flex-direction: column;
    padding: 32rpx 30rpx calc(24rpx + env(safe-area-inset-bottom));
  }

  .venue-detail-title {
    color: $ink;
    font-size: 32rpx;
    font-weight: 600;
  }

  .venue-detail-scroll {
    height: 62vh;
    margin-top: 20rpx;
  }

  .detail-section + .detail-section {
    padding-top: 28rpx;
    margin-top: 28rpx;
    border-top: 1rpx solid $line;
  }

  .detail-section-title {
    margin-bottom: 12rpx;
    color: $ink;
    font-size: 28rpx;
    font-weight: 600;
  }

  .cert-card {
    padding: 24rpx;
    margin-bottom: 20rpx;
    background: $white;
    border: 2rpx solid transparent;
    border-radius: $radius;
  }

  .cert-card.is-preset {
    border-color: var(--ui-BG-Main);
  }

  .cert-head {
    display: flex;
    align-items: center;
    margin-bottom: 20rpx;
  }

  .cert-code {
    padding: 2rpx 12rpx;
    margin-right: 12rpx;
    color: var(--ui-BG-Main);
    font-size: 22rpx;
    background: var(--ui-BG-Main-opacity);
    border-radius: 8rpx;
  }

  .cert-name {
    flex: 1;
    color: $ink;
    font-size: 30rpx;
    font-weight: 500;
  }

  .cert-price {
    color: #f83528;
    font-size: 30rpx;
    font-weight: 600;
  }

  .cert-select {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding-top: 16rpx;
    margin-top: 16rpx;
    border-top: 1rpx solid $line;
  }

  .cert-selected {
    color: $ink-2;
    font-size: 26rpx;

    &.is-empty {
      color: $ink-3;
    }
  }

  .cert-select-action {
    color: var(--ui-BG-Main);
    font-size: 24rpx;
  }

  // ---- 日期选择弹层 ----
  .date-panel {
    display: flex;
    flex-direction: column;
    padding: 32rpx 30rpx calc(24rpx + env(safe-area-inset-bottom));
  }

  .date-panel-title {
    color: $ink;
    font-size: 32rpx;
    font-weight: 600;
  }

  .date-panel-scroll {
    height: 58vh;
    margin-top: 20rpx;
  }

  .date-block {
    padding: 22rpx;
    margin-bottom: 18rpx;
    background: $band;
    border: 2rpx solid transparent;
    border-radius: 20rpx;

    &.is-focus {
      background: $white;
      border-color: var(--ui-BG-Main);
    }
  }

  .date-block-head {
    display: flex;
    align-items: center;
    margin-bottom: 16rpx;
  }

  .date-block-code {
    padding: 2rpx 10rpx;
    margin-right: 10rpx;
    color: var(--ui-BG-Main);
    font-size: 22rpx;
    background: var(--ui-BG-Main-opacity);
    border-radius: 8rpx;
  }

  .date-block-name {
    flex: 1;
    color: $ink;
    font-size: 28rpx;
    font-weight: 500;
  }

  .date-block-price {
    color: #f83528;
    font-size: 28rpx;
    font-weight: 600;
  }

  .date-block-hint {
    display: block;
    margin-top: 10rpx;
    color: $ink-3;
    font-size: 22rpx;
  }

  .date-panel-foot {
    display: flex;
    align-items: center;
    padding-top: 20rpx;
    margin-top: 4rpx;
    border-top: 1rpx solid $line;
  }

  .date-list {
    display: flex;
    flex-wrap: wrap;
    gap: 16rpx;
  }

  .date-chip {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    padding: 12rpx 20rpx;
    background: $band;
    border: 2rpx solid transparent;
    border-radius: 16rpx;
  }

  .date-chip.active {
    background: var(--ui-BG-Main-opacity);
    border-color: var(--ui-BG-Main);
  }

  .date-main {
    color: $ink;
    font-size: 26rpx;
  }

  .date-chip.active .date-main {
    color: var(--ui-BG-Main);
    font-weight: 600;
  }

  .date-sub {
    margin-top: 4rpx;
    color: $ink-3;
    font-size: 20rpx;
  }

  .summary {
    padding: 24rpx;
    margin-bottom: 20rpx;
    background: $white;
    border-radius: $radius;
  }

  .summary-title {
    margin-bottom: 12rpx;
    color: $ink;
    font-size: 28rpx;
    font-weight: 600;
  }

  .summary-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 8rpx 0;
  }

  .summary-name {
    flex: 1;
    color: $ink-2;
    font-size: 24rpx;
  }

  .summary-amount {
    color: $ink;
    font-size: 24rpx;
  }

  .bottom-space {
    height: 40rpx;
  }

  .foot-box {
    display: flex;
    align-items: center;
  }

  .foot-price-box {
    display: flex;
    flex: 1;
    align-items: baseline;
  }

  .foot-price {
    color: #f83528;
    font-size: 36rpx;
    font-weight: 600;
  }

  .foot-label {
    margin-left: 8rpx;
    color: $ink-3;
    font-size: 22rpx;
  }

  .consent-row {
    font-size: 24rpx;
    line-height: 1.6;
    color: #666;
  }

  .agree-icon {
    flex-shrink: 0;
    font-size: 32rpx;
    color: #999;
  }

  .agree-checked {
    color: var(--ui-BG-Main);
  }

  .agreement-link {
    color: var(--ui-BG-Main);
  }

  .submit-btn {
    width: 300rpx;
    height: 80rpx;
    line-height: 80rpx;
    color: $white;
    font-size: 28rpx;
    background: linear-gradient(90deg, var(--ui-BG-Main), var(--ui-BG-Main-gradient));
    border-radius: 40rpx;

    &[disabled] {
      opacity: 0.6;
      color: $white;
    }
  }
</style>
