import { mount } from '@vue/test-utils'
import ElementPlus from 'element-plus'
import { createMemoryHistory, createRouter } from 'vue-router'
import { defineComponent, nextTick } from 'vue'
import { afterEach, describe, expect, it, vi } from 'vitest'

import App from '../../../App.vue'
import PageErrorBoundary from '../PageErrorBoundary.vue'
import PageState from '../PageState.vue'

function mountState(props: Record<string, unknown> = {}, slots: Record<string, string> = {}) {
  return mount(PageState, {
    props,
    slots,
    global: { plugins: [ElementPlus] }
  })
}

async function createTestRouter() {
  const router = createRouter({
    history: createMemoryHistory(),
    routes: [
      { path: '/', component: { render: () => null } },
      { path: '/home', component: { render: () => null } }
    ]
  })
  await router.push('/')
  await router.isReady()
  return router
}

afterEach(() => {
  vi.restoreAllMocks()
  vi.useRealTimers()
})

describe('PageState', () => {
  it('加载超过 200ms 才显示骨架屏，完成后立即移除', async () => {
    vi.useFakeTimers()
    const wrapper = mountState({ loading: true })
    expect(wrapper.find('.el-skeleton').exists()).toBe(false)

    await vi.advanceTimersByTimeAsync(199)
    await nextTick()
    expect(wrapper.find('.el-skeleton').exists()).toBe(false)

    await vi.advanceTimersByTimeAsync(1)
    await nextTick()
    expect(wrapper.find('.el-skeleton').exists()).toBe(true)

    await wrapper.setProps({ loading: false })
    expect(wrapper.find('.el-skeleton').exists()).toBe(false)
    wrapper.unmount()
  })

  it('展示可自定义文案的空态', () => {
    const wrapper = mountState({ empty: true, emptyText: '暂无报价' })
    expect(wrapper.text()).toContain('暂无报价')
  })

  it('正常状态展示默认插槽', () => {
    const wrapper = mountState({}, { default: '<p class="normal-content">报价内容</p>' })
    expect(wrapper.find('.normal-content').text()).toBe('报价内容')
  })

  it('错误态支持手动重试，并在网络恢复后自动重试', async () => {
    const wrapper = mountState({ error: '网络异常，请检查连接' })
    expect(wrapper.text()).toContain('加载失败')
    expect(wrapper.text()).toContain('网络异常，请检查连接')

    await wrapper.get('button').trigger('click')
    expect(wrapper.emitted('retry')).toHaveLength(1)

    window.dispatchEvent(new Event('online'))
    expect(wrapper.emitted('retry')).toHaveLength(2)
  })
})

describe('PageErrorBoundary', () => {
  it('子组件渲染异常时展示错误卡片而不是空白', async () => {
    vi.spyOn(console, 'error').mockImplementation(() => undefined)
    const router = await createTestRouter()

    const BrokenView = defineComponent({
      setup() {
        return () => {
          throw new Error('render failed')
        }
      }
    })

    const wrapper = mount(PageErrorBoundary, {
      slots: { default: BrokenView },
      global: { plugins: [ElementPlus, router] }
    })
    await nextTick()

    expect(wrapper.text()).toContain('页面加载失败')
    expect(wrapper.text()).toContain('重新加载')
    expect(wrapper.text()).not.toContain('render failed')
  })
})

describe('App 网络状态', () => {
  it('断网时显示顶部常驻条，恢复后自动消失', async () => {
    const router = await createTestRouter()
    const wrapper = mount(App, {
      global: { plugins: [ElementPlus, router] }
    })

    window.dispatchEvent(new Event('offline'))
    await nextTick()
    expect(wrapper.get('.network-notice').text()).toContain('网络已断开')

    window.dispatchEvent(new Event('online'))
    await nextTick()
    expect(wrapper.find('.network-notice').exists()).toBe(false)
    wrapper.unmount()
  })
})
