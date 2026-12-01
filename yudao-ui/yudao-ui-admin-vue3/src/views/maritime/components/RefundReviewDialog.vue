<!-- 退费审核弹窗：被「退费申请」和「人工处理」两个页面共用 -->
<template>
  <Dialog v-model="visible" :title="dialogTitle" width="720px">
    <el-alert
      title="退款需先在微信商户平台人工完成，再在此登记审核结果；审核通过后会自动取消报名并归还名额"
      type="warning"
      :closable="false"
      show-icon
      class="mb-16px"
    />

    <el-descriptions v-if="currentRefund" :column="2" border class="mb-16px">
      <el-descriptions-item label="人工单号">{{ currentRefund.taskNo }}</el-descriptions-item>
      <el-descriptions-item label="学员">
        {{ currentTask?.realName || '-' }} {{ currentTask?.phone || '' }}
      </el-descriptions-item>
      <el-descriptions-item label="报名单号">
        {{ currentTask?.enrollmentNo || '-' }}
      </el-descriptions-item>
      <el-descriptions-item label="报名状态">
        {{ enrollmentStatusText(currentRefund.enrollmentStatus) }}
      </el-descriptions-item>

      <el-descriptions-item label="应缴总额">
        {{ money(currentRefund.totalAmount) }}
      </el-descriptions-item>
      <el-descriptions-item label="实际已支付">
        <span class="refund-paid">{{ money(currentRefund.paidAmount) }}</span>
      </el-descriptions-item>
      <el-descriptions-item v-if="Number(currentRefund.depositPaidAmount || 0) > 0" label="其中：已付定金">
        {{ money(currentRefund.depositPaidAmount) }}
      </el-descriptions-item>
      <el-descriptions-item v-if="Number(currentRefund.balancePaidAmount || 0) > 0" label="其中：已付尾款">
        {{ money(currentRefund.balancePaidAmount) }}
      </el-descriptions-item>
      <el-descriptions-item v-if="Number(currentRefund.fullPaidAmount || 0) > 0" label="其中：全款支付">
        {{ money(currentRefund.fullPaidAmount) }}
      </el-descriptions-item>
      <el-descriptions-item v-if="Number(currentRefund.balanceDiscountAmount || 0) > 0" label="尾款优惠">
        {{ money(currentRefund.balanceDiscountAmount) }}
      </el-descriptions-item>
      <el-descriptions-item v-if="Number(currentRefund.balanceAmount || 0) > 0" label="当前应付尾款">
        {{ money(currentRefund.balanceAmount) }}
      </el-descriptions-item>

      <el-descriptions-item label="关联订单">
        {{ currentRefund.orderNo || '-' }}
      </el-descriptions-item>
      <el-descriptions-item label="订单金额">
        {{ money(currentRefund.orderAmount) }}
      </el-descriptions-item>
      <el-descriptions-item label="申请退款金额">
        {{ currentRefund.refundAmount != null ? money(currentRefund.refundAmount) : '未填写' }}
      </el-descriptions-item>
      <el-descriptions-item label="申请状态">
        <el-tag :type="currentRefund.applyStatus === 'PENDING' ? 'warning' : 'info'">
          {{ applyStatusText(currentRefund.applyStatus) }}
        </el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="退费原因" :span="2">
        {{ currentRefund.applyReason || '-' }}
      </el-descriptions-item>
    </el-descriptions>

    <el-form :model="form" label-width="110px">
      <el-form-item label="审核结果" required>
        <el-radio-group v-model="form.result" :disabled="!editable">
          <el-radio value="APPROVE">通过并登记退款</el-radio>
          <el-radio value="REJECT">拒绝</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-form-item v-if="form.result === 'APPROVE'" label="实际退款金额" required>
        <el-input-number
          v-model="form.refundAmount"
          :min="0.01"
          :max="maxRefund"
          :precision="2"
          :disabled="!editable"
          class="!w-200px"
        />
        <span class="ml-10px text-12px text-gray-500">
          最多可退 {{ money(maxRefund) }}（实际已支付）
        </span>
      </el-form-item>
      <el-form-item v-if="form.result === 'APPROVE'" label="管理员备注">
        <el-input
          v-model="form.adminRemark"
          :rows="3"
          :disabled="!editable"
          placeholder="选填，例如：同意退款，原路退回"
          type="textarea"
        />
      </el-form-item>
      <el-form-item v-if="form.result === 'REJECT'" label="拒绝原因" required>
        <el-input
          v-model="form.rejectReason"
          :rows="3"
          :disabled="!editable"
          placeholder="请填写拒绝原因"
          type="textarea"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button :disabled="submitting" @click="visible = false">取 消</el-button>
      <el-button :loading="submitting" :disabled="!editable" type="primary" @click="submit">
        确 定
      </el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
  import {
    getManualTaskRefundDetail,
    resolveManualTaskRefund,
    type ManualTaskRefundDetailVO,
    type ManualTaskVO
  } from '@/api/maritime/manualTask'

  defineOptions({ name: 'RefundReviewDialog' })
  const emit = defineEmits(['success'])
  const message = useMessage()

  const visible = ref(false)
  const submitting = ref(false)
  const currentTask = ref<ManualTaskVO>()
  const currentRefund = ref<ManualTaskRefundDetailVO>()
  const form = reactive({
    result: 'APPROVE' as 'APPROVE' | 'REJECT',
    refundAmount: undefined as number | undefined,
    adminRemark: '',
    rejectReason: ''
  })

  const editable = computed(
    () =>
      currentRefund.value?.applyStatus === 'PENDING' &&
      ['PENDING', 'PROCESSING'].includes(currentRefund.value?.taskStatus || '')
  )
  const dialogTitle = computed(() => (editable.value ? '退费审核' : '退费详情'))
  /** 退款上限：实际已支付金额 */
  const maxRefund = computed(() => Number(currentRefund.value?.paidAmount || 0))

  const money = (value?: number | string) => {
    if (value === null || value === undefined || value === '') return '-'
    const number = Number(value)
    return Number.isFinite(number) ? `¥ ${number.toFixed(2)}` : `¥ ${value}`
  }
  const applyStatusText = (status?: string) => {
    const map: Record<string, string> = {
      PENDING: '待审核',
      APPROVED: '已批准',
      REJECTED: '已拒绝',
      REFUNDED: '已退款'
    }
    return map[status || ''] || status || '-'
  }
  const enrollmentStatusText = (status?: string) => {
    const map: Record<string, string> = {
      PENDING_DEPOSIT: '待付定金',
      DEPOSITED: '已付定金',
      PAID_OFF: '已付清/待开班',
      MANUAL_PROCESSING: '人工处理',
      COMPLETED: '已完成',
      CANCELLED: '已取消'
    }
    return map[status || ''] || status || '-'
  }

  const open = async (row: ManualTaskVO) => {
    try {
      const detail = await getManualTaskRefundDetail(row.id)
      currentTask.value = row
      currentRefund.value = detail
      form.result = 'APPROVE'
      // 不默认填全额，避免误点确定直接把钱全退了
      form.refundAmount = undefined
      form.adminRemark = ''
      form.rejectReason = ''
      visible.value = true
    } catch {
      message.error('退费申请加载失败，请稍后重试')
    }
  }
  defineExpose({ open })

  const submit = async () => {
    if (form.result === 'APPROVE') {
      if (!form.refundAmount) {
        message.warning('请输入实际退款金额')
        return
      }
      if (form.refundAmount > maxRefund.value) {
        message.warning(`退款金额不能超过实际已支付 ${money(maxRefund.value)}`)
        return
      }
    } else if (!form.rejectReason.trim()) {
      message.warning('请输入拒绝原因')
      return
    }
    submitting.value = true
    try {
      await resolveManualTaskRefund({
        id: currentRefund.value!.taskId,
        result: form.result,
        refundAmount: form.result === 'APPROVE' ? form.refundAmount : undefined,
        adminRemark: form.result === 'APPROVE' ? form.adminRemark : undefined,
        rejectReason: form.result === 'REJECT' ? form.rejectReason : undefined
      })
      message.success('审核成功')
      visible.value = false
      emit('success')
    } finally {
      submitting.value = false
    }
  }
</script>

<style scoped>
  .refund-paid {
    color: #f56c6c;
    font-weight: 600;
  }
</style>
