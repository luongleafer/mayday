// Lucian UX/UI Prompt #157 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#157
import { useState } from 'react'
import './uas7-chart.css'

const DAY = 86400000
export const demoRecords = [
  { score_date: '2026-03-25', iss7: 3, hss7: 2, daily_score: 5 },
  { score_date: '2026-03-26', iss7: 2, hss7: 2, daily_score: 4 },
  { score_date: '2026-03-27', iss7: 2, hss7: 1, daily_score: 3 },
  { score_date: '2026-03-28', iss7: 1, hss7: 2, daily_score: 3 },
  { score_date: '2026-03-29', iss7: 1, hss7: 1, daily_score: 2 },
  { score_date: '2026-03-30', iss7: 1, hss7: 0, daily_score: 1 },
  { score_date: '2026-03-31', iss7: 0, hss7: 1, daily_score: 1 },
]

function chartDays(records, endDate) {
  const valid = records.filter(r => /^\d{4}-\d{2}-\d{2}$/.test(r.score_date ?? '') && [r.iss7, r.hss7].every(v => v !== null && v !== '' && /^[0-3]$/.test(String(v))))
  const dates = valid.map(r => r.score_date).sort()
  if (!dates.length) return []
  const end = Date.parse((endDate || dates.at(-1)) + 'T00:00:00Z')
  const byDate = new Map(valid.map(r => [r.score_date, r]))
  return Array.from({ length: 7 }, (_, i) => {
    const date = new Date(end - (6 - i) * DAY).toISOString().slice(0, 10)
    const row = byDate.get(date)
    return { date, iss: row ? Number(row.iss7) : null, hss: row ? Number(row.hss7) : null }
  })
}

