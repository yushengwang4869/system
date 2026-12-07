export type RoleCode = 'CUSTOMER' | 'SALES' | 'MANAGER' | 'ADMIN' | 'VIEWER' | 'OBSERVER'

export interface UserInfo {
  id: number
  username: string
  name: string
  phone?: string
  roleCode: RoleCode
  status?: number
  permissions: string[]
}
