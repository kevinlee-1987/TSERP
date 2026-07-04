import { request } from '@/utils/request'

export interface StorageArea {
  id?: number
  code: string
  name?: string
  type: 'SHELF' | 'TEMP' | 'AFTER_SALE' | 'SCRAP'
}

export interface StockLocation {
  id?: number
  code: string
  areaId: number
  capacity: number
  itemCount?: number
}

export interface Page<T> {
  records: T[]
  total: number
  current: number
  size: number
}

export function listAreas() {
  return request<StorageArea[]>({ url: '/api/admin/stock/area/list', method: 'get' })
}

export function saveArea(area: StorageArea) {
  return request<number>({ url: '/api/admin/stock/area/save', method: 'post', data: area })
}

export function deleteArea(id: number) {
  return request<void>({ url: `/api/admin/stock/area/${id}`, method: 'delete' })
}

export function pageLocations(params: { current: number; size: number; areaId?: number; keyword?: string }) {
  return request<Page<StockLocation>>({ url: '/api/admin/stock/location/page', method: 'get', params })
}

export function saveLocation(loc: StockLocation) {
  return request<number>({ url: '/api/admin/stock/location/save', method: 'post', data: loc })
}

export function deleteLocation(id: number) {
  return request<void>({ url: `/api/admin/stock/location/${id}`, method: 'delete' })
}

export interface StockAgg {
  isbn13: string
  title?: string
  conditionGrade: string
  inStockCount: number
  lockedCount: number
  locationDist: { locationCode: string; count: number }[]
}

export interface StockLogVO {
  action: string
  fromLocationCode?: string
  toLocationCode?: string
  operatorId?: number
  refNo?: string
  createdAt: string
}

export interface ItemDetail {
  id: number
  itemCode: string
  isbn13: string
  title?: string
  conditionGrade: string
  defectTags: string[]
  status: string
  locationCode?: string
  costAllocated?: number
  refPrice?: number
  listPrice?: number
  inboundAt?: string
  logs?: StockLogVO[]
}

export function pageStockAgg(params: { current: number; size: number; keyword?: string }) {
  return request<Page<StockAgg>>({ url: '/api/admin/stock/page', method: 'get', params })
}

export function listStockItems(isbn13: string, grade: string) {
  return request<ItemDetail[]>({ url: '/api/admin/stock/items', method: 'get', params: { isbn13, grade } })
}

export function getItemDetail(itemCode: string) {
  return request<ItemDetail>({ url: `/api/admin/stock/item/${itemCode}`, method: 'get' })
}
