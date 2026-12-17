import request from '@/config/axios'
import type { Dayjs } from 'dayjs'

/** 报名记录信息 */
export interface Enrollment {
  id: number
  enrollmentNo: string
  memberId?: number
  sessionId?: number
  courseName?: string
  /** 合格证更新所选课程及日期（普通班期为 null） */
  selectedCourseDates?: string
  sessionCode?: string
  sessionName?: string
  /** 学校名称（取自班期场地信息） */
  schoolName?: string
  sessionStartDate?: string
  grouponRecordId?: number
  grouponInviteCode?: string
  grouponStatus?: string
  realName?: string
  idCardMasked?: string
  /** 身份证号明文，仅详情接口返回，用于复制 */
  idCard?: string
  phone?: string
  totalAmount?: string
  depositAmountSnapshot?: string
  balanceAmount?: string
  balanceDiscountAmount?: string
  paidAmount?: string
  balanceDueDate?: string | Dayjs
  enrollmentStatus: string
  cancelReason?: string
  createTime?: string
}

/** 报名记录更新：只允许人工修改状态、尾款截止日期、取消原因 */
export interface EnrollmentUpdateReqVO {
  id: number
  enrollmentStatus: string
  balanceDueDate?: string
  cancelReason?: string
}

/** 尾款优惠申请 */
export interface BalanceDiscountApplyReqVO {
  enrollmentId: number
  discountAmount: number
  reason: string
  /** 截止时间：毫秒时间戳（后端 LocalDateTime 统一按时间戳收发） */
  expireTime?: number
}

/** 尾款优惠记录 */
export interface BalanceDiscountVO {
  id: number
  enrollmentId: number
  discountAmount: number
  reason: string
  operatorId: number
  expireTime?: string
  status: 'ACTIVE' | 'EXPIRED' | 'SETTLED' | string
  createTime?: string
}

// 报名记录 API
export const EnrollmentApi = {
  // 查询报名记录分页
  getEnrollmentPage: async (params: any) => {
    return await request.get({ url: `/maritime/enrollment/page`, params })
  },

  // 查询报名记录详情
  getEnrollment: async (id: number) => {
    return await request.get({ url: `/maritime/enrollment/get?id=` + id })
  },

  // 新增报名记录
  createEnrollment: async (data: Enrollment) => {
    return await request.post({ url: `/maritime/enrollment/create`, data })
  },

  // 修改报名记录
  updateEnrollment: async (data: EnrollmentUpdateReqVO) => {
    return await request.put({ url: `/maritime/enrollment/update`, data })
  },

  // 删除报名记录
  deleteEnrollment: async (id: number) => {
    return await request.delete({ url: `/maritime/enrollment/delete?id=` + id })
  },

  /** 批量删除报名记录 */
  deleteEnrollmentList: async (ids: number[]) => {
    return await request.delete({ url: `/maritime/enrollment/delete-list?ids=${ids.join(',')}` })
  },

  // 导出报名记录 Excel
  exportEnrollment: async (params) => {
    return await request.download({ url: `/maritime/enrollment/export-excel`, params })
  },

  // 尾款优惠：新增
  createBalanceDiscount: async (data: BalanceDiscountApplyReqVO) => {
    return await request.post({ url: `/maritime/enrollment/balance-discount/create`, data })
  },

  // 尾款优惠：记录列表
  getBalanceDiscountList: async (enrollmentId: number) => {
    return await request.get({
      url: `/maritime/enrollment/balance-discount/list`,
      params: { enrollmentId }
    })
  }
}
