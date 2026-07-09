import { request } from '@/utils/request'
import type { Page } from '@/api/stock'

/** 收书台账行（A4） */
export interface AcquisitionLedgerVO {
  id: number
  isbn13: string
  title?: string
  buyerId?: number
  buyerName?: string
  grade?: string
  suggestion?: string
  suggestBuyPrice?: number
  actualBuyPrice?: number
  decision: string
  refPrice?: number
  medianPrice?: number
  device?: string
  scannedAt?: string
  createdAt?: string
}

export function pageLedger(params: {
  current: number
  size: number
  isbn?: string
  buyerId?: number
  decision?: string
}) {
  return request<Page<AcquisitionLedgerVO>>({
    url: '/api/admin/acquisition/ledger',
    method: 'get',
    params,
  })
}
