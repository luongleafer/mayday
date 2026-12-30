import { useImperativeHandle, useRef } from 'react'

export function NumberInput({ type = 'number', className = '', onChange, onBlur, disabled, readOnly, ref, ...props }) {
  const inputRef = useRef(null)
  useImperativeHandle(ref, () => inputRef.current)
  if (type !== 'number') return <input ref={inputRef} type={type} className={className} onChange={onChange} onBlur={onBlur} disabled={disabled} readOnly={readOnly} {...props} />

  function step(direction) {
    const input = inputRef.current
    if (disabled || readOnly) return
    if (input.step === 'any') {
      const next = Number(input.value || 0) + direction
      const min = input.min === '' ? -Infinity : Number(input.min)
      const max = input.max === '' ? Infinity : Number(input.max)
      input.value = String(Math.min(max, Math.max(min, Number(next.toFixed(12)))))
    } else if (direction > 0) input.stepUp()
    else input.stepDown()
    onChange?.({ target: input, currentTarget: input, type: 'change' })
  }

  function handleChange(event) {
    const input = event.currentTarget
    if (input.value !== '' && input.min !== '' && Number(input.value) < Number(input.min)) {
      input.value = input.min
    }
    onChange?.(event)
  }

  return <span className={'number-input' + (disabled ? ' is-disabled' : '')}
    onBlur={event => { if (!event.currentTarget.contains(event.relatedTarget)) onBlur?.(event) }}>
    <input ref={inputRef} type="number" className={className} onChange={handleChange} disabled={disabled} readOnly={readOnly} {...props} />
    <span className="number-input-controls">
      <button type="button" aria-label="Tăng giá trị" title="Tăng giá trị" disabled={disabled || readOnly}
        onPointerDown={event => event.preventDefault()} onClick={() => step(1)}>
        <svg viewBox="0 0 16 16" aria-hidden="true"><path d="m4 10 4-4 4 4" /></svg>
      </button>
      <button type="button" aria-label="Giảm giá trị" title="Giảm giá trị" disabled={disabled || readOnly}
        onPointerDown={event => event.preventDefault()} onClick={() => step(-1)}>
        <svg viewBox="0 0 16 16" aria-hidden="true"><path d="m4 6 4 4 4-4" /></svg>
      </button>
    </span>
  </span>
}
