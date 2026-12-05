import dayjs from 'dayjs'

const DATE_FORMAT = 'YYYY-MM-DD'
const DATETIME_FORMAT = 'YYYY-MM-DD HH:mm:ss'

export function formatDate(value: string | number | Date | null | undefined): string {
  if (!value) {
    return '-'
  }
  return dayjs(value).format(DATE_FORMAT)
}

export function formatDateTime(value: string | number | Date | null | undefined): string {
  if (!value) {
    return '-'
  }
  return dayjs(value).format(DATETIME_FORMAT)
}
