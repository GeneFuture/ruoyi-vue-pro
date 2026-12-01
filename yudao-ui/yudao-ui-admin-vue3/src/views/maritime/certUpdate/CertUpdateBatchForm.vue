<template>
  <Dialog v-model="dialogVisible" :title="dialogTitle" width="1100px">
    <el-alert
      v-if="readonly"
      type="warning"
      :closable="false"
      show-icon
      title="该月班已关闭，不能编辑；如需调整请复制上一月"
      class="mb-12px"
    />
    <div class="form-scroll">
      <el-form
        ref="formRef"
        v-loading="formLoading"
        :model="formData"
        :rules="formRules"
        label-width="90px"
      >
        <el-divider content-position="left">基本信息</el-divider>
        <el-row :gutter="20">
          <el-col :span="12">
            <el-form-item label="月班名称" prop="sessionName">
              <el-input v-model="formData.sessionName" placeholder="如：2026年11-12月合格证更新" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="开始日期" prop="startDate">
              <el-date-picker
                v-model="formData.startDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="开始日期"
                class="!w-full"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="结束日期" prop="endDate">
              <el-date-picker
                v-model="formData.endDate"
                type="date"
                value-format="YYYY-MM-DD"
                placeholder="结束日期"
                class="!w-full"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="报名单上限" prop="maxStudents">
              <el-input-number
                v-model="formData.maxStudents"
                :min="1"
                :max="9999"
                controls-position="right"
                class="!w-full"
              />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="状态" prop="sessionStatus">
              <el-select v-model="formData.sessionStatus" class="!w-full">
                <el-option label="草稿" value="DRAFT" />
                <el-option label="招生中" value="OPEN" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="说明">
              <span class="form-tip">只限制报名单数量，不限制单个日期/证书人数</span>
            </el-form-item>
          </el-col>
          <el-col :span="24">
            <el-form-item label="退费说明" prop="refundPolicyText">
              <el-input
                v-model="formData.refundPolicyText"
                type="textarea"
                :rows="3"
                maxlength="2000"
                show-word-limit
                placeholder="如：开班前可申请退费，开班后不支持退费…"
              />
            </el-form-item>
          </el-col>
        </el-row>

        <el-divider content-position="left">证书与价格</el-divider>
        <CertFeeEditor v-model="formData.items" :courses="courses" />

        <el-divider content-position="left">排班日历</el-divider>
        <CertScheduleEditor
          v-model="formData.items"
          :start-date="formData.startDate"
          :end-date="formData.endDate"
          :date-stats="dateStats"
        />

        <SessionVenuePanel ref="venuePanelRef" />

        <el-divider content-position="left">学生端预览</el-divider>
        <CertPreview
          :items="formData.items"
          :title="formData.sessionName"
          :start-date="formData.startDate"
          :end-date="formData.endDate"
        />
      </el-form>
    </div>
    <template #footer>
      <el-button type="primary" :disabled="readonly" :loading="formLoading" @click="submitForm">
        确 定
      </el-button>
      <el-button @click="dialogVisible = false">取 消</el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
  import dayjs from 'dayjs'
  import { CourseApi, type Course } from '@/api/maritime/course'
  import {
    createCertUpdateBatch,
    getCertUpdateBatch,
    getCertUpdateDateStats,
    updateCertUpdateBatch,
    type CertUpdateBatch,
    type CertUpdateDateStats,
    type OptionalFeeItem
  } from '@/api/maritime/certUpdate'
  import CertFeeEditor from './CertFeeEditor.vue'
  import CertScheduleEditor from './CertScheduleEditor.vue'
  import CertPreview from './CertPreview.vue'
  import SessionVenuePanel from '../session/SessionVenuePanel.vue'

  defineOptions({ name: 'CertUpdateBatchForm' })

  const emit = defineEmits(['success'])
  const message = useMessage()

  const dialogVisible = ref(false)
  const dialogTitle = ref('新建合格证更新月班')
  const formLoading = ref(false)
  const readonly = ref(false)
  const formRef = ref()
  const venuePanelRef = ref()
  const courses = ref<Course[]>([])
  const dateStats = ref<CertUpdateDateStats[]>([])

  const defaultItems = (): OptionalFeeItem[] => [
    { code: 'Z01', name: '基本安全更新', amount: 400, enabled: true, dateOptions: [] },
    { code: 'Z02', name: '精通艇筏更新', amount: 200, enabled: true, dateOptions: [] },
    { code: 'Z04', name: '高级消防更新', amount: 200, enabled: true, dateOptions: [] }
  ]

  const formData = reactive<CertUpdateBatch>({
    id: undefined,
    sessionName: '',
    startDate: '',
    endDate: '',
    maxStudents: 30,
    sessionStatus: 'DRAFT',
    items: defaultItems(),
    refundPolicyText: '',
    updateTime: undefined
  })

  const formRules = reactive({
    sessionName: [{ required: true, message: '请输入月班名称', trigger: 'blur' }],
    startDate: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
    endDate: [
      { required: true, message: '请选择结束日期', trigger: 'change' },
      {
        validator: (_rule: any, value: string, callback: any) => {
          if (!value || !formData.startDate) {
            callback()
            return
          }
          if (dayjs(value).isBefore(dayjs(formData.startDate), 'day')) {
            callback(new Error('结束日期不能早于开始日期'))
            return
          }
          callback()
        },
        trigger: 'change'
      }
    ],
    maxStudents: [{ required: true, message: '请输入报名单上限', trigger: 'blur' }],
    sessionStatus: [{ required: true, message: '请选择状态', trigger: 'change' }]
  })

  const loadCourses = async () => {
    const data = await CourseApi.getCoursePage({ pageNo: 1, pageSize: 200 })
    courses.value = data.list || []
  }

  const applyDefaultCourseIds = () => {
    for (const item of formData.items) {
      const course = courses.value.find((course) => (course.name || '').includes(`（${item.code}）`))
      if (course?.id) {
        item.courseId = course.id
      }
    }
  }

  const open = async (id?: number) => {
    dialogVisible.value = true
    readonly.value = false
    dateStats.value = []
    formData.id = undefined
    formData.sessionName = ''
    formData.startDate = ''
    formData.endDate = ''
    formData.maxStudents = 30
    formData.sessionStatus = 'DRAFT'
    formData.items = defaultItems()
    formData.refundPolicyText = ''
    formData.updateTime = undefined
    formRef.value?.clearValidate()
    // 面板复用同一实例：先重置，避免残留上一个月班的学校信息
    await nextTick()
    venuePanelRef.value?.reset()
    if (courses.value.length === 0) {
      await loadCourses()
    }
    if (!id) {
      dialogTitle.value = '新建合格证更新月班'
      applyDefaultCourseIds()
      return
    }
    dialogTitle.value = '编辑合格证更新月班'
    formLoading.value = true
    try {
      const data = await getCertUpdateBatch(id)
      formData.id = data.id
      formData.sessionName = data.sessionName
      formData.startDate = data.startDate
      formData.endDate = data.endDate
      formData.maxStudents = data.maxStudents
      formData.sessionStatus = data.sessionStatus
      formData.refundPolicyText = data.refundPolicyText || ''
      formData.updateTime = data.updateTime
      formData.items = (data.items || []).map((item) => ({
        ...item,
        enabled: item.enabled !== false,
        dateOptions: (item.dateOptions || []).map((option) => ({
          ...option,
          status: option.status || 'OPEN'
        }))
      }))
      readonly.value = data.sessionStatus === 'CANCELLED'
      await venuePanelRef.value?.fill(data.venue)
      dateStats.value = await getCertUpdateDateStats(id).catch(() => [])
    } finally {
      formLoading.value = false
    }
  }
  defineExpose({ open })

  const validateItems = () => {
    const items = (formData.items || []).filter((item) => item.enabled !== false)
    if (items.length === 0) {
      message.warning('请至少配置一个证书')
      return false
    }
    for (const item of items) {
      if (!item.code || !item.name || item.amount == null || !item.courseId) {
        message.warning(`请完善证书 ${item.code || ''} 的代号、名称、金额和关联课程`)
        return false
      }
      if (!item.dateOptions || item.dateOptions.length === 0) {
        message.warning(`请为 ${item.code} 配置至少一个日期`)
        return false
      }
    }
    return true
  }

  const submitForm = async () => {
    if (readonly.value) {
      return
    }
    await formRef.value.validate()
    await venuePanelRef.value?.validate()
    if (!validateItems()) {
      return
    }
    formLoading.value = true
    try {
      const payload: CertUpdateBatch = {
        id: formData.id,
        sessionName: formData.sessionName,
        startDate: formData.startDate,
        endDate: formData.endDate,
        maxStudents: formData.maxStudents,
        sessionStatus: formData.sessionStatus,
        items: formData.items,
        refundPolicyText: formData.refundPolicyText,
        venue: venuePanelRef.value?.getData(),
        updateTime: formData.updateTime
      }
      if (payload.id) {
        await updateCertUpdateBatch(payload)
        message.success('修改成功')
      } else {
        await createCertUpdateBatch(payload)
        message.success('新增成功')
      }
      dialogVisible.value = false
      emit('success')
    } finally {
      formLoading.value = false
    }
  }
</script>

<style scoped>
  .form-scroll {
    max-height: 68vh;
    padding-right: 8px;
    overflow-y: auto;
  }

  .form-tip {
    color: var(--el-text-color-secondary);
    font-size: 12px;
  }
</style>
