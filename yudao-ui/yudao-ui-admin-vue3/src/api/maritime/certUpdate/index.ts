import request from '@/config/axios'

/** 合格证更新 - 日期选项 */
export interface OptionalFeeDateOption {
  date: string // YYYY-MM-DD
  period: 'AM' | 'PM' | string
  status: 'OPEN' | 'CLOSED' | string
}

/** 合格证更新 - 可选证书费用项 */
export interface OptionalFeeItem {
  code: string
  name: string
  amount?: number
  courseId?: number
  enabled?: boolean
  dateOptions?: OptionalFeeDateOption[]
}

/** 合格证更新月班 - 学校信息 */
export interface CertUpdateVenue {
  campusName?: string
  province?: string
  city?: string
  district?: string
  address?: string
  latitude?: number | string
  longitude?: number | string
  contactPhone?: string
  campusIntro?: string
  accommodationIntro?: string
  classroomIntro?: string
}

/** 合格证更新月班 */
export interface CertUpdateBatch {
  id?: number
  sessionCode?: string
  sessionName: string
  startDate: string
  endDate: string
  maxStudents: number
  enrolledCount?: number
  remainingCount?: number
  sessionStatus: string
  sessionType?: string
  items: OptionalFeeItem[]
  refundPolicyText?: string
  venue?: CertUpdateVenue
  createTime?: string
  updateTime?: string
}

/** 日期人数统计 */
export interface CertUpdateDateStats {
  code: string
  name: string
  date: string
  period: string
  selectedCount: number
  paidCount: number
}

/** 生成预览规则 */
export interface CertUpdateGenerateRule {
  code: string
  weekday: number // 1=周一 … 7=周日
  period: 'AM' | 'PM' | string
  enabled?: boolean
}

/** 生成预览请求 */
export interface CertUpdateGeneratePreviewReqVO {
  startDate: string
  endDate: string
  items: OptionalFeeItem[]
  rules: CertUpdateGenerateRule[]
  closedDates?: string[]
}

/** 分页请求 */
export interface CertUpdateBatchPageReqVO extends PageParam {
  name?: string
  sessionStatus?: string
  startDate?: string[]
  createTime?: string[]
}

// 查询月班分页
export const getCertUpdateBatchPage = (params: CertUpdateBatchPageReqVO) => {
  return request.get({ url: '/maritime/cert-update/batch/page', params })
}

// 查询月班详情
export const getCertUpdateBatch = (id: number) => {
  return request.get({ url: '/maritime/cert-update/batch/get?id=' + id })
}

// 新增月班
export const createCertUpdateBatch = (data: CertUpdateBatch) => {
  return request.post({ url: '/maritime/cert-update/batch/create', data })
}

// 修改月班
export const updateCertUpdateBatch = (data: CertUpdateBatch) => {
  return request.put({ url: '/maritime/cert-update/batch/update', data })
}

// 关闭月班
export const closeCertUpdateBatch = (id: number) => {
  return request.post({ url: '/maritime/cert-update/batch/close?id=' + id })
}

// 按规则生成日期预览（不落库）
export const generateCertUpdatePreview = (data: CertUpdateGeneratePreviewReqVO) => {
  return request.post({ url: '/maritime/cert-update/batch/generate-preview', data })
}

// 复制上一月
export const copyCertUpdateBatch = (data: {
  sourceId: number
  startDate: string
  endDate: string
  sessionName?: string
}) => {
  return request.post({ url: '/maritime/cert-update/batch/copy', data })
}

// 每个日期已选/已支付人数
export const getCertUpdateDateStats = (id: number) => {
  return request.get({ url: '/maritime/cert-update/batch/date-stats?id=' + id })
}
