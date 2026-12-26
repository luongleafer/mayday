import { useId, useRef, useState } from 'react'
import { Icon } from '../../../shared/ui/Icon.jsx'
import { MatchText } from '../../../shared/ui/MatchText.jsx'
import { rankedResults } from '../../../shared/search.js'

function optionLabel(option) {
  if (!option) return ''
  return option.label + (option.context ? ' — ' + option.context : '')
}

export function ParentPicker({
  id, name, options, initialValue, placeholder, groupLabel, icon,
  required, invalid, describedBy, onChange, disabled,
}) {
  const listId = useId()
  const inputRef = useRef(null)
  const [selection, setSelection] = useState(String(initialValue ?? ''))
  const [menu, setMenu] = useState(null)
  const active = menu !== null
  const selected = options.find(({ id: optionId }) => String(optionId) === selection)
  const query = menu?.query || ''
  const matches = rankedResults(options, query, option => [option.label, option.context])
  const activeIndex = menu?.index ?? -1

  function open() {
    if (!disabled) setMenu((current) => current ?? { query: '', index: options.indexOf(selected) })
  }

  function choose(option) {
    setSelection(String(option.id))
    setMenu(null)
    inputRef.current.focus()
    onChange(option.id)
  }

  function onKeyDown(event) {
    if (event.key === 'Escape' && active) {
      event.preventDefault()
      event.stopPropagation()
      setMenu(null)
    } else if (event.key === 'ArrowDown' || event.key === 'ArrowUp') {
      event.preventDefault()
      if (!active) {
        open()
        return
      }
      const step = event.key === 'ArrowDown' ? 1 : -1
      const index = Math.min(Math.max(0, activeIndex + step), matches.length - 1)
      setMenu({ ...menu, index })
      document.getElementById(listId + '-' + index)?.scrollIntoView({ block: 'nearest' })
    } else if (event.key === 'Enter' && active) {
      event.preventDefault()
      const option = matches[Math.max(0, activeIndex)]
      if (option) choose(option)
    }
  }

  return (
    <div className="parent-picker" onBlur={(event) => {
      if (!event.currentTarget.contains(event.relatedTarget)) setMenu(null)
    }}>
      <input type="hidden" name={name} value={selection} />
      <div className="picker-input">
        <Icon name={active ? 'search-blue' : icon} />
        <input
          id={id} ref={inputRef} role="combobox" type="text" autoComplete="off"
          className="text-input" value={active ? menu.query : optionLabel(selected)}
          onClick={open} onKeyDown={onKeyDown}
          onChange={(event) => setMenu({ query: event.target.value, index: 0 })}
          placeholder={active ? 'Tìm ' + groupLabel + '…' : placeholder}
          disabled={disabled}
          aria-expanded={active}
          aria-controls={active ? listId : undefined}
          aria-activedescendant={active && matches[activeIndex] ? listId + '-' + activeIndex : undefined}
          aria-autocomplete="list" aria-required={required} aria-invalid={invalid || undefined}
          aria-describedby={describedBy}
        />
        <button className="icon-button picker-toggle" type="button"
          aria-label={(active ? 'Đóng' : 'Mở') + ' danh sách ' + groupLabel}
          aria-expanded={active} aria-controls={active ? listId : undefined}
          disabled={disabled} tabIndex={-1} onClick={() => {
            inputRef.current.focus()
            if (active) setMenu(null)
            else open()
          }}>
          <Icon name="down" />
        </button>
      </div>
      {active && (
        <div className="picker-menu">
          <div id={listId} role="listbox" aria-label={'Danh sách ' + groupLabel}>
            {matches.map((option, index) => (
              <div id={listId + '-' + index} key={option.id} role="option"
                aria-selected={String(option.id) === selection}
                className={activeIndex === index ? 'picker-option is-highlighted' : 'picker-option'}
                onMouseDown={(event) => event.preventDefault()} onClick={() => choose(option)}>
                <span><strong><MatchText query={query}>{option.label}</MatchText></strong>{option.context && <small> — <MatchText query={query}>{option.context}</MatchText></small>}</span>
                {String(option.id) === selection && <Icon name="selected" />}
              </div>
            ))}
          </div>
          {!matches.length && <p className="no-options" role="status">Không tìm thấy {groupLabel} phù hợp.</p>}
        </div>
      )}
    </div>
  )
}
