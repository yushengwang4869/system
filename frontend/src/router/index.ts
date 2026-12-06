import { createRouter, createWebHistory } from 'vue-router'

import { setupGuards } from './guards'
import { routes } from './routes'

const router = createRouter({
  history: createWebHistory(),
  routes
})

setupGuards(router)

let handlingRouteError = false
router.onError((error) => {
  console.error('路由加载失败', error)
  if (handlingRouteError || router.currentRoute.value.name === 'ServerError') {
    return
  }
  handlingRouteError = true
  void router.replace({ name: 'ServerError' }).finally(() => {
    handlingRouteError = false
  })
})

export default router
