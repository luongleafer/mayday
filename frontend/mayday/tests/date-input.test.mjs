import test from 'node:test'
import assert from 'node:assert/strict'
import { displayDate, parseDate } from '../src/shared/dateInput.js'

test('date inputs accept valid leap days and common Vietnamese separators', () => {
  assert.equal(parseDate('29/2/2024'), '2024-02-29')
  assert.equal(parseDate('1.12.2026'), '2026-12-01')
  assert.equal(parseDate('01-12-2026'), '2026-12-01')
  assert.equal(displayDate('2026-12-01'), '01/12/2026')
})

test('invalid months and impossible dates return validation failure without throwing', () => {
  for (const date of ['', '31/02/2026', '29/02/2025', '01/13/2026', '00/12/2026', '31/04/2026', 'abc']) {
    assert.equal(parseDate(date), '', date)
  }
})
