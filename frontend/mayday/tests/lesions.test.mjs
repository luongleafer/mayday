import test from 'node:test'
import assert from 'node:assert/strict'
import { lesionsApi, parseLesionRoute, tags } from '../src/features/lesions/api.js'
import { lesionPayload, toLocalDateTime } from '../src/features/lesions/model.js'
import { canAccess, getVisibleResourceGroups } from '../src/app/permissions.js'
import { canAccessRoute, getAppRoute } from '../src/app/routes.js'

const fields = values => {
  const data = new FormData()
  for (const [key, value] of Object.entries(values)) data.set(key, value)
  return data
}

test('lesion adapter uses all 13 feature/lesion endpoints with authenticated requests', async () => {
  const original = globalThis.fetch, calls = [], controller = new AbortController()
  const options = { accessToken: 'patient-token', signal: controller.signal }
  const body = { name: 'Đợt mới' }
  try {
    globalThis.fetch = async (url, request) => {
      calls.push({ url, request })
      return Response.json({ code: '1000', data: request.method === 'GET' && !url.endsWith('/7') ? [] : {} }, { status: request.method === 'POST' ? 201 : 200 })
    }
    await lesionsApi.list('12', options)
    await lesionsApi.detail('7', options)
    await lesionsApi.createEpisode(body, options)
    await lesionsApi.updateEpisode('7', body, options)
    await lesionsApi.deleteEpisode('7', options)
    await lesionsApi.locations('7', options)
    await lesionsApi.createLocation(body, options)
    await lesionsApi.updateLocation('8', body, options)
    await lesionsApi.deleteLocation('8', options)
    await lesionsApi.photos('8', options)
    await lesionsApi.createPhoto(body, options)
    await lesionsApi.updatePhoto('9', body, options)
    await lesionsApi.deletePhoto('9', options)
    await lesionsApi.voidPhoto('9', 'wrong image', options)
    assert.deepEqual(calls.map(({ url, request }) => [request.method, url]), [
      ['GET', '/api/v1/lesion-episodes/my?medical_record_id=12'], ['GET', '/api/v1/lesion-episodes/7'],
      ['POST', '/api/v1/lesion-episodes'], ['PATCH', '/api/v1/lesion-episodes/7'], ['DELETE', '/api/v1/lesion-episodes/7'],
      ['GET', '/api/v1/lesion-locations/episode/7'], ['POST', '/api/v1/lesion-locations'],
      ['PATCH', '/api/v1/lesion-locations/8'], ['DELETE', '/api/v1/lesion-locations/8'],
      ['GET', '/api/v1/lesion-photos/location/8'], ['POST', '/api/v1/lesion-photos'],
      ['PATCH', '/api/v1/lesion-photos/9/milestone'], ['DELETE', '/api/v1/lesion-photos/9'], ['POST', '/api/v1/lesion-photos/9/void'],
    ])
    for (const { url, request } of calls) {
      assert.equal(request.headers.Authorization, 'Bearer patient-token')
      assert.equal(request.signal, controller.signal)
      if (['PATCH', 'POST'].includes(request.method) && !url.endsWith('/void')) assert.deepEqual(JSON.parse(request.body), body)
      if (url.endsWith('/void')) assert.deepEqual(JSON.parse(request.body), { reason: 'wrong image' })
    }
  } finally { globalThis.fetch = original }
})

test('9994 is an empty patient list; write errors in 2xx responses remain errors', async () => {
  const original = globalThis.fetch
  try {
    globalThis.fetch = async () => Response.json({ code: '9994', data: null })
    assert.deepEqual(await lesionsApi.list('', {}), [])
    await assert.rejects(lesionsApi.detail('7', {}), error => error.code === '9994')
    for (const code of ['1001', '1004', '1010']) {
      globalThis.fetch = async () => Response.json({ code, data: null }, { status: 201 })
      await assert.rejects(lesionsApi.createPhoto({}, {}), error => error.code === code)
    }
    globalThis.fetch = async () => Response.json({ code: '1009' }, { status: 403 })
    await assert.rejects(lesionsApi.list('', {}), error => error.status === 403)
  } finally { globalThis.fetch = original }
})

