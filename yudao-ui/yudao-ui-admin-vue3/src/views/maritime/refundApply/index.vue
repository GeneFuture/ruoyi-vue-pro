<!-- 退费申请：独立的退费处理入口，数据来源为 REFUND_APPLY 类型的人工处理单 -->
<template>
  <ContentWrap>
    <el-form
      ref="queryFormRef"
      :model="queryParams"
      label-width="82px"
      class="refund-query-form"
    >
      <el-row :gutter="16">
        <el-col :xs="24" :sm="12" :md="8" :lg="6">
          <el-form-item label="学员姓名" prop="realName">
            <el-input
              v-model="queryParams.realName"
              placeholder="请输入学员姓名"
              clearable
              class="!w-full"
              @keyup.enter="handleQuery"
            />
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8" :lg="6">
          <el-form-item label="手机号" prop="phone">
            <el-input
              v-model="queryParams.phone"
              placeholder="请输入手机号"
              clearable
              maxlength="11"
              class="!w-full"
              @keyup.enter="handleQuery"
            />
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8" :lg="6">
          <el-form-item label="申请状态" prop="status">
            <el-select v-model="queryParams.status" placeholder="全部状态" clearable class="!w-full">
              <el-option label="待处理" value="PENDING" />
              <el-option label="处理中" value="PROCESSING" />
              <el-option label="已完成" value="DONE" />
              <el-option label="已取消" value="CANCELLED" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8" :lg="6">
          <el-form-item label="申请时间" prop="createTime">
            <el-date-picker
              v-model="queryParams.createTime"
              type="daterange"
              value-format="YYYY-MM-DD HH:mm:ss"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              :default-time="[new Date(2000, 0, 1, 0, 0, 0), new Date(2000, 0, 1, 23, 59, 59)]"
              class="!w-full"
            />
          </el-form-item>
        </el-col>
      </el-row>
      <div class="search-action-row">
        <el-button type="primary" @click="handleQuery">
          <Icon icon="ep:search" class="mr-5px" /> 搜索
        </el-button>
        <el-button @click="resetQuery">
          <Icon icon="ep:refresh" class="mr-5px" /> 重置
        </el-button>
      </div>
    </el-form>
  </ContentWrap>

  <ContentWrap>
    <el-table v-loading="loading" :data="list" :stripe="true" :show-overflow-tooltip="true">
      <el-table-column label="人工单号" prop="taskNo" width="190" />
      <el-table-column label="学员" min-width="150">
        <template #default="{ row }">
          <div class="font-medium text-14px">{{ row.realName || '-' }}</div>
          <div class="text-12px text-gray-500">{{ row.phone || '-' }}</div>
          <div class="text-12px text-gray-400">{{ row.enrollmentNo || '-' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="课程 / 班期" min-width="200">
        <template #default="{ row }">
          <div class="text-14px">{{ row.courseName || '合格证更新' }}</div>
          <div class="text-12px text-gray-500">{{ sessionDisplay(row) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="退费信息" width="150" align="center">
        <template #default="{ row }">
          <div class="text-13px">{{ money(row.refundAmount) }}</div>
          <el-tag v-if="row.applyStatus" size="small" :type="applyStatusTagType(row.applyStatus)">
            {{ applyStatusText(row.applyStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="申请原因" prop="reason" min-width="220" show-overflow-tooltip />
      <el-table-column label="任务状态" width="100" align="center">
        <template #default="{ row }">
          <el-tooltip v-if="row.handleResult" :content="row.handleResult" placement="top">
            <el-tag :type="statusTagType(row.status)">{{ statusText(row.status) }}</el-tag>
          </el-tooltip>
          <el-tag v-else :type="statusTagType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="申请时间" prop="createTime" :formatter="dateFormatter" width="170" />
      <el-table-column label="操作" fixed="right" width="130">
        <template #default="{ row }">
          <el-button
            v-if="canAudit(row)"
            v-hasPermi="['maritime:manual-task:update']"
            link
            type="primary"
            @click="openRefund(row)"
          >
            审核退费
          </el-button>
          <el-button
            v-else
            v-hasPermi="['maritime:manual-task:query']"
            link
            type="primary"
            @click="openRefund(row)"
          >
            查看
          </el-button>
        </template>
      </el-table-column>
    </el-table>
    <Pagination
      :total="total"
      v-model:page="queryParams.pageNo"
      v-model:limit="queryParams.pageSize"
      @pagination="getList"
    />
  </ContentWrap>

  <RefundReviewDialog ref="refundReviewRef" @success="getList" />
</template>

<script setup lang="ts">
  import { getManualTaskPage, type ManualTaskVO } from '@/api/maritime/manualTask'
  import RefundReviewDialog from '../components/RefundReviewDialog.vue'
  import { dateFormatter } from '@/utils/formatTime'

  defineOptions({ name: 'MaritimeRefundApply' })

  const loading = ref(false)
  const list = ref<ManualTaskVO[]>([])
  const total = ref(0)
  const queryFormRef = ref()
  const queryParams = reactive({
    pageNo: 1,
    pageSize: 10,
    realName: undefined,
    phone: undefined,
    status: undefined,
    createTime: undefined
  })

  const statusText = (status: string) =>
    ({ PENDING: '待处理', PROCESSING: '处理中', DONE: '已完成', CANCELLED: '已取消' })[status] ||
    status
  const statusTagType = (status: string) => {
    if (status === 'PENDING') return 'warning'
    if (status === 'PROCESSING') return 'primary'
    if (status === 'DONE') return 'success'
    return 'info'
  }
  const applyStatusText = (status?: string) =>
    ({ PENDING: '待审核', APPROVED: '已批准', REJECTED: '已拒绝', REFUNDED: '已退款' })[
      status || ''
    ] ||
    status ||
    '-'
  const applyStatusTagType = (status?: string) => {
    const map: Record<string, 'primary' | 'success' | 'info' | 'warning' | 'danger'> = {
      PENDING: 'warning',
      APPROVED: 'primary',
      REJECTED: 'info',
      REFUNDED: 'success'
    }
    return map[status || ''] || 'info'
  }
  const money = (value?: number | string) => {
    if (value === null || value === undefined || value === '') return '-'
    const number = Number(value)
    return Number.isFinite(number) ? `¥ ${number.toFixed(2)}` : `¥ ${value}`
  }
  const sessionDisplay = (row: ManualTaskVO) => {
    const main = row.sessionName || row.sessionCode || '-'
    const code = row.sessionName && row.sessionCode ? `（${row.sessionCode}）` : ''
    return `${main}${code}`
  }
  const canAudit = (row: ManualTaskVO) =>
    row.applyStatus === 'PENDING' && ['PENDING', 'PROCESSING'].includes(row.status)

  const getList = async () => {
    loading.value = true
    try {
      const data = await getManualTaskPage({ ...queryParams, taskType: 'REFUND_APPLY' })
      list.value = data.list
      total.value = data.total
    } finally {
      loading.value = false
    }
  }

  const handleQuery = () => {
    queryParams.pageNo = 1
    getList()
  }
  const resetQuery = () => {
    queryFormRef.value.resetFields()
    handleQuery()
  }

  const refundReviewRef = ref()

  const openRefund = (row: ManualTaskVO) => {
    refundReviewRef.value?.open(row)
  }

  onMounted(() => getList())
</script>

<style scoped>
  .refund-query-form :deep(.el-form-item) {
    margin-bottom: 16px;
  }

  .search-action-row {
    display: flex;
    align-items: center;
    gap: 12px;
  }
</style>
