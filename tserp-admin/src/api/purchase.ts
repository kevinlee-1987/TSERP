import { request } from '@/utils/request'
import type { Page } from '@/api/stock'

export interface Supplier {
  id?: number
  name: string
  contact?: string
  remark?: string
}

export interface PurchaseBatch {
  id: number
  batchNo: string
  supplierId?: number
  supplierName?: string
  totalWeight?: number
  expectQty?: number
  actualQty?: number
  totalCost?: number
  unitCost?: number
  status: string
  receivedAt?: string
  createdAt: string
  itemCount?: number
  estValue?: number
}

export interface BatchCreateReq {
  supplierId?: number
  totalWeight?: number
  expectQty?: number
  totalCost: number
}

export function listSuppliers() {
  return request<Supplier[]>({ url: '/api/admin/purchase/supplier/list', method: 'get' })
}

export function saveSupplier(data: Supplier) {
  return request<number>({ url: '/api/admin/purchase/supplier/save', method: 'post', data })
}

export function deleteSupplier(id: number) {
  return request<void>({ url: `/api/admin/purchase/supplier/${id}`, method: 'delete' })
}

export function createBatch(data: BatchCreateReq) {
  return request<PurchaseBatch>({ url: '/api/admin/purchase/batch', method: 'post', data })
}

export function pageBatches(params: { current: number; size: number; status?: string }) {
  return request<Page<PurchaseBatch>>({ url: '/api/admin/purchase/batch/page', method: 'get', params })
}

export function closeBatch(id: number) {
  return request<{ allocated: number }>({ url: `/api/admin/purchase/batch/${id}/close`, method: 'post' })
}
