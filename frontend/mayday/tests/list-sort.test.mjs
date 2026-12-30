import test from 'node:test'
import assert from 'node:assert/strict'
import { sortRows } from '../src/shared/sort.js'
import { searchRows } from '../src/features/facilities/model/searchRows.js'

test('sorts the entire accent-insensitive search result before taking a page', () => {
  const rows = Array.from({ length: 22 }, (_, i) => ({ name: `Phòng ${22 - i}` }))
  const results = sortRows(searchRows(rows, [{ key: 'name' }], 'phong'), 'name:asc', ['name'])
  assert.equal(results.length, 22)
  assert.deepEqual(results.slice(0, 2).map(row => row.name), ['Phòng 1', 'Phòng 2'])
  assert.equal(results.slice(10, 20)[0].name, 'Phòng 11')
  assert.equal(rows[0].name, 'Phòng 22')
})

test('default preserves relevance; explicit direction is stable and empty fields stay last', () => {
  const rows = [{ name: 'Đà Nẵng' }, { name: 'da nang' }, { name: 'An' }, { name: null }]
  assert.equal(sortRows(rows, '', ['name']), rows)
  assert.equal(sortRows(rows, 'unknown:asc', ['name']), rows)
  assert.deepEqual(sortRows(rows, 'name:asc', ['name']), [rows[2], rows[0], rows[1], rows[3]])
  assert.deepEqual(sortRows(rows, 'name:desc', ['name']), [rows[0], rows[1], rows[2], rows[3]])
})