export function Uas7Chart({ records, preview = false }) {
  const [selected, setSelected] = useState(null)
  const [hovered, setHovered] = useState(null)
  const [offset, setOffset] = useState(0)
  const sourceRecords = preview ? demoRecords : records
  const dates = sourceRecords.map(r => r.score_date).filter(Boolean).sort()
  const newest = dates.at(-1)
  const end = newest ? new Date(Date.parse(newest + 'T00:00:00Z') - offset * 7 * DAY).toISOString().slice(0, 10) : null
  const days = chartDays(sourceRecords, end)
  const known = days.filter(d => d.iss !== null)
  const x = i => 24 + i * 48
  const y = value => 166 - value * 25
  const groups = []
  days.forEach((d, i) => { if (d.iss !== null) { if (!i || days[i - 1].iss === null) groups.push([]); groups.at(-1).push({ ...d, i }) } })
  const area = (group, kind) => group.map((d, i) => `${i ? 'L' : 'M'}${x(d.i)} ${y(kind === 'sum' ? d.iss + d.hss : d[kind])}`).join(' ') + `L${x(group.at(-1).i)} 166L${x(group[0].i)} 166Z`
  const totalIss = known.reduce((sum, d) => sum + d.iss, 0)
  const totalHss = known.reduce((sum, d) => sum + d.hss, 0)
  const total = totalIss + totalHss
  return <section className="u157-uas7" aria-label="Biểu đồ điểm triệu chứng hằng ngày">
    <div className="head"><h3>Diễn biến điểm triệu chứng hằng ngày</h3><small>ISS7 + HSS7 · Tổng ngày từ 0 đến 6</small></div>
    {!days.length ? <p className="status">Chưa có điểm để hiển thị biểu đồ.</p> : <>
      <div className="inline"><button type="button" aria-label="Xem 7 ngày trước" disabled={days[0].date <= dates[0]} onClick={() => setOffset(v => v + 1)}>←</button><small>{days[0].date.split('-').reverse().join('/')} – {days[6].date.split('-').reverse().join('/')}</small><button type="button" aria-label="Xem 7 ngày sau" disabled={!offset} onClick={() => setOffset(v => Math.max(0, v - 1))}>→</button></div>
      <div className="chart-wrap">
        <svg className={'area' + (selected ? ' isolated' : '')} viewBox="0 0 336 190" role="img" aria-label="Biểu đồ ISS7, HSS7 và tổng điểm theo ngày">
          {[0, 2, 4, 6].map(v => <g key={v}><path className="gridline" d={`M24 ${y(v)}H312`} /><text x="4" y={y(v) + 4}>{v}</text></g>)}
          {groups.map((g, i) => <g key={i}>
            {g.length > 1 && <><path data-k="hss" d={area(g, 'sum')} fill="var(--series-hss)" /><path data-k="iss" d={area(g, 'iss')} fill="var(--series-iss)" /><path className="solo-area" d={area(g, selected || 'iss')} fill={selected === 'hss' ? 'var(--series-hss)' : 'var(--series-iss)'} /></>}
            {g.map(d => <g key={d.date}><circle className="chart-point" cx={x(d.i)} cy={y(selected ? d[selected] : d.iss + d.hss)} r="3" fill={selected === 'iss' ? 'var(--series-iss)' : 'var(--series-hss)'} />{!selected && <circle className="chart-point" cx={x(d.i)} cy={y(d.iss)} r="2.5" fill="var(--series-iss)" />}</g>)}
          </g>)}
          {days.map((d, i) => <g key={d.date} className={d.iss === null ? 'chart-day is-missing' : 'chart-day'}>
            <text x={x(i)} y="187" textAnchor="middle">{d.date.slice(8)}/{d.date.slice(5, 7)}</text>
            {d.iss !== null && <rect className="chart-hit" x={x(i) - 18} y="20" width="36" height="150" tabIndex="0" aria-label={`${d.date}: ISS7 ${d.iss}, HSS7 ${d.hss}, tổng ${d.iss + d.hss}`} onMouseEnter={() => setHovered(d)} onMouseLeave={() => setHovered(null)} onFocus={() => setHovered(d)} onBlur={() => setHovered(null)} />}
          </g>)}
        </svg>
        {hovered && <div className="chart-tooltip" role="status"><strong>{hovered.date.split('-').reverse().join('/')}</strong><span><i className="tooltip-iss" />ISS7 · Ngứa <b>{hovered.iss}</b></span><span><i className="tooltip-hss" />HSS7 · Sẩn phù <b>{hovered.hss}</b></span><span className="tooltip-total">Tổng ngày <b>{hovered.iss + hovered.hss} / 6</b></span></div>}
      </div>
      <div className="controls" role="group" aria-label="Chỉ số trên biểu đồ">{[['iss', 'ISS7 · Ngứa'], ['hss', 'HSS7 · Sẩn phù']].map(([key, label]) => <button key={key} type="button" aria-pressed={selected === key} onClick={() => setSelected(v => v === key ? null : key)}><i style={{ background: `var(--series-${key})` }} />{label}</button>)}</div>
      <div className="status" aria-live="polite">{selected ? `${selected.toUpperCase()}7 · ${selected === 'iss' ? totalIss : totalHss} điểm cộng dồn · ${total ? Math.round((selected === 'iss' ? totalIss : totalHss) / total * 100) : 0}% tổng điểm đã ghi` : `${known.length}/7 ngày có nhật ký · Bấm chú giải để xem riêng từng chỉ số.`}</div>
      <p className="status">Ngày chưa ghi nhận để trống. Điểm cộng dồn không phải kết luận UAS7 tuần.</p>
      <details><summary>Dữ liệu biểu đồ</summary><table><thead><tr><th>Ngày</th><th>ISS7</th><th>HSS7</th><th>Tổng</th></tr></thead><tbody>{days.map(d => <tr key={d.date}><td>{d.date.split('-').reverse().join('/')}</td><td>{d.iss ?? '—'}</td><td>{d.hss ?? '—'}</td><td>{d.iss === null ? 'Chưa ghi' : d.iss + d.hss}</td></tr>)}</tbody></table></details>
    </>}
  </section>
}
