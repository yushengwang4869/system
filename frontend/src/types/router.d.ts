import 'vue-router'

declare module 'vue-router' {
  interface RouteMeta {
    title?: string
    public?: boolean
    /** 访问该路由所需的权限码，未配置时登录后即可访问 */
    permission?: string
  }
}
