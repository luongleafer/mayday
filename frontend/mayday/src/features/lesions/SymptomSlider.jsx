// Lucian UX/UI Prompt #017 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#017
import { useRef, useState } from 'react'
import '../media/lucian-upload.css'
import './symptom-slider.css'

export function SymptomSlider({ name, label, initialValue }) {
  const [value, setValue] = useState(Number(initialValue ?? 0))
  const [drag, setDrag] = useState(false)
  const [tilt, setTilt] = useState(0)
  const thumb = useRef(null)
  const previous = useRef(0)
  function position(event) {
    const rect = event.currentTarget.getBoundingClientRect()
    setValue(Math.round(Math.max(0, Math.min(1, (event.clientX - rect.left) / rect.width)) * 10))
  }
  return <div className={'ux u017' + (drag ? ' is-drag' : '')} style={{ '--v': value / 10, '--tilt': tilt + 'deg' }}>
    <input type="hidden" name={name} value={value} />
    <div className="u017-head"><b>{label}</b><span>Thang điểm 0–10</span></div>
    <div className="u017-track" onPointerDown={(event) => {
      if (event.button !== 0) return
      event.currentTarget.setPointerCapture(event.pointerId)
      previous.current = event.clientX
      setDrag(true)
      position(event)
      thumb.current.focus()
    }} onPointerMove={(event) => {
      if (!event.currentTarget.hasPointerCapture(event.pointerId)) return
      setTilt(Math.max(-22, Math.min(22, (previous.current - event.clientX) * 2)))
      previous.current = event.clientX
      position(event)
    }} onPointerUp={() => { setDrag(false); setTilt(0) }} onPointerCancel={() => { setDrag(false); setTilt(0) }}>
      <span className="u017-fill" aria-hidden="true" />
      <span className="u017-bub" aria-hidden="true"><span>{value}</span></span>
      <span ref={thumb} className="u017-thumb" role="slider" tabIndex={0} aria-label={label}
        aria-valuemin={0} aria-valuemax={10} aria-valuenow={value} aria-valuetext={value + ' trên 10'}
        onKeyDown={(event) => {
          const delta = { ArrowRight: 1, ArrowUp: 1, ArrowLeft: -1, ArrowDown: -1, PageUp: 2, PageDown: -2, Home: -10, End: 10 }[event.key]
          if (delta === undefined) return
          event.preventDefault()
          setValue(Math.max(0, Math.min(10, value + delta)))
        }} />
    </div>
    <div className="u017-ticks" aria-hidden="true">{[0, 2, 5, 8, 10].map((tick) => <span key={tick} className={tick <= value ? 'on' : ''}>{tick}</span>)}</div>
  </div>
}
