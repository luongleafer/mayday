import { RequiredMark } from '../../../shared/ui/RequiredMark.jsx'
import { NumberInput } from '../../../shared/ui/NumberInput.jsx'
export function ClassificationQuestion({ question: q, value, onChange, disabled, invalid }) {
  const type = q.type_question
  const options = type === 'yesno' ? [{ option_value: true, option_text: 'Có' }, { option_value: false, option_text: 'Không' }] : q.options || []
  const id = 'classification-' + q.question_id
  return <fieldset className="mr-question-block" disabled={disabled}>
    <legend>{q.question_text}{q.is_required ? ' *' : ''}</legend>
    <legend>{q.question_text}{q.is_required && <RequiredMark />}</legend>
    {['radio', 'checkbox', 'yesno'].includes(type) ? <div className="mr-option-grid">{options.map(option => {
      const checked = type === 'checkbox' ? (value || []).includes(option.option_value) : value !== undefined && String(value) === String(option.option_value)
      return <label key={String(option.option_value)} className={'mr-option-pill' + (checked ? ' is-selected' : '')}>
        <input type={type === 'checkbox' ? 'checkbox' : 'radio'} name={id} checked={checked} onChange={() => onChange(type === 'checkbox' ? checked ? value.filter(v => v !== option.option_value) : [...(value || []), option.option_value] : option.option_value)} />
        <span>{option.option_text}</span>
      </label>
    })}</div> : <label htmlFor={id}>
      {q.unit && <span>Đơn vị: {q.unit} </span>}
      <input id={id} className="text-input" type={['number', 'date'].includes(type) ? type : 'text'} step={type === 'number' ? 'any' : undefined} min={q.min_value ?? undefined} max={q.max_value ?? undefined} required={q.is_required} aria-invalid={invalid || undefined} value={value ?? ''} onChange={e => onChange(e.target.value)} />
      <NumberInput id={id} className="text-input" type={['number', 'date'].includes(type) ? type : 'text'} step={type === 'number' ? 'any' : undefined} min={q.min_value ?? undefined} max={q.max_value ?? undefined} required={q.is_required} aria-invalid={invalid || undefined} value={value ?? ''} onChange={e => onChange(e.target.value)} />
      {type === 'number' && (q.min_value != null || q.max_value != null) && <small>Giới hạn: {q.min_value ?? 'không giới hạn'} – {q.max_value ?? 'không giới hạn'}</small>}
    </label>}
    {invalid && <p className="field-error">Vui lòng trả lời câu hỏi này.</p>}
  </fieldset>
}
