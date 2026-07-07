import { request } from '@/utils/request'
import type { Page } from '@/api/stock'

export interface CatalogVO {
  id: number
  isbn13: string
  title: string
  subtitle?: string
  author?: string
  translator?: string
  publisher?: string
  edition?: string
  pubYear?: number
  binding?: string
  pages?: number
  origPrice?: number
  coverUrl?: string
  summary?: string
  source: string
  status: string
  priceMin?: number
  priceMedian?: number
  priceMax?: number
  onSaleCount?: number
  pricedAt?: string
}

export interface CatalogSaveRequest {
  id?: number
  isbn13: string
  title: string
  author?: string
  translator?: string
  publisher?: string
  edition?: string
  pubYear?: number
  binding?: string
  pages?: number
  origPrice?: number
  summary?: string
  summaryFromAi?: boolean
}

export function pageCatalog(params: {
  current: number
  size: number
  keyword?: string
  status?: string
  filled?: boolean
}) {
  return request<Page<CatalogVO>>({ url: '/api/admin/catalog/page', method: 'get', params })
}

export function saveCatalog(req: CatalogSaveRequest) {
  return request<number>({ url: '/api/admin/catalog/save', method: 'post', data: req })
}

export function blacklist(id: number) {
  return request<void>({ url: `/api/admin/catalog/${id}/blacklist`, method: 'post' })
}

export function unblacklist(id: number) {
  return request<void>({ url: `/api/admin/catalog/${id}/unblacklist`, method: 'post' })
}

export function aiSummary(id: number) {
  return request<string>({ url: `/api/admin/catalog/${id}/ai-summary`, method: 'post' })
}

export function aiTitle(id: number, channel: string) {
  return request<string>({ url: `/api/admin/catalog/${id}/ai-title`, method: 'post', params: { channel } })
}

export interface IsbnImportItem {
  isbn13: string
  title?: string
  author?: string
  publisher?: string
  pubYear?: number
}

export interface ImportResult {
  created: number
  duplicated: number
  invalid: number
}

/** 批量导入一块（建议每块 ≤1000） */
export function importIsbns(items: IsbnImportItem[]) {
  return request<ImportResult>({ url: '/api/admin/catalog/import', method: 'post', data: { items } })
}

/** 服务端大文件导入：上传清单/dump 文件，服务端流式建档（几百万级） */
export function importIsbnFile(file: File, onProgress?: (pct: number) => void) {
  const form = new FormData()
  form.append('file', file)
  return request<ImportResult>({
    url: '/api/admin/catalog/import-file',
    method: 'post',
    data: form,
    headers: { 'Content-Type': 'multipart/form-data' },
    timeout: 0,
    onUploadProgress: (e) => {
      if (onProgress && e.total) onProgress(Math.round((e.loaded / e.total) * 100))
    },
  })
}
