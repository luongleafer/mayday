import test from 'node:test'
import assert from 'node:assert/strict'
import { searchFacilities } from '../src/features/facilities/api/search.js'

test('quick search sends keyword, result limit, authentication and cancellation to backend', async () => {
  const originalFetch = globalThis.fetch
  const controller = new AbortController()
  const items = [{ type: 'rooms', id: 3, name: 'Phòng khám', context: 'Da liễu', path: '/rooms/3' }]
  try {
    globalThis.fetch = async (url, options) => {
      const parsed = new URL(url, 'http://localhost')
      assert.equal(parsed.pathname, '/api/v1/search/facilities')
      assert.equal(parsed.searchParams.get('q'), 'da lieu & dong')
      assert.equal(parsed.searchParams.get('limit'), '8')
      assert.equal(options.headers.Authorization, 'Bearer test-token')
      assert.equal(options.signal, controller.signal)
      return Response.json({ code: '1000', data: items })
    }
    assert.deepEqual(await searchFacilities('da lieu & dong', { accessToken: 'test-token', signal: controller.signal }), items)
    globalThis.fetch = async () => Response.json({ code: '1009', message: 'Denied' }, { status: 403 })
    await assert.rejects(searchFacilities('dong', {}), error => error.status === 403)
  } finally {
    globalThis.fetch = originalFetch
  }
})
