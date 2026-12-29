export function SortControl({ label, value, onChange, options, searching = false, disabled = false }) {
  return <label className="list-sort-control">
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" aria-hidden="true">
      <path d="M4 6h16M4 12h11M4 18h6" />
    </svg>
    <span>Sắp xếp</span>
    <select aria-label={label} value={value} onChange={event => onChange(event.target.value)} disabled={disabled}>
      <option value="">{searching ? 'Phù hợp nhất' : 'Mặc định'}</option>
      {options.map(option => <option key={option.value} value={option.value}>{option.label}</option>)}
    </select>
  </label>
}
