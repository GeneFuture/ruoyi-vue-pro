/**
 * 百度地图 SDK 加载工具
 */

// 扩展 Window 接口以包含百度地图 GL API
declare global {
  interface Window {
    BMapGL: any
  }
}

// 全局回调名称
const CALLBACK_NAME = '__BAIDU_MAP_LOAD_CALLBACK__'

// SDK 加载状态
let loadPromise: Promise<void> | null = null

/**
 * 加载百度地图 GL SDK
 * @param timeout 超时时间（毫秒），默认 10000
 * @returns Promise<void>
 */
export const loadBaiduMapSdk = (timeout = 10000): Promise<void> => {
  // 已加载完成
  if (window.BMapGL) {
    return Promise.resolve()
  }

  // 正在加载中，返回同一个 Promise
  if (loadPromise) {
    return loadPromise
  }

  loadPromise = new Promise((resolve, reject) => {
    const timeoutId = setTimeout(() => {
      loadPromise = null
      reject(new Error('百度地图 SDK 加载超时'))
    }, timeout)

    // 全局回调
    ;(window as any)[CALLBACK_NAME] = () => {
      clearTimeout(timeoutId)
      delete (window as any)[CALLBACK_NAME]
      resolve()
    }

    // 创建 script 标签
    const script = document.createElement('script')
    script.src = `https://api.map.baidu.com/api?v=1.0&type=webgl&ak=${
      import.meta.env.VITE_BAIDU_MAP_KEY
    }&callback=${CALLBACK_NAME}`
    script.onerror = () => {
      clearTimeout(timeoutId)
      loadPromise = null
      delete (window as any)[CALLBACK_NAME]
      reject(new Error('百度地图 SDK 加载失败'))
    }
    document.body.appendChild(script)
  })

  return loadPromise
}

/** 逆地理编码得到的省市区 */
export interface ReverseGeocodeRegion {
  province: string
  city: string
  district: string
}

/**
 * 按经纬度逆地理编码获取省 / 市 / 区
 *
 * 用于学校库等历史数据（省市区字段是后加的，老数据只有地址和坐标）的自动补齐。
 * SDK 未加载、坐标非法或逆地理失败时返回 null，由调用方决定是否兜底。
 */
export const reverseGeocodeRegion = async (
  longitude?: number | string | null,
  latitude?: number | string | null
): Promise<ReverseGeocodeRegion | null> => {
  if (longitude === undefined || longitude === null || longitude === '') return null
  if (latitude === undefined || latitude === null || latitude === '') return null
  const lng = Number(longitude)
  const lat = Number(latitude)
  if (!Number.isFinite(lng) || !Number.isFinite(lat)) return null

  try {
    await loadBaiduMapSdk()
    const geocoder = new window.BMapGL.Geocoder()
    const point = new window.BMapGL.Point(lng, lat)
    return await new Promise<ReverseGeocodeRegion | null>((resolve) => {
      geocoder.getLocation(point, (result: any) => {
        const components = result?.addressComponents
        if (!components) {
          resolve(null)
          return
        }
        resolve({
          province: components.province || '',
          city: components.city || '',
          district: components.district || ''
        })
      })
    })
  } catch {
    return null
  }
}
