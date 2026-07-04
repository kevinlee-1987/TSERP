import axios, { type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import router from '@/router'
import { useUserStore } from '@/stores/user'
import type { ApiResult } from '@/types/api'

/** Token 请求头，与后端 sa-token.token-name 一致 */
export const TOKEN_HEADER = 'tserp-token'

const instance = axios.create({
  timeout: 15000,
})

instance.interceptors.request.use((config) => {
  const userStore = useUserStore()
  if (userStore.token) {
    config.headers[TOKEN_HEADER] = userStore.token
  }
  return config
})

instance.interceptors.response.use(
  (response) => {
    const result = response.data as ApiResult
    if (result.code !== 0) {
      ElMessage.error(result.msg || '请求失败')
      return Promise.reject(new Error(result.msg))
    }
    return response
  },
  (error) => {
    if (error.response?.status === 401) {
      const userStore = useUserStore()
      userStore.reset()
      ElMessage.warning('登录已过期，请重新登录')
      router.push({ path: '/login', query: { redirect: router.currentRoute.value.fullPath } })
    } else {
      const msg = (error.response?.data as ApiResult | undefined)?.msg
      ElMessage.error(msg || error.message || '网络异常')
    }
    return Promise.reject(error)
  },
)

/** 发请求并解包 Result.data */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await instance.request<ApiResult<T>>(config)
  return response.data.data
}
