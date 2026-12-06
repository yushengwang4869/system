export type RoleCode = 'CUSTOMER' | 'SALES' | 'MANAGER' | 'ADMIN' | 'VIEWER'

export interface UserInfo {
  id: number
  username: string
  name: string
  phone?: string
  roleCode: RoleCode
  status?: number
  permissions: string[]
}
