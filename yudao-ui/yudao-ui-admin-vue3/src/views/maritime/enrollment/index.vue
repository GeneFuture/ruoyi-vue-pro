<template>
  <ContentWrap>
    <!-- 搜索：只保留人工排查真正会用到的条件，按栅格排列 -->
    <el-form
      ref="queryFormRef"
      :model="queryParams"
      label-width="82px"
      class="enrollment-query-form"
    >
      <el-row :gutter="16">
        <el-col :xs="24" :sm="12" :md="8" :lg="6">
          <el-form-item label="报名单号" prop="enrollmentNo">
            <el-input
              v-model="queryParams.enrollmentNo"
              placeholder="请输入报名单号"
              clearable
              class="!w-full"
              @keyup.enter="handleQuery"
            />
          </el-form-item>
        </el-col>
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
          <el-form-item label="报名状态" prop="enrollmentStatus">
            <el-select
              v-model="queryParams.enrollmentStatus"
              placeholder="全部状态"
              clearable
              class="!w-full"
            >
              <el-option label="待支付定金" value="PENDING_DEPOSIT" />
              <el-option label="已付定金" value="DEPOSITED" />
              <el-option label="已付清/待开班" value="PAID_OFF" />
              <el-option label="人工处理" value="MANUAL_PROCESSING" />
              <el-option label="已完成" value="COMPLETED" />
              <el-option label="已取消" value="CANCELLED" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8" :lg="6">
          <el-form-item label="班期" prop="sessionId">
            <el-select
              v-model="queryParams.sessionId"
              placeholder="全部班期"
              clearable
              filterable
              class="!w-full"
            >
              <el-option
                v-for="item in sessionOptions"
                :key="item.id"
                :label="sessionOptionLabel(item)"
                :value="item.id"
              />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :xs="24" :sm="12" :md="8" :lg="6">
          <el-form-item label="创建时间" prop="createTime">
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
        <div class="search-action-right">
          <el-button
            type="success"
            plain
            :loading="exportLoading"
            @click="handleExport"
            v-hasPermi="['maritime:enrollment:export']"
          >
            <Icon icon="ep:download" class="mr-5px" /> 导出
          </el-button>
        </div>
      </div>
    </el-form>
  </ContentWrap>

  <!-- 列表：不再直接展示 memberId / sessionId / grouponRecordId 等内部 ID -->
  <ContentWrap>
    <el-table
      row-key="id"
      v-loading="loading"
      :data="list"
      :stripe="true"
      :show-overflow-tooltip="true"
    >
      <el-table-column label="报名单号" prop="enrollmentNo" width="180" />
      <el-table-column label="学员" min-width="150">
        <template #default="{ row }">
          <div class="font-medium text-14px">{{ row.realName || '-' }}</div>
          <div class="text-12px text-gray-500">{{ row.phone || '-' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="课程 / 班期" min-width="240">
        <template #default="{ row }">
          <div class="text-14px">{{ row.courseName || '-' }}</div>
          <div class="text-12px text-gray-500">{{ sessionDisplay(row) }}</div>
        </template>
      </el-table-column>
      <el-table-column label="金额（元）" width="150" align="right">
        <template #default="{ row }">
          <div>应缴 {{ money(row.totalAmount) }}</div>
          <div class="text-12px text-gray-500">已缴 {{ money(row.paidAmount) }}</div>
          <div v-if="Number(row.balanceDiscountAmount || 0) > 0" class="text-12px text-orange-500">
            尾款优惠 {{ money(row.balanceDiscountAmount) }}
          </div>
        </template>
      </el-table-column>
      <el-table-column label="报名状态" width="110" align="center">
        <template #default="{ row }">
          <el-tooltip v-if="row.cancelReason" :content="row.cancelReason" placement="top">
            <el-tag :type="statusTagType(row.enrollmentStatus)">
              {{ statusText(row.enrollmentStatus) }}
            </el-tag>
          </el-tooltip>
          <el-tag v-else :type="statusTagType(row.enrollmentStatus)">
            {{ statusText(row.enrollmentStatus) }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="拼团" width="150" align="center">
        <template #default="{ row }">
          <template v-if="row.grouponInviteCode">
            <div class="text-13px">{{ row.grouponInviteCode }}</div>
            <el-tag v-if="row.grouponStatus" size="small" :type="grouponTagType(row.grouponStatus)">
              {{ grouponStatusText(row.grouponStatus) }}
            </el-tag>
          </template>
          <span v-else class="text-gray-400">-</span>
        </template>
      </el-table-column>
      <el-table-column
        label="报名时间"
        prop="createTime"
        :formatter="dateFormatter"
        width="170"
      />
      <el-table-column label="操作" fixed="right" width="240">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <el-button
            v-if="canDiscount(row)"
            link
            type="primary"
            @click="openBalanceDiscount(row)"
            v-hasPermi="['maritime:enrollment:balance-discount']"
          >
            尾款优惠
          </el-button>
          <el-button
            link
            type="primary"
            @click="openForm(row.id)"
            v-hasPermi="['maritime:enrollment:update']"
          >
            编辑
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

  <!-- 报名详情：表格里省略的金额明细、身份证脱敏、取消原因放这里 -->
  <Dialog v-model="detailVisible" title="报名详情" width="720px">
    <el-descriptions v-if="currentDetail" :column="2" border>
      <el-descriptions-item label="报名单号">
        {{ currentDetail.enrollmentNo || '-' }}
      </el-descriptions-item>
      <el-descriptions-item label="报名状态">
        <el-tag :type="statusTagType(currentDetail.enrollmentStatus)">
          {{ statusText(currentDetail.enrollmentStatus) }}
        </el-tag>
      </el-descriptions-item>
      <el-descriptions-item label="学员姓名">
        {{ currentDetail.realName || '-' }}
      </el-descriptions-item>
      <el-descriptions-item label="手机号">
        {{ currentDetail.phone || '-' }}
      </el-descriptions-item>
      <el-descriptions-item label="身份证号">
        <span>{{ currentDetail.idCardMasked || '-' }}</span>
        <el-button
          v-if="currentDetail.idCard"
          link
          type="primary"
          size="small"
          class="ml-8px"
          @click="copyIdCard"
        >
          <Icon icon="ep:copy-document" class="mr-2px" />复制
        </el-button>
      </el-descriptions-item>
      <el-descriptions-item label="报名时间">
        {{ currentDetail.createTime ? formatDate(currentDetail.createTime) : '-' }}
      </el-descriptions-item>
      <el-descriptions-item label="课程名称" :span="2">
        {{ currentDetail.courseName || '-' }}
      </el-descriptions-item>
      <el-descriptions-item label="班期" :span="2">
        {{ sessionDisplay(currentDetail) }}
      </el-descriptions-item>
      <el-descriptions-item label="应缴总金额">
        {{ money(currentDetail.totalAmount) }}
      </el-descriptions-item>
      <el-descriptions-item label="已支付">
        {{ money(currentDetail.paidAmount) }}
      </el-descriptions-item>
      <el-descriptions-item label="定金">
        {{ money(currentDetail.depositAmountSnapshot) }}
      </el-descriptions-item>
      <el-descriptions-item label="尾款">
        {{ money(currentDetail.balanceAmount) }}
      </el-descriptions-item>
      <el-descriptions-item label="尾款优惠">
        {{ money(currentDetail.balanceDiscountAmount) }}
      </el-descriptions-item>
      <el-descriptions-item label="尾款截止日期">
        {{ currentDetail.balanceDueDate || '-' }}
      </el-descriptions-item>
      <el-descriptions-item label="拼团">
        {{ grouponDisplay(currentDetail) }}
      </el-descriptions-item>
      <el-descriptions-item v-if="currentDetail.cancelReason" label="取消原因" :span="2">
        {{ currentDetail.cancelReason }}
      </el-descriptions-item>
    </el-descriptions>
    <template #footer>
      <div class="detail-footer">
        <el-button @click="detailVisible = false">关 闭</el-button>
        <el-button type="primary" :loading="detailLoading" @click="copySummary">
          <Icon icon="ep:document-copy" class="mr-5px" />摘要
        </el-button>
      </div>
    </template>
  </Dialog>

  <!-- 尾款优惠弹窗 -->
  <Dialog v-model="discountVisible" title="尾款优惠" width="760px">
    <el-descriptions v-if="discountTarget" :column="2" border class="mb-16px">
      <el-descriptions-item label="报名单号">
        {{ discountTarget.enrollmentNo || '-' }}
      </el-descriptions-item>
      <el-descriptions-item label="学员">
        {{ discountTarget.realName || '-' }} {{ discountTarget.phone || '' }}
      </el-descriptions-item>
      <el-descriptions-item label="当前尾款">
        <span class="font-600 text-red-500">{{ money(discountTarget.balanceAmount) }}</span>
      </el-descriptions-item>
      <el-descriptions-item label="已优惠">
        {{ money(discountTarget.balanceDiscountAmount) }}
      </el-descriptions-item>
    </el-descriptions>

    <el-form ref="discountFormRef" :model="discountForm" :rules="discountRules" label-width="100px">
      <el-form-item label="优惠金额" prop="discountAmount">
        <el-input-number
          v-model="discountForm.discountAmount"
          :min="0.01"
          :max="discountMax"
          :precision="2"
          class="!w-200px"
        />
        <span class="ml-10px text-12px text-gray-500">
          最多可优惠 {{ money(discountTarget?.balanceAmount) }}
        </span>
      </el-form-item>
      <el-form-item label="优惠原因" prop="reason">
        <el-input
          v-model="discountForm.reason"
          maxlength="255"
          show-word-limit
          placeholder="如：鼓励尽快支付尾款"
        />
      </el-form-item>
      <el-form-item label="截止时间" prop="expireTime">
        <el-date-picker
          v-model="discountForm.expireTime"
          type="datetime"
          value-format="YYYY-MM-DD HH:mm:ss"
          placeholder="不填表示长期有效"
          class="!w-full"
        />
        <div class="mt-4px text-12px text-gray-500">
          到期后自动恢复原尾款并通知学员；建议设置 48 小时
        </div>
      </el-form-item>
    </el-form>

    <div class="mt-16px">
      <div class="mb-8px font-500">优惠记录</div>
      <el-table :data="discountRecords" size="small" border max-height="240">
        <el-table-column label="金额" width="100">
          <template #default="{ row }">{{ money(row.discountAmount) }}</template>
        </el-table-column>
        <el-table-column label="原因" prop="reason" min-width="160" show-overflow-tooltip />
        <el-table-column label="截止时间" width="170">
          <template #default="{ row }">
            {{ row.expireTime ? formatDate(row.expireTime) : '长期有效' }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="discountStatusType(row.status)">
              {{ discountStatusText(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column
          label="操作时间"
          prop="createTime"
          :formatter="dateFormatter"
          width="170"
        />
      </el-table>
    </div>

    <template #footer>
      <el-button @click="discountVisible = false">取 消</el-button>
      <el-button :loading="discountSubmitting" type="primary" @click="submitDiscount">
        确认优惠
      </el-button>
    </template>
  </Dialog>

  <!-- 编辑弹窗 -->
  <EnrollmentForm ref="formRef" @success="getList" />
</template>

<script setup lang="ts">
import dayjs from 'dayjs'
import { useClipboard } from '@vueuse/core'
import { dateFormatter, formatDate } from '@/utils/formatTime'
import download from '@/utils/download'
import {
  EnrollmentApi,
  type BalanceDiscountVO,
  type Enrollment
} from '@/api/maritime/enrollment'
import { CourseSessionApi, type CourseSession } from '@/api/maritime/session'
import EnrollmentForm from './EnrollmentForm.vue'

/** 报名记录 列表 */
defineOptions({ name: 'Enrollment' })

const message = useMessage() // 消息弹窗

const loading = ref(true) // 列表的加载中
const list = ref<Enrollment[]>([]) // 列表的数据
const total = ref(0) // 列表的总页数
const queryParams = reactive({
  pageNo: 1,
  pageSize: 10,
  enrollmentNo: undefined,
  realName: undefined,
  phone: undefined,
  enrollmentStatus: undefined,
  sessionId: undefined,
  createTime: []
})
const queryFormRef = ref() // 搜索的表单
const exportLoading = ref(false) // 导出的加载中

const sessionOptions = ref<CourseSession[]>([])

const statusText = (status?: string) => {
  const map: Record<string, string> = {
    PENDING_DEPOSIT: '待支付定金',
    DEPOSITED: '已付定金',
    PAID_OFF: '已付清/待开班',
    MANUAL_PROCESSING: '人工处理',
    COMPLETED: '已完成',
    CANCELLED: '已取消'
  }
  return map[status || ''] || status || '-'
}
type TagType = 'primary' | 'success' | 'info' | 'warning' | 'danger'
const statusTagType = (status?: string): TagType => {
  const map: Record<string, TagType> = {
    PENDING_DEPOSIT: 'info',
    DEPOSITED: 'warning',
    PAID_OFF: 'success',
    MANUAL_PROCESSING: 'danger',
    COMPLETED: 'success',
    CANCELLED: 'info'
  }
  return map[status || ''] || 'info'
}
const grouponStatusText = (status?: string) => {
  const map: Record<string, string> = {
    IN_PROGRESS: '进行中',
    SUCCESS: '已成团',
    DEGRADED: '已降级'
  }
  return map[status || ''] || status || '-'
}
const grouponTagType = (status?: string): TagType => {
  const map: Record<string, TagType> = {
    IN_PROGRESS: 'warning',
    SUCCESS: 'success',
    DEGRADED: 'info'
  }
  return map[status || ''] || 'info'
}
const money = (value?: string | number) => {
  if (value === null || value === undefined || value === '') return '-'
  const number = Number(value)
  return Number.isFinite(number) ? `¥ ${number.toFixed(2)}` : `¥ ${value}`
}

/** 班期展示：班级名称优先，没有名称时用班期编号 */
const sessionDisplay = (row: Enrollment) => {
  const main = row.sessionName || row.sessionCode || '-'
  const code = row.sessionName && row.sessionCode ? `（${row.sessionCode}）` : ''
  const date = row.sessionStartDate ? ` · ${row.sessionStartDate} 开班` : ''
  return `${main}${code}${date}`
}

const sessionOptionLabel = (session: CourseSession) => {
  const name = [session.sessionCode, session.sessionName].filter(Boolean).join(' · ')
  const date = session.startDate ? String(session.startDate).slice(0, 10) : ''
  return [name || `班期 ${session.id}`, date].filter(Boolean).join(' · ')
}

const grouponDisplay = (row: Enrollment) => {
  if (!row.grouponInviteCode) return '-'
  return row.grouponStatus
    ? `${row.grouponInviteCode}（${grouponStatusText(row.grouponStatus)}）`
    : row.grouponInviteCode
}

/** 查询列表 */
const getList = async () => {
  loading.value = true
  try {
    const data = await EnrollmentApi.getEnrollmentPage(queryParams)
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

/** 加载班期下拉选项 */
const loadSessionOptions = async () => {
  try {
    const data = await CourseSessionApi.getCourseSessionPage({ pageNo: 1, pageSize: 100 })
    sessionOptions.value = data.list || []
  } catch {
    sessionOptions.value = []
  }
}

/** 搜索按钮操作 */
const handleQuery = () => {
  queryParams.pageNo = 1
  getList()
}

/** 重置按钮操作 */
const resetQuery = () => {
  queryFormRef.value.resetFields()
  handleQuery()
}

/** 编辑操作 */
const formRef = ref()
const openForm = (id: number) => {
  formRef.value.open('update', id)
}

/** 详情弹窗 */
const detailVisible = ref(false)
const detailLoading = ref(false)
const currentDetail = ref<Enrollment>()
const openDetail = async (row: Enrollment) => {
  currentDetail.value = row
  detailVisible.value = true
  detailLoading.value = true
  try {
    // 详情接口会返回明文身份证号、学校、合格证更新所选日期
    const detail = await EnrollmentApi.getEnrollment(row.id).catch(() => null)
    if (detail && currentDetail.value?.id === row.id) {
      currentDetail.value = detail
    }
  } finally {
    detailLoading.value = false
  }
}

// 复制到剪贴板（legacy: true 兼容 HTTP 环境）
const { copy: copyToClipboard, isSupported: clipboardSupported } = useClipboard({ legacy: true })
const writeClipboard = async (text: string, successMsg: string) => {
  if (!clipboardSupported.value) {
    message.error('当前浏览器不支持复制，请手动复制')
    return
  }
  try {
    await copyToClipboard(text)
    message.success(successMsg)
  } catch {
    message.error('复制失败，请手动复制')
  }
}
const copyIdCard = async () => {
  const idCard = currentDetail.value?.idCard
  if (!idCard) {
    message.warning('暂无身份证号可复制')
    return
  }
  await writeClipboard(idCard, '身份证号已复制到剪贴板')
}

/** 从 18 位身份证号第 17 位推导性别：奇数为男，偶数为女 */
const genderFromIdCard = (idCard?: string) => {
  if (!idCard || idCard.length < 17) return '-'
  const digit = idCard.charAt(16)
  if (!/^\d$/.test(digit)) return '-'
  return Number(digit) % 2 === 1 ? '男' : '女'
}

const buildSummary = (detail: Enrollment) => {
  const sessionName = detail.sessionName || detail.sessionCode || '-'
  const school = detail.schoolName || '-'
  const name = detail.realName || '-'
  const idCard = detail.idCard || '-'
  const gender = genderFromIdCard(detail.idCard)
  const phone = detail.phone || '-'
  const trainingItem = detail.selectedCourseDates || detail.courseName || '-'
  return [
    '类型：用户下单',
    '订单详情：',
    `培训名称：${sessionName}`,
    `学校：${school}`,
    `姓名：${name}`,
    `性别：${gender}`,
    `身份证：${idCard}`,
    `联系电话：${phone}`,
    `培训项：${trainingItem}`
  ].join('\n')
}

const copySummary = async () => {
  if (!currentDetail.value) {
    message.warning('暂无报名详情可复制')
    return
  }
  await writeClipboard(buildSummary(currentDetail.value), '摘要已复制到剪贴板')
}

/** 导出按钮操作 */
const handleExport = async () => {
  try {
    await message.exportConfirm()
    exportLoading.value = true
    const data = await EnrollmentApi.exportEnrollment(queryParams)
    download.excel(data, '报名记录.xls')
  } catch {
  } finally {
    exportLoading.value = false
  }
}

// ==================== 尾款优惠 ====================

const discountVisible = ref(false)
const discountSubmitting = ref(false)
const discountTarget = ref<Enrollment>()
const discountRecords = ref<BalanceDiscountVO[]>([])
const discountFormRef = ref()
const discountForm = reactive({
  discountAmount: undefined as number | undefined,
  reason: '',
  expireTime: ''
})
const discountMax = computed(() => Number(discountTarget.value?.balanceAmount || 0))
const discountRules = {
  discountAmount: [{ required: true, message: '请输入优惠金额', trigger: 'change' }],
  reason: [{ required: true, message: '请输入优惠原因', trigger: 'blur' }]
}

const canDiscount = (row: Enrollment) =>
  ['DEPOSITED', 'MANUAL_PROCESSING'].includes(row.enrollmentStatus) &&
  Number(row.balanceAmount || 0) > 0

const discountStatusText = (status?: string) =>
  ({ ACTIVE: '生效中', EXPIRED: '已过期', SETTLED: '已结算' })[status || ''] || status || '-'
const discountStatusType = (status?: string): TagType => {
  if (status === 'ACTIVE') return 'success'
  if (status === 'SETTLED') return 'primary'
  return 'info'
}

const openBalanceDiscount = async (row: Enrollment) => {
  // 列表数据可能是旧快照，打开时拉最新详情
  const detail = await EnrollmentApi.getEnrollment(row.id).catch(() => null)
  discountTarget.value = detail || row
  discountForm.discountAmount = undefined
  discountForm.reason = ''
  discountForm.expireTime = dayjs().add(48, 'hour').format('YYYY-MM-DD HH:mm:ss')
  discountRecords.value = await EnrollmentApi.getBalanceDiscountList(row.id).catch(() => [])
  discountVisible.value = true
}

const submitDiscount = async () => {
  await discountFormRef.value.validate()
  if (!discountTarget.value) return
  discountSubmitting.value = true
  try {
    await EnrollmentApi.createBalanceDiscount({
      enrollmentId: discountTarget.value.id,
      discountAmount: discountForm.discountAmount!,
      reason: discountForm.reason,
      // 后端 LocalDateTime 按毫秒时间戳反序列化，这里把选择器的字符串转成时间戳
      expireTime: discountForm.expireTime ? dayjs(discountForm.expireTime).valueOf() : undefined
    })
    message.success('尾款优惠已生效')
    await getList()
    await openBalanceDiscount(discountTarget.value)
  } finally {
    discountSubmitting.value = false
  }
}

/** 初始化 **/
onMounted(() => {
  getList()
  loadSessionOptions()
})
</script>

<style scoped>
.enrollment-query-form :deep(.el-form-item) {
  margin-bottom: 16px;
}

.search-action-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.search-action-right {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-left: auto;
}

.detail-footer {
  display: flex;
  align-items: center;
  justify-content: flex-end;
}
</style>
