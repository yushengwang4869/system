import 'vue-router'

import type { RoleCode } from './user'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    public?: boolean
    roles?: RoleCode[]
  }
}
