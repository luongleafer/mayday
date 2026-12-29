import { RequiredMark } from '../../shared/ui/RequiredMark.jsx'
import { NumberInput } from '../../shared/ui/NumberInput.jsx'
import { useEffect, useRef, useState } from 'react'
import { RouteLink } from '../../app/RouteLink.jsx'
import { medicalRecordsApi, medicalRecordErrorMessage } from './api/medicalRecords.js'
import { canEditAnswers, formatRecordCode, isPatientOnly, groupAnswersByVersionPrefix } from './model/medicalRecords.js'
import { readAnswerForm, formatAnswer, answerPayload, hasAnswer, hasDraftChanges, answerSaveError } from './model/answerForm.js'

export function MedicalRecordAnswersView({ session, recordId, scope, onExpired, api = medicalRecordsApi }) {
  const patient = scope === 'patient' || isPatientOnly(session)
  const detailPath = `${patient ? '/my-medical-record/' : '/medical-records/'}${recordId}`
  const [state, setState] = useState({ status: 'loading' })
  const [values, setValues] = useState({})
  const [initial, setInitial] = useState({})
  const [version, setVersion] = useState(0)
  const [saving, setSaving] = useState(false)
  const [message, setMessage] = useState(null)
  const lock = useRef(false)
  const dirty = state.form ? hasDraftChanges(state.form, values, initial) : false
  useEffect(() => {
    const controller = new AbortController()
    const options = { accessToken: session.accessToken, signal: controller.signal }
    Promise.all([api.detail(recordId, options), api.getAnswers(recordId, options)]).then(async ([record, recordAnswers]) => {
      const sessionId = patient ? null : recordAnswers?.session_id
      const sessionAnswers = sessionId ? await api.getSessionAnswers(sessionId, options) : null
      if (controller.signal.aborted) return
      const raw = sessionAnswers ? { ...sessionAnswers, pre_visit_form: recordAnswers.pre_visit_form ?? sessionAnswers.pre_visit_form } : recordAnswers
      const form = readAnswerForm(raw)
      const draft = Object.fromEntries(form.rows.map(row => [row.key, row.value]))
      setValues(draft); setInitial(draft); setState({ status: 'success', record, form, sessionId })
    }).catch(error => {
      if (controller.signal.aborted) return
      if (error.status === 401) onExpired?.(session.accessToken)
      else setState({ status: 'error', error })
    })
    return () => controller.abort()
  }, [recordId, session.accessToken, onExpired, api, version, patient])
  useEffect(() => {
    if (!dirty) return
    const unload = event => { event.preventDefault(); event.returnValue = '' }
    const click = event => {
      if (event.defaultPrevented || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return
      if (event.target.closest('a[href]') && !window.confirm('Bạn có thay đổi chưa lưu. Rời trang và bỏ thay đổi?')) { event.preventDefault(); event.stopPropagation() }
    }
    window.addEventListener('beforeunload', unload); document.addEventListener('click', click, true)
    return () => { window.removeEventListener('beforeunload', unload); document.removeEventListener('click', click, true) }
  }, [dirty])
  function reload() {
    if (dirty && !window.confirm('Tải lại sẽ bỏ thay đổi chưa lưu. Bạn có muốn tiếp tục?')) return
    setState({ status: 'loading' }); setVersion(v => v + 1)
  }
  const editable = state.status === 'success' && state.form.editable && canEditAnswers(session, state.record.status) && (patient || Boolean(state.sessionId))
  const groups = state.form ? state.form.rows.some(row => /^\d+\.\d+\./.test(String(row.question_id))) ? groupAnswersByVersionPrefix(state.form.rows) : [{ key: 'form', title: null, items: state.form.rows }] : []
  async function save(event) {
    event.preventDefault()
    if (lock.current || !editable) return
    setMessage(null)
    try {
      const payload = answerPayload(state.form, values, initial)
      if (!payload.answers.length) return
      lock.current = true; setSaving(true)
      if (patient) await api.updateAnswers(recordId, payload, { accessToken: session.accessToken })
      else await api.updateSessionAnswers(state.sessionId, payload, { accessToken: session.accessToken })
      setInitial({ ...values }); setMessage({ ok: true, text: 'Đã lưu câu trả lời.' }); setVersion(v => v + 1)
    } catch (error) {
      if (error.status === 401) onExpired?.(session.accessToken)
      else {
        setMessage({ ok: false, text: error.code || error.status ? answerSaveError(error, state.form) : error.message })
        if ([403, 409].includes(error.status)) setState(current => ({ ...current, form: { ...current.form, editable: false } }))
      }
    } finally { lock.current = false; setSaving(false) }
  }
  const update = (row, value) => { setMessage(null); setValues(current => ({ ...current, [row.key]: value })) }
  function field(row) {
    const value = values[row.key]
    if (!editable || (Array.isArray(row.value) && row.type_question === 'text')) return <p className="mr-answer-box">{formatAnswer(row, value)}</p>
    if (['radio', 'checkbox', 'yesno'].includes(row.type_question)) {
      const options = row.type_question === 'yesno' ? [{ option_value: true, option_text: 'Có' }, { option_value: false, option_text: 'Không' }] : row.options
      return <div className="mr-option-grid">{options.map(option => {
        const checked = row.type_question === 'checkbox' ? (value || []).includes(option.option_value) : value !== null && value !== undefined && String(value) === String(option.option_value)
        return <label key={String(option.option_value)} className={'mr-option-pill' + (checked ? ' is-selected' : '')}><input type={row.type_question === 'checkbox' ? 'checkbox' : 'radio'} name={`answer-${row.key}`} checked={checked} disabled={saving} onChange={() => update(row, row.type_question === 'checkbox' ? checked ? value.filter(item => item !== option.option_value) : [...(value || []), option.option_value] : option.option_value)} />{option.option_text}</label>
      })}</div>
    }
    return <NumberInput className="text-input" aria-label={row.question_text} type={['number', 'date'].includes(row.type_question) ? row.type_question : 'text'} step={row.type_question === 'number' ? 'any' : undefined} disabled={saving} value={value ?? ''} onChange={event => update(row, event.target.value)} />
  }
  return <div className="mr-page">
    <nav className="breadcrumb" aria-label="Đường dẫn"><RouteLink to={detailPath}>{formatRecordCode(recordId)}</RouteLink><span>›</span><strong>Phiếu trả lời</strong></nav>
    <header className="mr-heading"><div><h1>{patient ? 'Phiếu tự khai trước khám' : 'Phiếu trả lời'}</h1><p>{patient ? 'Điền thông tin của bạn theo câu hỏi trên phiếu.' : 'Câu trả lời của phiên khám mới nhất và phiếu tự khai của bệnh nhân.'}</p></div><RouteLink className="button button-secondary" to={detailPath}>Về bệnh án</RouteLink></header>
    {state.status === 'loading' && <section className="mr-card" role="status">Đang tải phiếu trả lời…</section>}
    {state.status === 'error' && <section className="mr-card" role="alert"><h2>Chưa mở được phiếu trả lời</h2><p>{state.error.status === 403 ? 'Bạn không có quyền xem phiếu này.' : state.error.status === 404 || String(state.error.code) === '9992' ? 'Phiếu hoặc mẫu phiếu chưa khả dụng. Vui lòng liên hệ nhân viên phụ trách.' : medicalRecordErrorMessage(state.error)}</p><button type="button" className="button button-secondary" onClick={reload}>Thử lại</button></section>}
    {message && <div className={`mr-banner mr-banner-${message.ok ? 'success' : 'error'}`} role={message.ok ? 'status' : 'alert'}>{message.text}{!message.ok && <button type="button" className="button button-secondary" onClick={reload}>Tải lại phiếu</button>}</div>}
    {state.status === 'success' && <>
      <div className="mr-banner mr-banner-info" role="status">{editable ? `Có thể chỉnh sửa · ${state.form.rows.filter(row => hasAnswer(values[row.key])).length}/${state.form.rows.length} câu đã trả lời${dirty ? ' · Có thay đổi chưa lưu' : ''}` : 'Chỉ đọc — phiếu hoặc bệnh án hiện không cho phép chỉnh sửa.'}</div>
      {state.form.preVisit && <section className="mr-card"><h2>Phiếu tự khai của bệnh nhân</h2><p className="mr-muted">Thông tin tham khảo, chỉ đọc tại màn hình này.</p><dl>{state.form.preVisit.rows.map(row => <div key={row.key}><dt>{row.question_text}</dt><dd className="visit-summary">{formatAnswer(row)}</dd></div>)}</dl></section>}
      <form onSubmit={save}><section className="mr-card mr-answers-list">
        {!state.form.rows.length && <p>Phiếu chưa có câu hỏi khả dụng.</p>}
        {groups.map((group, index) => group.title ? <details key={group.key} className="mr-answer-group" open={index === 0}><summary>{group.title} · {group.items.length} mục</summary>{group.items.map(row => <fieldset key={row.key} className="mr-question-block"><legend>{row.question_text}{row.is_required && <RequiredMark />}</legend>{field(row)}</fieldset>)}</details> : group.items.map((row, rowIndex) => <fieldset key={row.key} className="mr-question-block"><legend>{rowIndex + 1}. {row.question_text}{row.is_required && <RequiredMark />}</legend>{field(row)}</fieldset>))}
      </section><div className="mr-form-actions">{editable && <button className="button button-primary" disabled={saving || !dirty}>{saving ? 'Đang lưu…' : 'Lưu câu trả lời'}</button>}</div></form>
    </>}
  </div>
}
