import { request } from '@/utils/request'
import type { LoginVO } from '@/types/api'

export function login(data: { username: string; password: string }) {
  return request<LoginVO>({ url: '/api/admin/auth/login', method: 'post', data })
}

export function getMe() {
  return request<LoginVO>({ url: '/api/admin/auth/me', method: 'get' })
}

export function logout() {
  return request<void>({ url: '/api/admin/auth/logout', method: 'post' })
}
