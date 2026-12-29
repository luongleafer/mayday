import test from 'node:test'
import assert from 'node:assert/strict'
import { getPageItems, readListPage } from '../src/shared/pagination.js'

test('pagination keeps first, current and last pages for jumping across a large list', () => {
  for (const current of [1, 2, 10, 25, 50]) {
    const items = getPageItems(current, 50)
    assert.ok(items.includes(1))
    assert.ok(items.includes(current))
    assert.ok(items.includes(50))
    assert.ok(items.some(item => typeof item === 'string'))
    assert.ok(items.length <= 7)
  }
})

test('uses the real server total even on the last or an empty page', () => {
  assert.deepEqual(readListPage({ data: [{ id: 26 }], total_records: '26' }), {
    items: [{ id: 26 }], totalRecords: 26,
  })
  assert.deepEqual(readListPage({ data: [], total_records: 26 }), { items: [], totalRecords: 26 })
  assert.deepEqual(readListPage({ data: [], total_records: 0 }), { items: [], totalRecords: 0 })
})

test('reads nested template totals and retains compatibility with old list APIs', () => {
  assert.deepEqual(readListPage({ data: { items: [{ id: 1 }], totalRecords: 12 } }), {
    items: [{ id: 1 }], totalRecords: 12,
  })
  assert.equal(readListPage([{ id: 1 }]).totalRecords, undefined)
  assert.equal(readListPage({ data: [], total_records: 'invalid' }).totalRecords, undefined)
})
