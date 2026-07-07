import { request } from '@/utils/request'
import type { Page } from '@/api/stock'

export interface ShopRow {
  id: number
  channel: string
  shopName: string
  appKeyMasked?: string
  hasSecret: boolean
  tokenExpireAt?: string
  enabled: boolean
}

export interface SysMessage {
  id: number
  title: string
  detail?: string
  level: 'INFO' | 'WARN' | 'ERROR'
  readFlag: number
  createdAt: string
}

export interface OperationLog {
  id: number
  userId?: number
  module: string
  action: string
  detail?: string
  createdAt: string
}

export function listShops() {
  return request<ShopRow[]>({ url: '/api/admin/system/shop/list', method: 'get' })
}

export function saveShop(
  id: number,
  data: { appKey?: string; appSecret?: string; accessToken?: string; refreshToken?: string; enabled?: boolean },
) {
  return request<void>({ url: `/api/admin/system/shop/${id}/save`, method: 'post', data })
}

export function tokenRefresh() {
  return request<{ refreshed: number }>({ url: '/api/admin/system/shop/token-refresh', method: 'post' })
}

export function pageMessages(params: { current: number; size: number; unreadOnly?: boolean }) {
  return request<Page<SysMessage>>({ url: '/api/admin/system/message/page', method: 'get', params })
}

export function unreadCount() {
  return request<number>({ url: '/api/admin/system/message/unread-count', method: 'get' })
}

export function markRead(id: number) {
  return request<void>({ url: `/api/admin/system/message/${id}/read`, method: 'post' })
}

export function markAllRead() {
  return request<void>({ url: '/api/admin/system/message/read-all', method: 'post' })
}

export function pageLogs(params: { current: number; size: number; module?: string }) {
  return request<Page<OperationLog>>({ url: '/api/admin/system/log/page', method: 'get', params })
}

// ---- 用户/角色管理 ----

export interface SysUserRow {
  id: number
  username: string
  realName?: string
  roleCodes: string[]
  enabled: number
  createdAt: string
}

export interface RoleRow {
  code: string
  label: string
  perms: string[]
}

export interface UserSaveReq {
  username: string
  password: string
  realName?: string
  roleCodes?: string[]
  enabled?: boolean
}

export interface UserUpdateReq {
  realName?: string
  roleCodes?: string[]
  enabled?: boolean
}

export function pageUsers(params: { current: number; size: number; keyword?: string }) {
  return request<Page<SysUserRow>>({ url: '/api/admin/system/user/page', method: 'get', params })
}

export function listRoles() {
  return request<RoleRow[]>({ url: '/api/admin/system/user/roles', method: 'get' })
}

export function createUser(data: UserSaveReq) {
  return request<number>({ url: '/api/admin/system/user', method: 'post', data })
}

export function updateUser(id: number, data: UserUpdateReq) {
  return request<void>({ url: `/api/admin/system/user/${id}`, method: 'put', data })
}

export function resetUserPwd(id: number, password: string) {
  return request<void>({ url: `/api/admin/system/user/${id}/reset-pwd`, method: 'post', data: { password } })
}

export function deleteUser(id: number) {
  return request<void>({ url: `/api/admin/system/user/${id}`, method: 'delete' })
}
