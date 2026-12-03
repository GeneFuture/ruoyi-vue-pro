<template>
  <div>
    <div class="schedule-toolbar">
      <div>
        <el-button type="primary" plain @click="openGenerate">
          <Icon icon="ep:magic-stick" class="mr-5px" />按规则生成
        </el-button>
        <span class="toolbar-tip">点击日期切换开放/关闭；有报名的日期不能删除</span>
      </div>
    </div>

    <el-table v-if="weeks.length && validItems.length" :data="weeks" border size="small">
      <el-table-column label="周次" width="150" fixed>
        <template #default="{ row }">{{ row.label }}</template>
      </el-table-column>
      <el-table-column v-for="item in validItems" :key="item.code" min-width="240">
        <template #header>
          <span>{{ item.code }} {{ item.name }}</span>
        </template>
        <template #default="{ row }">
          <div class="date-cell">
            <span
              v-for="option in optionsFor(item, row)"
              :key="option.date + option.period"
              class="date-chip"
              :class="{ closed: option.status === 'CLOSED' }"
            >
              <span class="date-chip-text" @click="toggleStatus(option)">
                {{ option.date.slice(5) }}
                {{ periodLabel(option.period) }}
                <span v-if="statsFor(item, option)" class="date-stat">
                  {{ statsFor(item, option)?.selectedCount }}人
                </span>
              </span>
              <Icon
                icon="ep:close"
                class="date-chip-close"
                @click.stop="removeDate(item, option)"
              />
            </span>
            <el-button link type="primary" size="small" @click="openAddDate(item)">
              <Icon icon="ep:plus" />
            </el-button>
          </div>
        </template>
      </el-table-column>
    </el-table>
    <el-empty v-else description="请先填写月班开始/结束日期，并配置证书" />
  </div>

  <!-- 添加日期 -->
  <Dialog v-model="addVisible" title="添加日期" width="440px">
    <el-form label-width="80px">
      <el-form-item label="证书">
        <el-select v-model="addForm.code" placeholder="选择证书" class="!w-full">
          <el-option
            v-for="item in validItems"
            :key="item.code"
            :label="`${item.code} ${item.name}`"
            :value="item.code"
          />
        </el-select>
      </el-form-item>
      <el-form-item label="日期">
        <el-date-picker
          v-model="addForm.date"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="选择日期"
          :disabled-date="disabledDate"
          class="!w-full"
        />
      </el-form-item>
      <el-form-item label="时段">
        <el-radio-group v-model="addForm.period">
          <el-radio value="AM">上午</el-radio>
          <el-radio value="PM">下午</el-radio>
          <el-radio value="ALL">全天</el-radio>
        </el-radio-group>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" @click="confirmAddDate">确定</el-button>
      <el-button @click="addVisible = false">取消</el-button>
    </template>
  </Dialog>

  <!-- 按规则生成 -->
  <Dialog v-model="generateVisible" title="按规则生成日期" width="760px">
    <el-form label-width="90px">
      <el-form-item label="生成范围">
        <el-date-picker
          v-model="generateForm.startDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="开始日期"
          class="!w-160px"
        />
        <span class="mx-8px">~</span>
        <el-date-picker
          v-model="generateForm.endDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="结束日期"
          class="!w-160px"
        />
      </el-form-item>
      <el-form-item label="停开日期">
        <el-date-picker
          v-model="generateForm.closedDates"
          type="dates"
          value-format="YYYY-MM-DD"
          placeholder="选择停开日期（可多选）"
          class="!w-full"
        />
      </el-form-item>
      <el-form-item label="每周规则">
        <div class="rule-list">
          <div v-for="(rule, index) in generateForm.rules" :key="index" class="rule-row">
            <el-select v-model="rule.code" placeholder="证书" class="!w-140px">
              <el-option
                v-for="item in validItems"
                :key="item.code"
                :label="`${item.code} ${item.name}`"
                :value="item.code"
              />
            </el-select>
            <el-select v-model="rule.weekday" placeholder="星期" class="!w-110px">
              <el-option
                v-for="day in weekdays"
                :key="day.value"
                :label="day.label"
                :value="day.value"
              />
            </el-select>
            <el-select v-model="rule.period" placeholder="时段" class="!w-110px">
              <el-option label="上午" value="AM" />
              <el-option label="下午" value="PM" />
              <el-option label="全天" value="ALL" />
            </el-select>
            <el-checkbox v-model="rule.enabled">启用</el-checkbox>
            <el-button link type="danger" @click="removeRule(index)">
              <Icon icon="ep:delete" />
            </el-button>
          </div>
          <el-button link type="primary" @click="addRule">
            <Icon icon="ep:plus" class="mr-5px" />添加规则
          </el-button>
        </div>
      </el-form-item>
    </el-form>
    <template #footer>
      <el-button type="primary" :loading="generating" @click="doGenerate">生成</el-button>
      <el-button @click="generateVisible = false">取消</el-button>
    </template>
  </Dialog>
