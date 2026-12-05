/**
 * 文件下载工具，兼容中文文件名。
 */

export function parseFilename(contentDisposition: string | undefined): string | null {
  if (!contentDisposition) {
    return null
  }
  const encoded = /filename\*=UTF-8''([^;]+)/i.exec(contentDisposition)
  if (encoded?.[1]) {
    return decodeURIComponent(encoded[1])
  }
  const plain = /filename="?([^";]+)"?/i.exec(contentDisposition)
  return plain?.[1] ? decodeURIComponent(plain[1]) : null
}

export function downloadBlob(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  URL.revokeObjectURL(url)
}
