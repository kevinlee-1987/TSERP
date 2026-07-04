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
