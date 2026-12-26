import test from 'node:test'
import assert from 'node:assert/strict'
import { highlightedWords, rankedResults } from '../src/shared/search.js'

test('rank exact phrases before longer matches, then partial matches', () => {
  const values = ['abc ghi', 'abc def ghi', 'ghi', 'abc def']
  assert.deepEqual(rankedResults(values, 'ABC def', x => [x]), ['abc def', 'abc def ghi', 'abc ghi'])
})

test('match across fields, preserve Vietnamese text, and tolerate a swapped letter', () => {
  const entries = [['Đông', 'Hà Nội'], ['Hải Dương', 'Đông'], ['Huế', 'Miền Trung']]
  assert.deepEqual(rankedResults(entries, 'dong noi', x => x), entries.slice(0, 2))
  assert.deepEqual(highlightedWords('Đông Anh', 'dn og').filter(x => x.matched), [])
  assert.deepEqual(highlightedWords('Đông Anh', 'dnog').filter(x => x.matched), [{ part: 'Đông', matched: true }])
})

test('phone searches highlight formatted digits and reject mistyped digits', () => {
  assert.ok(highlightedWords('0901 234 567', '12345').some(x => x.matched))
  assert.deepEqual(rankedResults(['0901234567'], '0901234568', x => [x]), [])
})
