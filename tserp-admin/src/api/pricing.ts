import { request } from '@/utils/request'

export interface PricingRule {
  id?: number
  scope: 'global' | 'category' | 'isbn'
  scopeValue?: string | null
  gradeFactors: Record<string, number>
  buyFactor: number
  floorPrice: number
  rareOnsaleThreshold: number
  enabled: boolean
}

export function listRules() {
  return request<PricingRule[]>({ url: '/api/admin/pricing/rule/list', method: 'get' })
}

export function saveRule(rule: PricingRule) {
  return request<number>({ url: '/api/admin/pricing/rule/save', method: 'post', data: rule })
}

export function toggleRule(id: number, enabled: boolean) {
  return request<void>({
    url: `/api/admin/pricing/rule/${id}/toggle`,
    method: 'post',
    params: { enabled },
  })
}

export function recalc() {
  return request<{ affected: number }>({ url: '/api/admin/pricing/recalc', method: 'post' })
}
