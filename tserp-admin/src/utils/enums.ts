/**
 * 枚举文案与颜色统一维护，码值必须与后端 tserp-api 枚举一致（04 文档 A4-2）。
 * 随功能开发逐步补充。
 */

interface EnumItem {
  label: string
  /** Element Plus tag type */
  type?: 'success' | 'warning' | 'danger' | 'info' | 'primary'
}

export const CONDITION_GRADE: Record<string, EnumItem> = {
  NEW: { label: '全新', type: 'success' },
  P10: { label: '十品', type: 'success' },
  P9: { label: '九品', type: 'primary' },
  P8: { label: '八品', type: 'primary' },
  P7: { label: '七品', type: 'warning' },
  P6: { label: '六品及以下', type: 'danger' },
}

export const BOOK_ITEM_STATUS: Record<string, EnumItem> = {
  INBOUND: { label: '待上架', type: 'warning' },
  IN_STOCK: { label: '在库', type: 'success' },
  LOCKED: { label: '锁定', type: 'primary' },
  SOLD: { label: '已售', type: 'info' },
  RETURN_CHECK: { label: '退货质检', type: 'warning' },
  SCRAP: { label: '报废', type: 'danger' },
}

export const BATCH_STATUS: Record<string, EnumItem> = {
  receiving: { label: '收货中', type: 'warning' },
  closed: { label: '已结批', type: 'success' },
}

export const CHANNEL: Record<string, EnumItem> = {
  KONGFZ: { label: '孔夫子' },
  PDD: { label: '拼多多' },
  TAOBAO: { label: '淘宝' },
  DOUYIN: { label: '抖店' },
  ALIBABA_1688: { label: '阿里巴巴1688' },
  DZY_RPA: { label: '多抓鱼' },
  ZZ_RPA: { label: '转转' },
}
