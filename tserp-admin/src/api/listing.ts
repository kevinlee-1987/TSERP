import { request } from '@/utils/request'
import type { Page } from '@/api/stock'

export interface PendingListing {
  isbn13: string
  title?: string
  conditionGrade: string
  inStockCount: number
  refPrice?: number
  suggestMode: 'AGGR' | 'SINGLE'
}

export interface ListingVO {
  id: number
  mode: string
  isbn13: string
  title: string
  conditionGrade: string
  bookItemId?: number
  channel: string
  channelItemId?: string
  price: number
  qty: number
  status: string
  failReason?: string
  syncedAt?: string
  createdAt?: string
}

export interface PublishRequest {
  mode: 'AGGR' | 'SINGLE'
  isbn13?: string
  conditionGrade?: string
  bookItemId?: number
  channels: string[]
  price?: number
  titleTemplate?: string
}

export interface MockCall {
  channel: string
  action: string
  channelItemId: string
  detail?: string
  at: string
}

export function listPending() {
  return request<PendingListing[]>({ url: '/api/admin/listing/pending', method: 'get' })
}

export function publish(req: PublishRequest) {
  return request<ListingVO[]>({ url: '/api/admin/listing/publish', method: 'post', data: req })
}

export function offShelf(id: number) {
  return request<void>({ url: `/api/admin/listing/${id}/offshelf`, method: 'post' })
}

export function pageListings(params: {
  current: number
  size: number
  channel?: string
  status?: string
  mode?: string
}) {
  return request<Page<ListingVO>>({ url: '/api/admin/listing/page', method: 'get', params })
}

export function mockCalls(limit = 100) {
  return request<MockCall[]>({ url: '/api/admin/listing/mock-calls', method: 'get', params: { limit } })
}
