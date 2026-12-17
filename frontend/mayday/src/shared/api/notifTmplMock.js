import { ApiError } from './http.js'

export const MOCK_ADMIN_CREDENTIALS = {
  phone: '0900000002',
  password: 'admin123',
}

const MOCK_SIGNATURE = 'mock-demo-signature'

function encodeBase64Url(obj) {
  const bytes = new TextEncoder().encode(JSON.stringify(obj))
  let binary = ''
  bytes.forEach((b) => {
    binary += String.fromCharCode(b)
  })
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '')
}

function createMockAdminToken() {
  const header = encodeBase64Url({ alg: 'HS256', typ: 'JWT' })
  const payload = encodeBase64Url({
    sub: '2',
    roles: ['ROLE_ADMIN'],
    exp: Math.floor(Date.now() / 1000) + 60 * 60 * 24 * 30,
  })
  return `${header}.${payload}.${MOCK_SIGNATURE}`
}

export function isMockDemoToken(accessToken) {
  return typeof accessToken === 'string' && accessToken.endsWith(`.${MOCK_SIGNATURE}`)
}

export function isMockDemoLogin(path, method, body) {
  return (
    String(method || 'GET').toUpperCase() === 'POST' &&
    path === '/auth/login' &&
    String(body?.phone ?? '').trim() === MOCK_ADMIN_CREDENTIALS.phone &&
    String(body?.password ?? '') === MOCK_ADMIN_CREDENTIALS.password
  )
}

function createInitialStore() {
  const notifications = [
    {
      id: '101',
      user_id: '2',
      title: 'Đã có kết quả xét nghiệm',
      body: 'Kết quả xét nghiệm IgE toàn phần của bệnh án MR001 đã được cập nhật.',
      type: 'lab_result',
      reference_id: '1',
      is_read: '0',
      created_at: '2026-12-18T08:30:00+07:00',
      updated_at: '2026-12-18T08:30:00+07:00',
    },
    {
      id: '102',
      user_id: '2',
      title: 'Nhắc lịch tái khám',
      body: 'Bệnh nhân Nguyễn Thị Mai có lịch tái khám lúc 09:00 ngày 20/12/2026.',
      type: 'appointment',
      reference_id: '12',
      is_read: '0',
      created_at: '2026-12-18T07:45:00+07:00',
      updated_at: '2026-12-18T07:45:00+07:00',
    },
    {
      id: '103',
      user_id: '2',
      title: 'Cập nhật mẫu phiếu khám mề đay',
      body: 'Mẫu phiếu TMPL_URT phiên bản 1.0 đã được kích hoạt trên hệ thống.',
      type: 'general',
      reference_id: null,
      is_read: '0',
      created_at: '2026-12-17T17:20:00+07:00',
      updated_at: '2026-12-17T17:20:00+07:00',
    },
    ...Array.from({ length: 10 }, (_, idx) => ({
      id: String(104 + idx),
      user_id: '2',
      title: `Thông báo hệ thống #${idx + 1}`,
      body: `Bản ghi thông báo mẫu số ${idx + 1} phục vụ kiểm tra phân trang 10 bản ghi/trang.`,
      type: idx % 2 === 0 ? 'general' : 'appointment',
      reference_id: null,
      is_read: '1',
      created_at: `2026-12-${String(16 - Math.min(idx, 10)).padStart(2, '0')}T10:00:00+07:00`,
      updated_at: `2026-12-${String(16 - Math.min(idx, 10)).padStart(2, '0')}T10:00:00+07:00`,
    })),
  ]

  const templates = [
    {
      code_template: 'TMPL_URT',
      name: 'Mẫu khám mề đay',
      description: 'Mẫu phiếu khám chuẩn cho bệnh nhân mề đay cấp và mạn tính.',
      version: '1.0',
      is_active: '1',
      in_use: true,
      created_at: '2026-11-01T08:00:00+07:00',
      sections: [
        {
          section_id: '1',
          template_id: 'TMPL_URT',
          title: 'Triệu chứng',
          order: '1',
          is_required: '1',
          filled_by: 'patient',
          questions: [
            {
              question_id: 'Q_RASH',
              section_id: '1',
              question_text: 'Bạn có nổi mẩn không?',
              type_question: 'radio',
              order: '1',
              is_required: '1',
              options: [
                { id: '1', option_text: 'Có', option_value: 'YES' },
                { id: '2', option_text: 'Không', option_value: 'NO' },
              ],
            },
            {
              question_id: 'Q_AREA',
              section_id: '1',
              question_text: 'Mẩn xuất hiện ở vị trí nào?',
              type_question: 'checkbox',
              order: '2',
              parent_question_id: 'Q_RASH',
              show_if_answer: 'YES',
              options: [
                { id: '3', option_text: 'Cánh tay', option_value: 'ARM' },
                { id: '4', option_text: 'Thân mình', option_value: 'TRUNK' },
              ],
            },
          ],
        },
        {
          section_id: '2',
          template_id: 'TMPL_URT',
          title: 'Theo dõi',
          order: '2',
          is_required: '0',
          filled_by: 'doctor',
          questions: [
            {
              question_id: 'Q_NOTE',
              section_id: '2',
              question_text: 'Ghi chú đánh giá của bác sĩ',
              type_question: 'text',
              placeholder: 'Nhập nhận xét lâm sàng...',
              order: '1',
              options: [],
            },
          ],
        },
      ],
    },
    {
      code_template: 'TMPL_FOLLOW',
      name: 'Mẫu tái khám',
      description: 'Đánh giá đáp ứng điều trị sau 7–14 ngày.',
      version: '1.2',
      is_active: '1',
      in_use: false,
      created_at: '2026-11-05T09:00:00+07:00',
      sections: [],
    },
    {
      code_template: 'TMPL_DRAFT',
      name: 'Mẫu thử nghiệm',
      description: 'Bản nháp đang xây dựng.',
      version: '0.1',
      is_active: '0',
      in_use: false,
      created_at: '2026-11-10T14:00:00+07:00',
      sections: [],
    },
    ...Array.from({ length: 9 }, (_, idx) => ({
      code_template: `TMPL_DEMO_${idx + 1}`,
      name: `Mẫu phiếu khám chuyên khoa #${idx + 1}`,
      description: 'Mẫu phiếu dùng để kiểm tra phân trang 10 bản ghi/trang.',
      version: '1.0',
      is_active: idx % 3 === 0 ? '0' : '1',
      in_use: false,
      created_at: '2026-11-12T08:00:00+07:00',
      sections: [],
    })),
  ]

  return {
    notifications,
    templates,
    fcmTokens: [],
    nextSectionId: 3,
    nextOptionId: 10,
  }
}

