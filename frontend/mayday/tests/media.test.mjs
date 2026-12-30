import test from 'node:test'
import assert from 'node:assert/strict'
import { mediaApi, mediaError } from '../src/features/media/api.js'
import { canAccess } from '../src/app/permissions.js'

test('batch answer-image linking uses the shared API client route and envelope', async () => {
  const originalFetch = globalThis.fetch
  let captured
  const payload = {
    answer_id: 70,
    attachments: [{ attachment_id: 55 }, { attachment_id: 56 }],
  }
  globalThis.fetch = async (url, options) => {
    captured = { url, options }
    return Response.json({
      code: '1000',
      message: 'OK',
      data: {
        total: '2',
        data: [
          { id: '91', answer_id: '70', attachment_id: '55' },
          { id: '92', answer_id: '70', attachment_id: '56' },
        ],
      },
    }, { status: 201 })
  }

  try {
    const result = await mediaApi.linkBatch(payload, { accessToken: 'test-token' })
    assert.equal(captured.url, '/api/v1/answer-images/batch')
    assert.equal(captured.options.method, 'POST')
    assert.equal(captured.options.headers.Authorization, 'Bearer test-token')
    assert.deepEqual(JSON.parse(captured.options.body), payload)
    assert.equal(result.total, '2')
    assert.deepEqual(result.data[0], { id: '91', answer_id: '70', attachment_id: '55' })
  } finally {
    globalThis.fetch = originalFetch
  }
})

test('media error messages cover GCS upload failure response code', () => {
  assert.equal(mediaError({ code: '1007' }), 'Không thể tải ảnh lên kho lưu trữ.')
})

test('media:view is doctor and patient only', () => {
  for (const role of ['admin', 'doctor', 'receptionist', 'patient', 'unknown']) {
    assert.equal(canAccess({ roles: [role] }, 'media:view'), ['doctor', 'patient'].includes(role), role)
  }
})

test('void uses POST image-attachments void endpoint with reason body', async () => {
  const originalFetch = globalThis.fetch
  let captured
  globalThis.fetch = async (url, options) => {
    captured = { url, options }
    return Response.json({ code: '1000', data: { attachment_id: '55', is_voided: true, void_reason: 'wrong image' } }, { status: 200 })
  }
  try {
    const result = await mediaApi.void('55', 'wrong image', { accessToken: 'test-token' })
    assert.equal(captured.url, '/api/v1/image-attachments/55/void')
    assert.equal(captured.options.method, 'POST')
    assert.deepEqual(JSON.parse(captured.options.body), { reason: 'wrong image' })
    assert.equal(result.is_voided, true)
  } finally { globalThis.fetch = originalFetch }
})
