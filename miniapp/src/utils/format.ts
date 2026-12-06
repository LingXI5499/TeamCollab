import dayjs from 'dayjs'

export function formatDate(date: string, format = 'YYYY-MM-DD') {
  if (!date) return '-'
  return dayjs(date).format(format)
}

export function formatDateTime(date: string) {
  if (!date) return '-'
  return dayjs(date).format('YYYY-MM-DD HH:mm')
}

export function formatTime(date: string) {
  if (!date) return ''
  const d = dayjs(date)
  return d.isSame(dayjs(), 'day') ? d.format('HH:mm') : d.format('MM-DD HH:mm')
}

export function isOverdue(task: any) {
  if (!task.dueDate) return false
  if (task.status === 'DONE' || task.status === 'ARCHIVED') return false
  return dayjs(task.dueDate).isBefore(dayjs(), 'day')
}

export function priorityLabel(p: string) {
  return ({ HIGH: '高', MEDIUM: '中', LOW: '低' }[p] || p || '中')
}

export function priorityType(p: string) {
  return ({ HIGH: 'danger', MEDIUM: 'warning', LOW: 'info' }[p] || 'info')
}

export function taskStatusLabel(s: string) {
  return ({
    NOT_STARTED: '未开始',
    IN_PROGRESS: '进行中',
    OVERDUE: '逾期',
    DONE: '结束',
    ARCHIVED: '归档'
  }[s] || s || '-')
}

export function taskStatusType(s: string) {
  return ({
    NOT_STARTED: 'info',
    IN_PROGRESS: 'primary',
    OVERDUE: 'danger',
    DONE: 'success',
    ARCHIVED: 'info'
  }[s] || 'info')
}

export function projectStatusLabel(s: string) {
  return ({
    PLANNING: '规划中',
    ACTIVE: '进行中',
    COMPLETED: '已完成',
    ARCHIVED: '已归档'
  }[s] || s || '-')
}

export function projectStatusType(s: string) {
  return ({
    PLANNING: 'info',
    ACTIVE: 'primary',
    COMPLETED: 'success',
    ARCHIVED: 'info'
  }[s] || 'info')
}

export function formatFileSize(size: number) {
  if (!size) return '0 B'
  if (size < 1024) return `${size} B`
  if (size < 1024 * 1024) return `${(size / 1024).toFixed(1)} KB`
  return `${(size / 1024 / 1024).toFixed(1)} MB`
}
