export function normalizeSearch(value) {
  return String(value ?? '').normalize('NFD').replace(/\p{M}/gu, '').toLowerCase().replaceAll('đ', 'd')
}

function words(text) {
  return normalizeSearch(text).match(/[\p{L}\p{N}]+/gu) || []
}

// One insertion, deletion, substitution or adjacent transposition in a word.
function near(a, b) {
  if (a.length < 3 || !/^\p{L}+$/u.test(a) || !/^\p{L}+$/u.test(b) || Math.abs(a.length - b.length) > 1) return false
  let i = 0
  while (i < a.length && a[i] === b[i]) i++
  if (a.length !== b.length) {
    return a.length > b.length ? a.slice(i + 1) === b.slice(i) : b.slice(i + 1) === a.slice(i)
  }
  return a.slice(i + 1) === b.slice(i + 1) ||
    (a[i] === b[i + 1] && a[i + 1] === b[i] && a.slice(i + 2) === b.slice(i + 2))
}

function quality(word, term) {
  if (word === term) return 3
  if (word.includes(term)) return 2
  return near(term, word) ? 1 : 0
}

export function rankedResults(rows, query, fields) {
  const terms = [...new Set(words(query))]
  if (!terms.length) return query.trim() ? [] : rows
  const phrase = words(query).join(' ')
  return rows.map(row => {
    const values = fields(row).map(words)
    const tokens = values.flat()
    const scores = terms.map(term => tokens.reduce((best, word) => Math.max(best, quality(word, term)), 0))
    const exact = values.some(value => value.join(' ') === phrase)
    return { row, count: scores.filter(Boolean).length, exact, score: scores.reduce((a,b) => a+b, 0) }
  }).filter(hit => hit.count).sort((a,b) => b.count-a.count || Number(b.exact)-Number(a.exact) || b.score-a.score)
    .map(hit => hit.row)
}

export function highlightedWords(text, query) {
  const terms = words(query)
  if (typeof text === 'string' && /^[\d\s]+$/.test(text) &&
      terms.some(term => /^\d+$/.test(term) && text.replace(/\s/g, '').includes(term))) {
    return [{ part: text, matched: true }]
  }
  return String(text ?? '').split(/([\p{L}\p{M}\p{N}]+)/u).map((part, index) => ({
    part, matched: index % 2 === 1 && terms.some(term => quality(normalizeSearch(part), term)),
  }))
}
