export type RoleCode = 'CUSTOMER' | 'SALES' | 'MANAGER' | 'ADMIN'

export interface UserInfo {
  id: number
  username: string
  name: string
  roleCode: RoleCode
  permissions: string[]
}
