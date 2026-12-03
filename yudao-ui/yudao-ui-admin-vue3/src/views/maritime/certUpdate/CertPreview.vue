<template>
  <div class="cert-preview">
    <div class="preview-head">
      <span class="preview-title">{{ title || '合格证更新' }}</span>
      <span v-if="startDate" class="preview-sub">{{ startDate }} ~ {{ endDate }}</span>
    </div>
    <div v-for="item in validItems" :key="item.code" class="cert-card">
      <div class="cert-head">
        <span class="cert-code">{{ item.code }}</span>
        <span class="cert-name">{{ item.name }}</span>
        <span class="cert-price">¥{{ item.amount ?? 0 }}</span>
      </div>
      <div class="cert-dates">
        <el-tag
          v-for="option in openOptions(item)"
          :key="option.date + option.period"
          type="success"
          size="small"
        >
          {{ option.date.slice(5) }} {{ periodLabel(option.period) }}
        </el-tag>
        <span v-if="openOptions(item).length === 0" class="empty-tip">暂无可报名日期</span>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
  import dayjs from 'dayjs'
  import type { OptionalFeeItem } from '@/api/maritime/certUpdate'

  defineOptions({ name: 'CertPreview' })

  const props = defineProps<{
    items: OptionalFeeItem[]
    title?: string
    startDate?: string
    endDate?: string
  }>()

  const validItems = computed(() =>
    (props.items || []).filter((item) => item.code && item.enabled !== false)
  )

  const periodLabel = (period: string) => {
    if (period === 'AM') return '上午'
    if (period === 'PM') return '下午'
    return '全天'
  }

  const openOptions = (item: OptionalFeeItem) => {
    const today = dayjs().format('YYYY-MM-DD')
    return (item.dateOptions || [])
      .filter((option) => option.status !== 'CLOSED' && option.date >= today)
      .sort((a, b) => (a.date + a.period).localeCompare(b.date + b.period))
  }
</script>

<style scoped>
  .cert-preview {
    padding: 12px;
    background: #f5f5f7;
    border-radius: 8px;
  }

  .preview-head {
    display: flex;
    gap: 12px;
    align-items: baseline;
    margin-bottom: 10px;
  }

  .preview-title {
    font-size: 16px;
    font-weight: 600;
  }

  .preview-sub {
    color: var(--el-text-color-secondary);
    font-size: 12px;
  }

  .cert-card {
    padding: 10px 12px;
    margin-bottom: 8px;
    background: #fff;
    border-radius: 6px;
  }

  .cert-card:last-child {
    margin-bottom: 0;
  }

  .cert-head {
    display: flex;
    gap: 8px;
    align-items: center;
    margin-bottom: 8px;
  }

  .cert-code {
    padding: 1px 6px;
    color: var(--el-color-primary);
    font-size: 12px;
    background: var(--el-color-primary-light-9);
    border-radius: 4px;
  }

  .cert-name {
    flex: 1;
    font-weight: 500;
  }

  .cert-price {
    color: var(--el-color-danger);
    font-weight: 600;
  }

  .cert-dates {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .empty-tip {
    color: var(--el-text-color-secondary);
    font-size: 12px;
  }
</style>
