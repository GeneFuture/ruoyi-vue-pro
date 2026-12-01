<template>
  <div>
    <div class="fee-toolbar">
      <el-button link type="primary" @click="addItem">
        <Icon icon="ep:plus" class="mr-5px" />添加证书
      </el-button>
      <el-select
        v-model="templateId"
        placeholder="从费用模板带入"
        clearable
        class="!w-240px"
        @change="applyTemplate"
      >
        <el-option v-for="t in templates" :key="t.id" :label="t.name" :value="t.id" />
      </el-select>
    </div>

    <el-table :data="items" size="small" border>
      <el-table-column label="启用" width="60" align="center">
        <template #default="{ row }">
          <el-checkbox v-model="row.enabled" />
        </template>
      </el-table-column>
      <el-table-column label="代号" width="100">
        <template #default="{ row }">
          <el-input v-model="row.code" placeholder="Z01" />
        </template>
      </el-table-column>
      <el-table-column label="名称" min-width="160">
        <template #default="{ row }">
          <el-input v-model="row.name" placeholder="基本安全更新" />
        </template>
      </el-table-column>
      <el-table-column label="金额（元）" width="140">
        <template #default="{ row }">
          <el-input-number
            v-model="row.amount"
            :min="0"
            :precision="2"
            controls-position="right"
            class="!w-full"
          />
        </template>
      </el-table-column>
      <el-table-column label="关联课程" min-width="220">
        <template #default="{ row }">
          <el-select v-model="row.courseId" filterable placeholder="选择课程" class="!w-full">
            <el-option v-for="c in courses" :key="c.id" :label="c.name" :value="c.id!" />
          </el-select>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="70" align="center">
        <template #default="{ $index }">
          <el-button link type="danger" @click="removeItem($index)">
            <Icon icon="ep:delete" />
          </el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup lang="ts">
  import { FeeTemplateApi } from '@/api/maritime/feeTemplate'
  import type { Course } from '@/api/maritime/course'
  import type { OptionalFeeItem } from '@/api/maritime/certUpdate'

  defineOptions({ name: 'CertFeeEditor' })

  const props = defineProps<{
    modelValue: OptionalFeeItem[]
    courses: Course[]
  }>()
  const emit = defineEmits(['update:modelValue'])
  const message = useMessage()

  const items = computed({
    get: () => props.modelValue || [],
    set: (value) => emit('update:modelValue', value)
  })

  const templates = ref<any[]>([])
  const templateId = ref<number>()

  const loadTemplates = async () => {
    const data = await FeeTemplateApi.getFeeTemplatePage({ pageNo: 1, pageSize: 100 })
    templates.value = data.list || []
  }

  const applyTemplate = async (id?: number) => {
    if (!id) {
      return
    }
    const template = await FeeTemplateApi.getFeeTemplate(id)
    const templateItems: OptionalFeeItem[] = template.optionalFeeItems || []
    if (templateItems.length === 0) {
      message.warning('该费用模板没有配置可选证书')
      return
    }
    // 按证书代号合并，保留已配置的日期
    const oldMap = new Map(items.value.map((item) => [item.code, item]))
    const merged = templateItems.map((item) => ({
      ...item,
      enabled: item.enabled !== false,
      dateOptions: oldMap.get(item.code)?.dateOptions || []
    }))
    emit('update:modelValue', merged)
    message.success('已带入费用模板')
  }

  const addItem = () => {
    emit('update:modelValue', [
      ...items.value,
      { code: '', name: '', amount: 0, courseId: undefined, enabled: true, dateOptions: [] }
    ])
  }

  const removeItem = (index: number) => {
    const list = [...items.value]
    list.splice(index, 1)
    emit('update:modelValue', list)
  }

  onMounted(loadTemplates)
</script>

<style scoped>
  .fee-toolbar {
    display: flex;
    align-items: center;
    justify-content: space-between;
    margin-bottom: 8px;
  }
</style>
