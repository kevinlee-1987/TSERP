import { request } from '@/utils/request'

export interface DailyRow {
  date: string
  inboundCount: number
  outboundCount: number
  salesAmount: number
}

export interface ProfitRow {
  dimension: string
  orderCount: number
  itemCount: number
  revenue: number
  bookCost: number
  platformFee: number
  shipCost: number
  profit: number
}

export interface AgingRow {
  bucket: string
  itemCount: number
  refValue: number
}

export interface SorterKpiRow {
  sorterId: number
  sorterName: string
  date: string
  inboundCount: number
}

export function reportDaily(days = 30) {
  return request<DailyRow[]>({ url: '/api/admin/report/daily', method: 'get', params: { days } })
}

export function reportProfit(dim: 'channel' | 'batch') {
  return request<ProfitRow[]>({ url: '/api/admin/report/profit', method: 'get', params: { dim } })
}

export function reportAging() {
  return request<AgingRow[]>({ url: '/api/admin/report/aging', method: 'get' })
}

export function reportSorterKpi(days = 7) {
  return request<SorterKpiRow[]>({ url: '/api/admin/report/sorter-kpi', method: 'get', params: { days } })
}

export interface PurchaseValueRow {
  supplierId: number
  supplierName?: string
  batchCount: number
  itemCount: number
  estValue: number
  totalCost: number
  gross: number
}

export function reportPurchaseValue() {
  return request<PurchaseValueRow[]>({ url: '/api/admin/report/purchase-value', method: 'get' })
}
