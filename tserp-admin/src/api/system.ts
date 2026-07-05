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

export function saveShop(id: number, data: { appKey?: string; appSecret?: string; enabled?: boolean }) {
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