const store = createInitialStore()

function ok(data, { code = '1000', message = 'Thành công', returnEnvelope = false, extra = {} } = {}) {
  const envelope = { code, message, data, ...extra }
  return returnEnvelope ? envelope : data
}

function fail(status, code, message) {
  throw new ApiError(message, { status, code })
}

export async function handleNotifTmplMockRequest(path, { method = 'GET', body, returnEnvelope = false } = {}) {
  const upperMethod = String(method || 'GET').toUpperCase()
  const [pathname, rawQuery = ''] = path.split('?')
  const params = new URLSearchParams(rawQuery)

  if (upperMethod === 'POST' && pathname === '/auth/login') {
    return ok(
      {
        token: createMockAdminToken(),
        user_info: {
          user_id: 2,
          full_name: 'Staff 2',
          phone: MOCK_ADMIN_CREDENTIALS.phone,
          roles: ['admin'],
        },
      },
      { message: 'Đăng nhập thành công (Mock)', returnEnvelope },
    )
  }

  // Dashboard stats fallback so Admin dashboard loads cleanly
  if (upperMethod === 'GET' && ['/v1/branches', '/v1/departments', '/v1/rooms'].includes(pathname)) {
    return ok([{ id: 1, name: 'Cơ sở mẫu' }], { returnEnvelope })
  }
  if (upperMethod === 'GET' && pathname === '/v1/doctor/patients') {
    return ok([], { returnEnvelope, extra: { total_records: '0' } })
  }

  // Slide 10: token01
  if (upperMethod === 'POST' && (pathname === '/v1/notifications/' || pathname === '/v1/notifications')) {
    const fcmToken = String(body?.fcm_token ?? '').trim()
    if (!fcmToken) fail(400, '9101', 'FCM token is required')
    const now = new Date().toISOString()
    const record = {
      id: String(store.fcmTokens.length + 1),
      user_id: '2',
      fcm_token: fcmToken,
      device_type: body?.device_type || 'web',
      created_at: now,
      updated_at: now,
    }
    store.fcmTokens.push(record)
    return ok(record, { code: '1001', message: 'Đăng ký Token thành công', returnEnvelope })
  }

  // Slide 10: notif01
  if (upperMethod === 'GET' && (pathname === '/v1/notifications/' || pathname === '/v1/notifications')) {
    const page = Math.max(1, Number(params.get('page') || 1))
    const limit = Math.max(1, Number(params.get('limit') || 10))
    const paged = store.notifications.slice((page - 1) * limit, page * limit)
    return ok(paged, { returnEnvelope, extra: { total_records: String(store.notifications.length) } })
  }

  // Slide 10: notif02
  const readMatch = pathname.match(/^\/v1\/notifications\/([^/]+)\/read$/)
  if (upperMethod === 'PUT' && readMatch) {
    const id = decodeURIComponent(readMatch[1])
    const target = store.notifications.find((n) => String(n.id) === id)
    if (!target) fail(404, '9102', 'Notification not found')
    target.is_read = '1'
    target.updated_at = new Date().toISOString()
    return ok(target, { message: 'Đã đánh dấu đọc', returnEnvelope })
  }

  // Slide 10: notif04
  const delNotifMatch = pathname.match(/^\/v1\/notifications\/([^/]+)$/)
  if (upperMethod === 'DELETE' && delNotifMatch) {
    const id = decodeURIComponent(delNotifMatch[1])
    const idx = store.notifications.findIndex((n) => String(n.id) === id)
    if (idx === -1) fail(404, '9102', 'Notification not found')
    store.notifications.splice(idx, 1)
    return ok({}, { message: 'Xóa thông báo thành công', returnEnvelope })
  }

  // Slide 11: tmpl02
  if (upperMethod === 'GET' && pathname === '/v1/templates/all') {
    const page = Math.max(1, Number(params.get('page') || 1))
    const limit = Math.max(1, Number(params.get('limit') || 10))
    const isActive = params.get('is_active')
    const filtered = isActive ? store.templates.filter((t) => t.is_active === isActive) : store.templates
    const paged = filtered.slice((page - 1) * limit, page * limit)
    return ok(paged, { returnEnvelope, extra: { total_records: String(filtered.length) } })
  }

  // Slide 11: tmpl01
  if (upperMethod === 'POST' && pathname === '/v1/templates') {
    const codeTemplate = String(body?.code_template ?? '').trim()
    if (store.templates.some((t) => t.code_template === codeTemplate)) {
      fail(409, '4102', 'Template code already exists')
    }
    const created = {
      code_template: codeTemplate,
      name: String(body?.name ?? '').trim(),
      description: String(body?.description ?? '').trim(),
      version: String(body?.version ?? '1.0').trim() || '1.0',
      is_active: String(body?.is_active ?? '1'),
      in_use: false,
      created_at: new Date().toISOString(),
      sections: [],
    }
    store.templates.unshift(created)
    return ok(created, { code: '1001', message: 'Created successfully', returnEnvelope })
  }

  // Slide 11: sec02 & sec03
  const sectionMatch = pathname.match(/^\/v1\/templates\/sections\/([^/]+)$/)
  if (sectionMatch) {
    const secId = decodeURIComponent(sectionMatch[1])
    let ownerTemplate = null
    let secIndex = -1
    for (const tmpl of store.templates) {
      const idx = (tmpl.sections || []).findIndex((s) => String(s.section_id) === secId)
      if (idx !== -1) {
        ownerTemplate = tmpl
        secIndex = idx
        break
      }
    }
    if (!ownerTemplate) fail(404, '4103', 'Section not found')

    if (upperMethod === 'PUT') {
      const sec = ownerTemplate.sections[secIndex]
      if (body?.title !== undefined) sec.title = body.title
      if (body?.order !== undefined) sec.order = String(body.order)
      if (body?.is_required !== undefined) sec.is_required = String(body.is_required)
      if (body?.filled_by !== undefined) sec.filled_by = body.filled_by
      return ok(sec, { returnEnvelope })
    }
    if (upperMethod === 'DELETE') {
      ownerTemplate.sections.splice(secIndex, 1)
      return ok({}, { returnEnvelope })
    }
  }

  // Slide 11: ques01
  const addQuesMatch = pathname.match(/^\/v1\/templates\/sections\/([^/]+)\/questions$/)
  if (upperMethod === 'POST' && addQuesMatch) {
    const secId = decodeURIComponent(addQuesMatch[1])
    let targetSec = null
    for (const tmpl of store.templates) {
      const found = (tmpl.sections || []).find((s) => String(s.section_id) === secId)
      if (found) {
        targetSec = found
        break
      }
    }
    if (!targetSec) fail(404, '4103', 'Section not found')
    const created = {
      question_id: body?.question_id,
      section_id: secId,
      question_text: body?.question_text,
      type_question: body?.type_question || 'text',
      placeholder: body?.placeholder || '',
      order: String(body?.order ?? '1'),
      is_required: String(body?.is_required ?? '0'),
      parent_question_id: body?.parent_question_id || null,
      show_if_answer: body?.show_if_answer || null,
      options: (body?.options || []).map((o) => ({
        id: String(store.nextOptionId++),
        option_text: o.option_text,
        option_value: o.option_value,
      })),
    }
    targetSec.questions.push(created)
    return ok(created, { code: '1001', message: 'Created successfully', returnEnvelope })
  }

  // Slide 11: ques02 & ques03
  const quesMatch = pathname.match(/^\/v1\/templates\/questions\/([^/]+)$/)
  if (quesMatch) {
    const qId = decodeURIComponent(quesMatch[1])
    let targetSec = null
    let qIndex = -1
    for (const tmpl of store.templates) {
      for (const sec of tmpl.sections || []) {
        const idx = (sec.questions || []).findIndex((q) => String(q.question_id) === qId)
        if (idx !== -1) {
          targetSec = sec
          qIndex = idx
          break
        }
      }
      if (targetSec) break
    }
    if (!targetSec) fail(404, '4104', 'Question not found')

    if (upperMethod === 'PUT') {
      const q = targetSec.questions[qIndex]
      if (body?.question_text !== undefined) q.question_text = body.question_text
      if (body?.placeholder !== undefined) q.placeholder = body.placeholder
      if (body?.order !== undefined) q.order = String(body.order)
      if (body?.show_if_answer !== undefined) q.show_if_answer = body.show_if_answer
      if (Array.isArray(body?.options)) {
        q.options = body.options.map((o) => ({
          id: o.id ? String(o.id) : String(store.nextOptionId++),
          option_text: o.option_text,
          option_value: o.option_value,
        }))
      }
      return ok(q, { returnEnvelope })
    }
    if (upperMethod === 'DELETE') {
      targetSec.questions.splice(qIndex, 1)
      return ok({}, { returnEnvelope })
    }
  }

  // Slide 11: sec01
  const addSecMatch = pathname.match(/^\/v1\/templates\/([^/]+)\/sections$/)
  if (upperMethod === 'POST' && addSecMatch) {
    const tmplId = decodeURIComponent(addSecMatch[1])
    const tmpl = store.templates.find((t) => t.code_template === tmplId)
    if (!tmpl) fail(404, '4101', 'Template not found')
    const created = {
      section_id: String(store.nextSectionId++),
      template_id: tmplId,
      title: body?.title,
      order: String(body?.order ?? '1'),
      is_required: String(body?.is_required ?? '0'),
      filled_by: body?.filled_by || 'patient',
      questions: [],
    }
    tmpl.sections.push(created)
    return ok(created, { code: '1001', message: 'Created successfully', returnEnvelope })
  }

  // Slide 11: tmpl03, tmpl04, tmpl05
  const tmplMatch = pathname.match(/^\/v1\/templates\/([^/]+)$/)
  if (tmplMatch) {
    const tmplId = decodeURIComponent(tmplMatch[1])
    const idx = store.templates.findIndex((t) => t.code_template === tmplId)
    if (idx === -1) fail(404, '4101', 'Template not found')
    const tmpl = store.templates[idx]

    if (upperMethod === 'GET') return ok(tmpl, { returnEnvelope })
    if (upperMethod === 'PUT') {
      if (body?.name !== undefined) tmpl.name = body.name
      if (body?.description !== undefined) tmpl.description = body.description
      if (body?.version !== undefined) tmpl.version = body.version
      if (body?.is_active !== undefined) tmpl.is_active = String(body.is_active)
      return ok(tmpl, { returnEnvelope })
    }
    if (upperMethod === 'DELETE') {
      if (tmpl.in_use) fail(409, '4105', 'Template in use cannot be deleted')
      store.templates.splice(idx, 1)
      return ok({}, { returnEnvelope })
    }
  }

  fail(404, '4004', `Mock endpoint not found: ${upperMethod} ${pathname}`)
}
