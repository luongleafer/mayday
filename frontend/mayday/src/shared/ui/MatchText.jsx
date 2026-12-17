import { highlightedWords } from '../search.js'

export function MatchText({ children, query }) {
  if (!query?.trim()) return children
  return highlightedWords(children, query).map(({ part, matched }, index) =>
    matched ? <mark className="search-match" key={index}>{part}</mark> : part)
}
