import { requestData } from './request'

export interface FileVO {
  fileId: string
  url: string
  name: string
  size: number
  contentType: string
}

export const fileApi = {
  upload: (file: File, bizType = 'product') => {
    const data = new FormData()
    data.append('file', file)
    data.append('bizType', bizType)
    return requestData<FileVO>({ url: '/files/upload', method: 'post', data })
  }
}