test('patient-and-doctor backend permissions are reflected in menu and direct URLs', () => {
  for (const role of ['admin', 'doctor', 'receptionist', 'patient', 'unknown']) {
    const session = { roles: [role] }, allowed = ['doctor', 'patient'].includes(role)
    assert.equal(canAccess(session, 'lesions:view'), allowed)
    assert.equal(getVisibleResourceGroups(session).some(group => group.items.some(item => item.id === 'lesions')), allowed)
    for (const path of ['/lesions', '/lesions/7', '/lesions/7/8']) assert.equal(canAccessRoute(session, getAppRoute(path)), allowed)
  }
  for (const path of ['/lesions/0', '/lesions/-1', '/lesions/abc', '/lesions/%ZZ', '/lesions/7/8/9']) assert.equal(parseLesionRoute(path), null)
})

test('context tags preserve legacy text and enforce the Khac/context_other pair', () => {
  assert.deepEqual(tags('Sau ăn'), ['Sau ăn'])
  assert.deepEqual(tags('Khac'), ['Khac'])
  assert.deepEqual(tags('["Khac"]'), ['Khac'])
  assert.deepEqual(tags(''), [])
  assert.throws(() => lesionPayload('Episode', fields({ name: 'Mới', medical_record_id: '12', context_mode: 'other' })), /mô tả/)
  const payload = lesionPayload('Episode', fields({ name: 'Mới', medical_record_id: '12', context_mode: 'other', context_other: 'Sau tiếp xúc' }))
  assert.equal(payload.context_tags, '["Khac"]')
  assert.equal(payload.context_other, 'Sau tiếp xúc')
  const cleared = lesionPayload('Episode', fields({ name: 'Mới', context_tags: 'Sau ăn', context_mode: 'tags' }), { record: { context_tags: '["Khac"]', context_other: 'Cũ' } })
  assert.equal(cleared.context_other, '')
  assert.equal(cleared.context_tags, '["Sau ăn"]')
  const multi = lesionPayload('Episode', fields({ name: 'Mới', medical_record_id: '12', context_tags: 'Khac\nSau ăn' }))
  assert.equal(multi.context_tags, '["Khac","Sau ăn"]')
  assert.throws(() => lesionPayload('Episode', fields({ name: 'Mới', medical_record_id: '12', context_tags: 'a'.repeat(255) })), /255/)
})

test('payloads use string DTOs, preserve zero and omit unrecorded optional photo scores', () => {
  const payload = lesionPayload('Photo', fields({ milestone: 'start', attachment_id: '9', itch_score: '0', hives_count: '0', local_auas: '12.25' }), { episodeId: '7', locationId: '8' })
  assert.deepEqual(payload, { milestone: 'start', itch_score: '0', hives_count: '0', local_auas: '12.25', attachment_id: '9', episode_id: '7', location_id: '8' })
  assert.equal(Object.hasOwn(payload, 'pain_score'), false)
  assert.throws(() => lesionPayload('Photo', fields({ milestone: 'peak', attachment_id: '0' }), { episodeId: '7' }), /nguyên dương/)
  for (const [key, value] of [['itch_score', '1.5'], ['burn_score', '11'], ['hives_count', '-1'], ['local_auas', '1000'], ['local_auas', '1.234']]) {
    assert.throws(() => lesionPayload('Photo', fields({ milestone: 'start', attachment_id: '9', [key]: value }), { episodeId: '7' }))
  }
  assert.throws(() => lesionPayload('Photo', fields({ milestone: 'start' }), { record: { itch_score: '2' } }), /bỏ trống/)
})

test('edit retains original timestamps; newly entered local time includes its timezone', () => {
  const occurred_at = '2026-12-25T09:20:15+07:00'
  const local = toLocalDateTime(occurred_at)
  assert.equal(new Date(local).getTime(), new Date(occurred_at).getTime())
  const edit = lesionPayload('Location', fields({ body_part: 'Tay', occurred_at: local }), { record: { occurred_at } })
  assert.equal(edit.occurred_at, occurred_at)
  const create = lesionPayload('Location', fields({ body_part: 'Tay', occurred_at: local }), { episodeId: '7' })
  assert.equal(create.occurred_at, new Date(occurred_at).toISOString())
  assert.throws(() => lesionPayload('Episode', fields({ name: 'Mới', medical_record_id: '12', occurred_at: 'invalid' })), /Thời điểm/)
})
