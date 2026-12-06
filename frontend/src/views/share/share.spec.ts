import ElementPlus from 'element-plus'
import { flushPromises, mount } from '@vue/test-utils'
import { beforeEach, describe, expect, it, vi } from 'vitest'

import { shareApi, type SharedQuotationVO } from '@/api/share'
import { downloadBlob } from '@/utils/download'
import SharePage from './index.vue'

vi.mock('vue-router', () => ({
  useRoute: () => ({ params: { token: 'public-token' } })
}))
vi.mock('@/api/share', () => ({
  shareApi: { detail: vi.fn(), exportPdf: vi.fn() }
}))
vi.mock('@/utils/download', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/utils/download')>()
  return { ...actual, downloadBlob: vi.fn() }
})

const detail: SharedQuotationVO = {
  quoteNo: 'Q202612060001',
  title: '体能考核方案',
  companyName: '智选报价云',
  companyPhone: '',
  customerName: '某支队',
  discountRate: 1,
  finalAmount: 209,
  validUntil: '2026-12-31',
  items: [{
    id: 1, productId: 10, productName: '体能考核系统', unit: '套', qty: 2,
    listPrice: 100, discountRate: 0.95, unitPrice: 95, subtotal: 190
  }]
}

function mountPage() {
  return mount(SharePage, { global: { plugins: [ElementPlus] } })
}

describe('报价公开分享页', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('免登录展示只读报价与公司、客户、明细和总价', async () => {
    vi.mocked(shareApi.detail).mockResolvedValue(detail)
    const wrapper = mountPage()
    await flushPromises()

    expect(shareApi.detail).toHaveBeenCalledWith('public-token')
    expect(wrapper.text()).toContain('Q202612060001')
    expect(wrapper.text()).toContain('某支队')
    expect(wrapper.text()).toContain('体能考核系统')
    expect(wrapper.text()).toContain('¥209.00')
    expect(wrapper.find('input').exists()).toBe(false)
  })

  it('过期、超次数和不存在统一展示链接失效', async () => {
    vi.mocked(shareApi.detail).mockRejectedValue({ isAxiosError: true, response: { status: 409 } })
    const wrapper = mountPage()
    await flushPromises()

    expect(wrapper.text()).toContain('链接已失效')
    expect(wrapper.text()).not.toContain('重新加载')
    expect(wrapper.text()).not.toContain('Q202612060001')
  })

  it('下载 PDF 并使用后端返回的文件名', async () => {
    vi.mocked(shareApi.detail).mockResolvedValue(detail)
    const blob = new Blob(['%PDF-test'])
    vi.mocked(shareApi.exportPdf).mockResolvedValue({
      data: blob,
      headers: { 'content-disposition': "attachment; filename*=UTF-8''Q202612060001.pdf" }
    } as never)
    const wrapper = mountPage()
    await flushPromises()

    await wrapper.get('button').trigger('click')
    await flushPromises()

    expect(shareApi.exportPdf).toHaveBeenCalledWith('public-token')
    expect(downloadBlob).toHaveBeenCalledWith(blob, 'Q202612060001.pdf')
  })
})
