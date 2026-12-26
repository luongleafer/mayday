// Lucian UX/UI Prompt #017 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#017
import { useRef, useState } from 'react'
import '../media/lucian-upload.css'
import './symptom-slider.css'

export function SymptomSlider({ name, label, initialValue, disabled = false }) {
  const hasInitial = initialValue != null && initialValue !== ''
  const [recorded, setRecorded] = useState(hasInitial)
  const inactive = disabled || !recorded
  const [value, setValue] = useState(Number(initialValue ?? 0))
  const [drag, setDrag] = useState(false)
  const thumb = useRef(null)
  function position(event) {
    const rect = event.currentTarget.getBoundingClientRect()
    setValue(Math.round(Math.max(0, Math.min(1, (event.clientX - rect.left) / rect.width)) * 10))
  }
  return <div className={'ux u017' + (drag ? ' is-drag' : '') + (inactive ? ' is-inactive' : '')} style={{ '--v': value / 10 }}>
    <input type="hidden" name={name} value={value} disabled={inactive} />
    {!hasInitial && <label className="lesion-score-toggle"><input type="checkbox" checked={recorded} disabled={disabled}
      onChange={event => setRecorded(event.target.checked)} />Ghi nhận điểm {label.toLowerCase()}</label>}
    <div className="u017-head"><b>{label}</b><span>Thang điểm 0–10</span></div>
    <div className="u017-track" onPointerDown={(event) => {
      if (inactive || event.button !== 0) return
      event.currentTarget.setPointerCapture(event.pointerId)
      setDrag(true)
      position(event)
      thumb.current.focus()
    }} onPointerMove={(event) => {
      if (inactive || !event.currentTarget.hasPointerCapture(event.pointerId)) return
      position(event)
    }} onPointerUp={() => setDrag(false)} onPointerCancel={() => setDrag(false)}>
      <span className="u017-fill" aria-hidden="true" />
      <span className="u017-bub" aria-hidden="true"><span>{recorded ? value : '—'}</span></span>
      <span ref={thumb} className="u017-thumb" role="slider" tabIndex={inactive ? -1 : 0} aria-disabled={inactive} aria-label={label}
        aria-valuemin={0} aria-valuemax={10} aria-valuenow={value} aria-valuetext={recorded ? value + ' trên 10' : 'Chưa ghi nhận'}
        onKeyDown={(event) => {
          if (inactive) return
          const delta = { ArrowRight: 1, ArrowUp: 1, ArrowLeft: -1, ArrowDown: -1, PageUp: 2, PageDown: -2, Home: -10, End: 10 }[event.key]
          if (delta === undefined) return
          event.preventDefault()
          setValue(Math.max(0, Math.min(10, value + delta)))
        }} />
    </div>
    <div className="u017-ticks" aria-hidden="true">{[0, 2, 5, 8, 10].map((tick) => <span key={tick} className={recorded && tick <= value ? 'on' : ''}>{tick}</span>)}</div>
  </div>
}
