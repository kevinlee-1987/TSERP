import { request } from '@/utils/request'

export interface DashboardStats {
  todayInbound: number
  pendingListing: number
  pendingShip: number
  abnormalOrder: number
}

export function getDashboardStats() {
  return request<DashboardStats>({ url: '/api/admin/dashboard/stats', method: 'get' })
}
