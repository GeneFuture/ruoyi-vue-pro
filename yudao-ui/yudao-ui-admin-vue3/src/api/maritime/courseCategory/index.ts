import request from '@/config/axios'

/** 课程分类信息 */
export interface CourseCategory {
  id?: number
  name: string
  parentId: number
  sort: number
  status: number
  createTime?: Date
  children?: CourseCategory[]
}

// 查询课程分类列表
export const getCourseCategoryList = (params?: any) => {
  return request.get({ url: '/maritime/course-category/list', params })
}

// 查询课程分类精简列表（只包含启用）
export const getSimpleCourseCategoryList = () => {
  return request.get({ url: '/maritime/course-category/simple-list' })
}

// 查询课程分类详情
export const getCourseCategory = (id: number) => {
  return request.get({ url: '/maritime/course-category/get?id=' + id })
}

// 新增课程分类
export const createCourseCategory = (data: CourseCategory) => {
  return request.post({ url: '/maritime/course-category/create', data })
}

// 修改课程分类
export const updateCourseCategory = (data: CourseCategory) => {
  return request.put({ url: '/maritime/course-category/update', data })
}

// 删除课程分类
export const deleteCourseCategory = (id: number) => {
  return request.delete({ url: '/maritime/course-category/delete?id=' + id })
}
