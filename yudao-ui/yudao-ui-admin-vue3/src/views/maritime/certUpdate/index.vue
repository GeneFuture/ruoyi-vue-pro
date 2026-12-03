<template>
  <ContentWrap>
    <el-form
      ref="queryFormRef"
      class="-mb-15px"
      :model="queryParams"
      :inline="true"
      label-width="80px"
    >
      <el-form-item label="月班名称" prop="name">
        <el-input
          v-model="queryParams.name"
          placeholder="请输入月班名称"
          clearable
          class="!w-220px"
          @keyup.enter="handleQuery"
        />
      </el-form-item>
      <el-form-item label="状态" prop="sessionStatus">
        <el-select v-model="queryParams.sessionStatus" placeholder="全部" clearable class="!w-140px">
          <el-option label="草稿" value="DRAFT" />
          <el-option label="招生中" value="OPEN" />
          <el-option label="已关闭" value="CANCELLED" />
        </el-select>
      </el-form-item>
      <el-form-item label="开班日期" prop="startDate">
        <el-date-picker
          v-model="queryParams.startDate"
          value-format="YYYY-MM-DD"
          type="daterange"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          class="!w-240px"
        />
      </el-form-item>
      <el-form-item>
        <el-button type="primary" @click="handleQuery">
          <Icon icon="ep:search" class="mr-5px" />搜索
        </el-button>
        <el-button @click="resetQuery"><Icon icon="ep:refresh" class="mr-5px" />重置</el-button>
        <el-button
          v-hasPermi="['maritime:cert-update:create']"
          type="primary"
          plain
          @click="openForm()"
        >
          <Icon icon="ep:plus" class="mr-5px" />新建月班
        </el-button>
      </el-form-item>
    </el-form>
  </ContentWrap>

  <ContentWrap>
    <el-table v-loading="loading" :data="list" :stripe="true" :show-overflow-tooltip="true">
      <el-table-column label="月班" min-width="240px">
        <template #default="{ row }">
          <div class="cell-main">{{ row.sessionName }}</div>
          <div class="cell-sub">{{ row.sessionCode }}</div>
        </template>
      </el-table-column>
      <el-table-column label="开班日期" min-width="200px">
        <template #default="{ row }">{{ row.startDate }} ~ {{ row.endDate }}</template>
      </el-table-column>
      <el-table-column label="报名单" width="150px" align="center">
        <template #default="{ row }">
          {{ row.enrolledCount ?? 0 }} / {{ row.maxStudents }}
          <div class="cell-sub">剩余 {{ row.remainingCount ?? 0 }} 单</div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100px" align="center">
        <template #default="{ row }">
          <el-tag :type="statusType(row.sessionStatus)">{{ statusLabel(row.sessionStatus) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column
        label="创建时间"
        align="center"
        prop="createTime"
        :formatter="dateFormatter"
        width="180px"
      />
      <el-table-column label="操作" align="center" width="260px" fixed="right">
        <template #default="{ row }">
          <el-button
            v-hasPermi="['maritime:cert-update:update']"
            link
            type="primary"
            :disabled="row.sessionStatus === 'CANCELLED'"
            @click="openForm(row.id)"
          >
            编辑
          </el-button>
          <el-button
            v-hasPermi="['maritime:cert-update:query']"
            link
            type="primary"
            @click="openStats(row)"
          >
            人数
          </el-button>
          <el-button
            v-hasPermi="['maritime:cert-update:create']"
            link
            type="primary"
            @click="openCopy(row)"
          >
            复制
          </el-button>
          <el-button
            v-hasPermi="['maritime:cert-update:close']"
            link
            type="danger"
            :disabled="row.sessionStatus === 'CANCELLED'"
            @click="handleClose(row)"
          >
            关闭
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

  <CertUpdateBatchForm ref="formRef" @success="getList" />

  <!-- 复制上一月 -->
  <Dialog v-model="copyVisible" title="复制上一月" width="480px">
    <el-form label-width="90px">
      <el-form-item label="新月班名称">
        <el-input v-model="copyForm.sessionName" placeholder="不填则沿用源名称" />
      </el-form-item>
      <el-form-item label="开始日期">
        <el-date-picker
          v-model="copyForm.startDate"
          type="date"
          value-format="YYYY-MM-DD"
          class="!w-full"
        />
      </el-form-item>
      <el-form-item label="结束日期">
        <el-date-picker
          v-model="copyForm.endDate"
          type="date"
          value-format="YYYY-MM-DD"
          class="!w-full"
        />
      </el-form-item>
      <el-form-item label="说明">
        <span class="cell-sub">复制证书/价格，并按每周规则重新生成日期，保存为草稿</span>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="copyLoading" @click="submitCopy">确定</el-button>
      <el-button @click="copyVisible = false">取消</el-button>
    </template>
  </Dialog>

  <!-- 日期人数 -->
  <Dialog v-model="statsVisible" title="日期报名人数" width="720px">
    <el-table v-loading="statsLoading" :data="statsList" size="small" max-height="460">
      <el-table-column label="证书" width="150px">
        <template #default="{ row }">{{ row.code }} {{ row.name }}</template>
      </el-table-column>
      <el-table-column label="日期" prop="date" width="120px" />
      <el-table-column label="时段" width="80px">
        <template #default="{ row }">
          {{ row.period === 'AM' ? '上午' : row.period === 'PM' ? '下午' : '全天' }}
        </template>
      </el-table-column>
      <el-table-column label="已选（含待支付）" prop="selectedCount" width="140px" align="center" />
      <el-table-column label="已支付" prop="paidCount" width="100px" align="center" />
    </el-table>
    <template #footer>
      <el-button @click="statsVisible = false">关闭</el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
  import dayjs from 'dayjs'
  import { ElMessageBox } from 'element-plus'
  import { dateFormatter } from '@/utils/formatTime'
  import {
    closeCertUpdateBatch,
    copyCertUpdateBatch,
    getCertUpdateBatchPage,
    getCertUpdateDateStats,
    type CertUpdateBatch,
    type CertUpdateDateStats
  } from '@/api/maritime/certUpdate'
  import CertUpdateBatchForm from './CertUpdateBatchForm.vue'

  defineOptions({ name: 'CertUpdateBatch' })

  const message = useMessage()
  const loading = ref(false)
  const list = ref<CertUpdateBatch[]>([])
  const total = ref(0)
  const queryFormRef = ref()
  const formRef = ref()
  const queryParams = reactive({
    pageNo: 1,
    pageSize: 10,
    name: '',
    sessionStatus: '',
    startDate: undefined as string[] | undefined
  })

  const statusLabel = (status: string) => {
    if (status === 'OPEN') return '招生中'
    if (status === 'CANCELLED') return '已关闭'
    return '草稿'
  }
  const statusType = (status: string) => {
    if (status === 'OPEN') return 'success'
    if (status === 'CANCELLED') return 'danger'
    return 'info'
  }

  const getList = async () => {
    loading.value = true
    try {
      const data = await getCertUpdateBatchPage({ ...queryParams })
      list.value = data.list || []
      total.value = data.total || 0
    } finally {
      loading.value = false
    }
  }

  const handleQuery = () => {
    queryParams.pageNo = 1
    getList()
  }

  const resetQuery = () => {
    queryFormRef.value?.resetFields()
    queryParams.startDate = undefined
    handleQuery()
  }

  const openForm = (id?: number) => {
    formRef.value?.open(id)
  }

  const handleClose = async (row: CertUpdateBatch) => {
    await ElMessageBox.confirm(
      `确认关闭「${row.sessionName}」？关闭后小程序不再展示，已生成订单不受影响。`,
      '提示',
      { type: 'warning' }
    )
    await closeCertUpdateBatch(row.id!)
    message.success('已关闭')
    await getList()
  }

  // ==================== 复制 ====================

  const copyVisible = ref(false)
  const copyLoading = ref(false)
  const copyForm = reactive({
    sourceId: 0,
    sessionName: '',
    startDate: '',
    endDate: ''
  })

  const openCopy = (row: CertUpdateBatch) => {
    copyForm.sourceId = row.id!
    copyForm.sessionName = `${row.sessionName}（复制）`
    copyForm.startDate = dayjs(row.startDate).add(1, 'month').format('YYYY-MM-DD')
    copyForm.endDate = dayjs(row.endDate).add(1, 'month').format('YYYY-MM-DD')
    copyVisible.value = true
  }

  const submitCopy = async () => {
    if (!copyForm.startDate || !copyForm.endDate) {
      message.warning('请选择新的起止日期')
      return
    }
    copyLoading.value = true
    try {
      await copyCertUpdateBatch({ ...copyForm })
      message.success('复制成功，已保存为草稿')
      copyVisible.value = false
      await getList()
    } finally {
      copyLoading.value = false
    }
  }

  // ==================== 日期人数 ====================

  const statsVisible = ref(false)
  const statsLoading = ref(false)
  const statsList = ref<CertUpdateDateStats[]>([])

  const openStats = async (row: CertUpdateBatch) => {
    statsVisible.value = true
    statsLoading.value = true
    try {
      statsList.value = (await getCertUpdateDateStats(row.id!)) || []
    } finally {
      statsLoading.value = false
    }
  }

  onMounted(getList)
</script>

<style scoped>
  .cell-main {
    font-weight: 500;
  }

  .cell-sub {
    color: var(--el-text-color-secondary);
    font-size: 12px;
  }
</style>
