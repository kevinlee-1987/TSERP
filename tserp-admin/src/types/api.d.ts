/** 后端统一返回体，与 tserp-common Result 对应 */
export interface ApiResult<T = unknown> {
  code: number
  msg: string
  data: T
}

/** 登录结果，与 tserp-api LoginVO 对应 */
export interface LoginVO {
  token: string
  userId: number
  username: string
  realName: string
  roles: string[]
  /** 按钮级权限码；ADMIN 为通配 ['*'] */
  perms: string[]
}