</template>

<script setup lang="ts">
  import dayjs from 'dayjs'
  import { ElMessageBox } from 'element-plus'
  import {
    generateCertUpdatePreview,
    type CertUpdateDateStats,
    type CertUpdateGenerateRule,
    type OptionalFeeDateOption,
    type OptionalFeeItem
  } from '@/api/maritime/certUpdate'

  defineOptions({ name: 'CertScheduleEditor' })

  const props = defineProps<{
    modelValue: OptionalFeeItem[]
    startDate?: string
    endDate?: string
    dateStats?: CertUpdateDateStats[]
  }>()
  const emit = defineEmits(['update:modelValue'])
  const message = useMessage()

  const items = computed({
    get: () => props.modelValue || [],
    set: (value) => emit('update:modelValue', value)
  })
  const validItems = computed(() => items.value.filter((item) => item.code))

  const weeks = computed(() => {
    if (!props.startDate || !props.endDate) {
      return []
    }
    const start = dayjs(props.startDate)
    const end = dayjs(props.endDate)
    if (start.isAfter(end)) {
      return []
    }
    let cursor = start.subtract((start.day() + 6) % 7, 'day') // 周一
    const result: { key: string; label: string; start: string; end: string }[] = []
    while (!cursor.isAfter(end)) {
      const weekStart = cursor
      const weekEnd = cursor.add(6, 'day')
      result.push({
        key: weekStart.format('YYYY-MM-DD'),
        label: `${weekStart.format('MM/DD')} - ${weekEnd.format('MM/DD')}`,
        start: weekStart.format('YYYY-MM-DD'),
        end: weekEnd.format('YYYY-MM-DD')
      })
      cursor = cursor.add(7, 'day')
    }
    return result
  })

  const optionsFor = (item: OptionalFeeItem, week: { start: string; end: string }) => {
    return (item.dateOptions || [])
      .filter((option) => option.date >= week.start && option.date <= week.end)
      .sort((a, b) => (a.date + a.period).localeCompare(b.date + b.period))
  }

  const statsFor = (item: OptionalFeeItem, option: OptionalFeeDateOption) => {
    return (props.dateStats || []).find(
      (stat) => stat.code === item.code && stat.date === option.date && stat.period === option.period
    )
  }

  const emitChange = () => {
    emit('update:modelValue', [...items.value])
  }

  const toggleStatus = (option: OptionalFeeDateOption) => {
    option.status = option.status === 'CLOSED' ? 'OPEN' : 'CLOSED'
    emitChange()
  }

  const removeDate = (item: OptionalFeeItem, option: OptionalFeeDateOption) => {
    const stat = statsFor(item, option)
    if (stat && stat.selectedCount > 0) {
      message.warning('该日期已有报名，不能删除，请改为关闭')
      return
    }
    item.dateOptions = (item.dateOptions || []).filter(
      (item) => !(item.date === option.date && item.period === option.period)
    )
    emitChange()
  }

  // ==================== 添加日期 ====================

  const addVisible = ref(false)
  const addForm = reactive({ code: '', date: '', period: 'AM' })

  const openAddDate = (item: OptionalFeeItem) => {
    addForm.code = item.code
    addForm.date = props.startDate || ''
    addForm.period = defaultPeriod(item.code)
    addVisible.value = true
  }

  const disabledDate = (date: Date) => {
    const value = dayjs(date).format('YYYY-MM-DD')
    return (
      (!!props.startDate && value < props.startDate) || (!!props.endDate && value > props.endDate)
    )
  }

  const confirmAddDate = () => {
    if (!addForm.code || !addForm.date) {
      message.warning('请选择证书和日期')
      return
    }
    const item = items.value.find((item) => item.code === addForm.code)
    if (!item) {
      return
    }
    item.dateOptions = item.dateOptions || []
    const exists = item.dateOptions.some(
      (option) => option.date === addForm.date && option.period === addForm.period
    )
    if (exists) {
      message.warning('该日期和时段已存在')
      return
    }
    item.dateOptions.push({ date: addForm.date, period: addForm.period, status: 'OPEN' })
    item.dateOptions.sort((a, b) => (a.date + a.period).localeCompare(b.date + b.period))
    emitChange()
    addVisible.value = false
  }

  // ==================== 按规则生成 ====================

  const periodLabel = (period: string) => {
    if (period === 'AM') return '上午'
    if (period === 'PM') return '下午'
    return '全天'
  }

  /** Z01 周四+周五为全天课程，默认时段用全天；其余证书默认上午 */
  const defaultPeriod = (code?: string) => (code === 'Z01' ? 'ALL' : 'AM')

  const weekdays = [
    { value: 1, label: '周一' },
    { value: 2, label: '周二' },
    { value: 3, label: '周三' },
    { value: 4, label: '周四' },
    { value: 5, label: '周五' },
    { value: 6, label: '周六' },
    { value: 7, label: '周日' }
  ]

  const generateVisible = ref(false)
  const generating = ref(false)
  const generateForm = reactive<{
    startDate: string
    endDate: string
    rules: CertUpdateGenerateRule[]
    closedDates: string[]
  }>({
    startDate: '',
    endDate: '',
    rules: [],
    closedDates: []
  })

  const defaultRules = (): CertUpdateGenerateRule[] => {
    const rules: CertUpdateGenerateRule[] = []
    for (const item of validItems.value) {
      if (item.code === 'Z01') {
        rules.push({ code: 'Z01', weekday: 4, period: 'ALL', enabled: true })
        rules.push({ code: 'Z01', weekday: 5, period: 'ALL', enabled: true })
      } else if (item.code === 'Z02') {
        rules.push({ code: 'Z02', weekday: 3, period: 'AM', enabled: true })
      } else if (item.code === 'Z04') {
        rules.push({ code: 'Z04', weekday: 3, period: 'PM', enabled: true })
      } else {
        rules.push({ code: item.code, weekday: 3, period: 'AM', enabled: true })
      }
    }
    return rules
  }

  const openGenerate = () => {
    generateForm.startDate = props.startDate || ''
    generateForm.endDate = props.endDate || ''
    generateForm.rules = defaultRules()
    generateForm.closedDates = []
    generateVisible.value = true
  }

  const addRule = () => {
    const code = validItems.value[0]?.code || ''
    generateForm.rules.push({ code, weekday: 3, period: defaultPeriod(code), enabled: true })
  }

  const removeRule = (index: number) => {
    generateForm.rules.splice(index, 1)
  }

  const doGenerate = async () => {
    if (!generateForm.startDate || !generateForm.endDate) {
      message.warning('请选择生成范围')
      return
    }
    if (generateForm.rules.length === 0) {
      message.warning('请至少配置一条每周规则')
      return
    }
    const hasDates = validItems.value.some((item) => (item.dateOptions || []).length > 0)
    if (hasDates) {
      await ElMessageBox.confirm('生成会覆盖现有日期，是否继续？', '提示', { type: 'warning' })
    }
    generating.value = true
    try {
      const data = await generateCertUpdatePreview({
        startDate: generateForm.startDate,
        endDate: generateForm.endDate,
        items: validItems.value,
        rules: generateForm.rules,
        closedDates: generateForm.closedDates
      })
      const previewItems: OptionalFeeItem[] = data.items || []
      const oldMap = new Map(items.value.map((item) => [item.code, item]))
      const merged = previewItems.map((item) => ({
        ...oldMap.get(item.code),
        ...item,
        dateOptions: item.dateOptions || []
      }))
      emit('update:modelValue', merged)
      message.success(`已生成 ${data.totalCount || 0} 个日期`)
      generateVisible.value = false
    } finally {
      generating.value = false
    }
  }
</script>

<style scoped>
  .schedule-toolbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 10px;
  }

  .toolbar-tip {
    margin-left: 12px;
    color: var(--el-text-color-secondary);
    font-size: 12px;
  }

  .date-cell {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
    align-items: center;
    min-height: 32px;
  }

  .date-chip {
    display: inline-flex;
    align-items: center;
    padding: 2px 6px;
    border: 1px solid var(--el-color-success);
    border-radius: 4px;
    color: var(--el-color-success);
    font-size: 12px;
    cursor: pointer;
    user-select: none;
  }

  .date-chip.closed {
    border-color: var(--el-border-color);
    color: var(--el-text-color-secondary);
  }

  .date-chip-text {
    display: inline-flex;
    align-items: center;
    gap: 2px;
  }

  .date-stat {
    color: var(--el-color-warning);
  }

  .date-chip-close {
    margin-left: 4px;
    font-size: 12px;
  }

  .date-chip-close:hover {
    color: var(--el-color-danger);
  }

  .rule-list {
    width: 100%;
  }

  .rule-row {
    display: flex;
    align-items: center;
    gap: 8px;
    margin-bottom: 8px;
  }
</style>
