import { milestones } from './api.js'

export const symptomFields = { itch_score: 'Ngứa', pain_score: 'Đau', burn_score: 'Rát' }

export function positiveId(value, label) {
  const id = String(value ?? '').trim()
  if (!/^[1-9]\d*$/.test(id)) throw new Error(`${label} phải là số nguyên dương.`)
  return id
}

export function toLocalDateTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const pad = number => String(number).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

function timestamp(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) throw new Error('Thời điểm đã nhập không hợp lệ.')
  return date.toISOString()
}

export function lesionPayload(kind, data, { record, episodeId, locationId } = {}) {
  const read = key => String(data.get(key) ?? '').trim()
  const body = {}
  const edit = Boolean(record)
  const put = (key, value) => { if (value !== '' || edit && record[key] != null) body[key] = value }
  if (kind !== 'Photo') {
    const nameKey = kind === 'Episode' ? 'name' : 'body_part'
    if (!read(nameKey)) throw new Error('Vui lòng nhập tên hợp lệ.')
    if (read(nameKey).length > 255) throw new Error('Tên chỉ được có tối đa 255 ký tự.')
    body[nameKey] = read(nameKey)
    put('occurred_at', edit && read('occurred_at') === toLocalDateTime(record.occurred_at)
      ? record.occurred_at ?? '' : timestamp(read('occurred_at')))
    if (kind === 'Episode') put('description', read('description'))
    const other = read('context_mode') === 'other'
    const context = other ? ['Khac'] : read('context_tags').split('\n').map(value => value.trim()).filter(Boolean)
    if (!other && context.length === 1 && context[0].toLowerCase() === 'khac') throw new Error('Hãy chọn bối cảnh “Khác” và nhập mô tả.')
    body.context_tags = JSON.stringify(context)
    if (body.context_tags.length > 255) throw new Error('Bối cảnh vượt quá 255 ký tự sau khi định dạng.')
    if (other && !read('context_other')) throw new Error('Vui lòng mô tả bối cảnh khác.')
    put('context_other', other ? read('context_other') : '')
    for (const [key, max] of [['medication_name', 255], ['medication_taken_ago', 100], ['medication_unit', 50]]) {
      if (read(key).length > max) throw new Error(`Thông tin thuốc vượt quá ${max} ký tự.`)
      put(key, read(key))
    }
    if (!edit) {
      if (kind === 'Episode') body.medical_record_id = positiveId(read('medical_record_id'), 'Mã bệnh án')
      else body.episode_id = positiveId(episodeId, 'Mã đợt')
    }
    return body
  }

  if (!Object.hasOwn(milestones, read('milestone'))) throw new Error('Vui lòng chọn mốc tiến triển.')
  body.milestone = read('milestone')
  for (const [key, label] of Object.entries({ ...symptomFields, hives_count: 'Số nốt sẩn', local_auas: 'AUAS cục bộ' })) {
    const value = read(key)
    if (!value) {
      if (edit && record[key] != null && record[key] !== '') throw new Error(`Không thể bỏ trống ${label.toLowerCase()} đã ghi nhận.`)
      continue
    }
    const valid = key === 'local_auas' ? /^\d{1,3}(?:\.\d{1,2})?$/.test(value)
      : key === 'hives_count' ? /^\d+$/.test(value) && Number(value) <= 2147483647
        : /^(?:[0-9]|10)$/.test(value)
    if (!valid) throw new Error(key === 'local_auas' ? 'AUAS phải từ 0 đến 999,99 và có tối đa 2 chữ số thập phân.'
      : key === 'hives_count' ? 'Số nốt sẩn phải là số nguyên không âm hợp lệ.' : 'Điểm triệu chứng phải là số nguyên từ 0 đến 10.')
    body[key] = value
  }
  const url = read('annotated_url')
  if (url.length > 500 || url && !/^https?:\/\//i.test(url)) throw new Error('URL ảnh chú thích phải dùng HTTP/HTTPS và có tối đa 500 ký tự.')
  put('annotated_url', url)
  if (!edit) {
    body.attachment_id = positiveId(read('attachment_id'), 'Mã ảnh đính kèm')
    body.episode_id = positiveId(episodeId, 'Mã đợt')
    if (locationId) body.location_id = positiveId(locationId, 'Mã vị trí')
    if (read('taken_at')) body.taken_at = timestamp(read('taken_at'))
  }
  return body
}
