import { request } from '@/utils/request'

export interface CategoryHit {
  categoryId: number
  name: string
  isLeaf: boolean
}

export interface Publish1688Form {
  categoryId?: number
  title?: string
  price?: number
  qty?: number
  images?: string[]
  conditionGrade?: string
  weightG?: number
  lengthCm?: number
  widthCm?: number
  heightCm?: number
  sendAddressId?: number
  freightTemplateId?: number
  deliveryTime?: unknown
  catProp?: Record<string, unknown>
}

export interface CatPropMeta {
  name: string
  label: string
  required: boolean
  customizable: boolean
  options: { value: unknown; text: string }[]
}

export interface Publish1688Schema {
  catId: number
  requiredFieldIds: string[]
  requiredCatPropCount: number
  sendAddresses: { value: number; text: string }[]
  catProps: CatPropMeta[]
}

export interface PublishResult {
  success: boolean
  channelItemId?: string
  pendingManual?: boolean
  failReason?: string
}

const BASE = '/api/admin/system/shop/ali1688'

/** 搜叶子类目 */
export function searchCategories1688(keyword: string) {
  return request<CategoryHit[]>({ url: `${BASE}/categories`, method: 'get', params: { keyword } })
}

/** 预填：按书目+模式返回全字段 form + 类目 schema 元数据 */
export function getPublishForm1688(params: {
  isbn13: string
  mode: string
  grade?: string
  bookItemId?: number
  catId?: number
}) {
  return request<{ form: Publish1688Form; schema: Publish1688Schema }>({
    url: `${BASE}/publish-form`,
    method: 'get',
    params,
  })
}

/** 发布到 1688（记类目/字段→建品→建 Listing） */
export function publish1688(body: {
  isbn13: string
  mode: string
  grade?: string
  bookItemId?: number
  form: Publish1688Form
}) {
  return request<PublishResult>({ url: `${BASE}/publish`, method: 'post', data: body })
}
