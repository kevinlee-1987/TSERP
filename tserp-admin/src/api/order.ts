import { request } from '@/utils/request'
import type { Page } from '@/api/stock'

export interface OrderItemVO {
  bookItemId: number
  itemCode?: string
  title?: string
  conditionGrade?: string
  price?: number
}

export interface OrderVO {
  id: number
  channel: string
  channelOrderNo: string
  buyerNick?: string
  amount?: number
  freight?: number
  status: string
  paidAt?: string
  createdAt?: string
  items: OrderItemVO[]
}

export function pageOrders(params: {
  current: number
  size: number
  channel?: string
  status?: string
}) {
  return request<Page<OrderVO>>({ url: '/api/admin/order/page', method: 'get', params })
}

export function pullNow() {
  return request<{ ingested: number }>({ url: '/api/admin/order/pull-now', method: 'post' })
}

export interface ShipRequest {
  carrier: string
  trackingNo: string
  weight?: number
  shipCost?: number
  packCost?: number
}

export function shipOrder(id: number, req: ShipRequest) {
  return request<void>({ url: `/api/admin/order/${id}/ship`, method: 'post', data: req })
}
