import { RequiredMark } from '../../../shared/ui/RequiredMark.jsx'
import { useId, useRef, useState } from 'react'
import { RouteLink } from '../../../app/RouteLink.jsx'
import { Icon } from '../../../shared/ui/Icon.jsx'
import { Modal } from '../../../shared/ui/Modal.jsx'
import { useFacilityRequest } from '../hooks/useFacilityRequest.js'
import { changedValues, formFailure, formValues, maxLength, validateForm } from '../model/forms.js'
import { displayDate, parentOptions } from '../model/rows.js'
import { facilitySections } from '../model/sections.js'
import { Notice } from './Notice.jsx'
import { ParentPicker } from './ParentPicker.jsx'
import { RequestPanel } from './RequestPanel.jsx'

const nameExamples = {
  branches: 'Ví dụ: Chi nhánh Trung tâm',
  departments: 'Ví dụ: Khoa Da liễu, Khoa Nhi…',
  rooms: 'Ví dụ: Phòng khám 101',
}

function Field({ id, label, required, optional, helper, error, children }) {
  const messageId = id + '-message'
  return (
    <div className="field">
      <label htmlFor={id}>
        {label}{required && <RequiredMark />}
        {optional && <small className="label-optional">({optional})</small>}
      </label>
      {children({ id, 'aria-invalid': error ? true : undefined, 'aria-describedby': helper || error ? messageId : undefined })}
      {error
        ? <p className="field-error" id={messageId} role="alert"><Icon name="room-blocked-alert" />{error}</p>
        : helper && <p className="field-hint" id={messageId}>{helper}</p>}
    </div>
  )
}

function EditorFields({ fieldIds, section, mode, record, catalog, fields, clearField, onParentChange }) {
  const isBranch = section.id === 'branches'
  const isDepartment = section.id === 'departments'
  const isRoom = section.id === 'rooms'
  const creating = mode === 'create'
  const unassigned = isRoom && !creating && record?.department_id == null
  const requiredParent = isDepartment || (isRoom && (creating || mode === 'assign'))
  const actualOptions = parentOptions(section.id, catalog)
  const noParents = !isBranch && actualOptions.length === 0
  const group = isDepartment ? 'chi nhánh' : 'khoa'
  const options = unassigned && !requiredParent && !noParents
    ? [{ id: '', label: 'Chưa được gán khoa' }, ...actualOptions]
    : actualOptions
  const parentField = isDepartment ? 'branchId' : 'departmentId'

  return (
    <>
      {noParents ? (
        <Notice tone="warning" title={'Chưa có ' + group + ' để chọn'}>
          {requiredParent ? 'Hãy thêm ' + group + ' trước khi lưu.' : 'Bạn vẫn có thể lưu tên và mô tả của phòng.'}
        </Notice>
      ) : isDepartment ? (
        <Notice>Khoa phải thuộc một chi nhánh. Chọn chi nhánh trực thuộc ở bên dưới.</Notice>
      ) : isRoom && creating ? (
        <Notice tone="warning">Phòng mới phải thuộc một khoa. Nếu khoa bị xóa, phòng vẫn được giữ lại và chưa được gán khoa.</Notice>
      ) : unassigned && mode === 'assign' ? (
        <Notice tone="warning" title="Phòng chưa được gán khoa">Chọn khoa để liên kết lại phòng.</Notice>
      ) : null}

      <Field id={fieldIds.name} label={'Tên ' + section.label.toLowerCase()} required error={fields.name}
        helper={isDepartment ? 'Tên khoa phải duy nhất trong cùng chi nhánh.' : isRoom && !creating ? 'Nhập tên phòng hoặc số phòng khám cụ thể.' : null}>
        {(input) => isRoom && !creating ? (
          <div className="decorated-input leading">
            <Icon name="room-name-input" />
            <input {...input} className="text-input" name="name" maxLength={maxLength.name} required defaultValue={record?.name}
              onChange={() => clearField('name')} placeholder={nameExamples[section.id]} data-initial-focus />
          </div>
        ) : (
          <input {...input} className="text-input" name="name" maxLength={maxLength.name} required defaultValue={record?.name}
            onChange={() => clearField('name')} placeholder={nameExamples[section.id]} data-initial-focus />
        )}
      </Field>

      {isBranch ? (
        <>
          <Field id={fieldIds.address} label="Địa chỉ" required error={fields.address}>
            {(input) => (
              <textarea {...input} className="text-input address-input" name="address" rows="3" defaultValue={record?.address}
                maxLength={maxLength.address} onChange={() => clearField('address')} placeholder="Nhập địa chỉ chi nhánh" required />
            )}
          </Field>
          <Field id={fieldIds.phone} label="Số điện thoại (không bắt buộc)" error={fields.phone}>
            {(input) => (
              <div className="decorated-input">
                <input {...input} className="text-input" type="tel" name="phone" defaultValue={record?.phone}
                  onChange={() => clearField('phone')} maxLength={maxLength.phone} placeholder="Ví dụ: 090 123 4567" />
                <Icon name="phone-input" />
              </div>
            )}
          </Field>
        </>
      ) : (
        <>
          <Field id={fieldIds[parentField]} label={isDepartment ? 'Chi nhánh' : 'Khoa trực thuộc'} required={requiredParent}
            optional={isRoom && !requiredParent ? 'Tùy chọn' : undefined}
            helper={isDepartment ? 'Mỗi khoa trực thuộc một chi nhánh.' : unassigned
              ? 'Chọn khoa để liên kết phòng.'
              : 'Phòng kế thừa chi nhánh từ khoa phụ trách.'} error={fields[parentField]}>
            {(input) => (
              <ParentPicker
                id={input.id} name={parentField} options={options} groupLabel={group}
                icon={isDepartment ? 'branch-row' : 'department-input'} initialValue={record?.[isDepartment ? 'branch_id' : 'department_id']}
                placeholder={noParents ? 'Chưa có ' + group + ' để chọn' : unassigned ? 'Chưa được gán khoa' : 'Chọn ' + group + ' trực thuộc…'}
                required={requiredParent} invalid={input['aria-invalid']} describedBy={input['aria-describedby']}
                disabled={noParents} onChange={() => {
                  clearField(parentField)
                  onParentChange()
                }}
              />
            )}
          </Field>
          {noParents && (
            <div className="parent-empty">
              <RouteLink to={facilitySections[isDepartment ? 0 : 1].path}>Chuyển đến mục {isDepartment ? 'Chi nhánh' : 'Khoa'}</RouteLink>
            </div>
          )}
          <details className="optional-description" open={Boolean(record?.description || fields.description)}>
            <summary>Mô tả <small>(Tùy chọn)</small></summary>
            <Field id={fieldIds.description} label={isDepartment ? 'Mô tả chức năng và nhiệm vụ' : 'Mô tả phòng'} error={fields.description}>
              {(input) => (
                <textarea {...input} className="text-input" name="description" rows="2" defaultValue={record?.description}
                  onChange={() => clearField('description')} maxLength={maxLength.description} />
              )}
            </Field>
          </details>
          {mode === 'edit' && isDepartment && (
            <dl className="record-summary">
              <div><dt>ID hệ thống</dt><dd>{record.id}</dd></div>
              {record.created_at && <div><dt>Thời gian tạo</dt><dd>{displayDate(record.created_at)}</dd></div>}
              {record.updated_at && <div><dt>Cập nhật lần cuối</dt><dd>{displayDate(record.updated_at)}</dd></div>}
            </dl>
          )}
        </>
      )}
    </>
  )
}

const idle = { busy: false, fields: {}, error: '' }

export function RecordEditor({ action, section, catalog, catalogRequest, accessToken, onExpired, onRetry, onDismiss, onSaved }) {
  const formId = useId()
  const fields = Object.fromEntries(['name', 'address', 'phone', 'branchId', 'departmentId', 'description'].map((name) => [name, formId + '-' + name]))
  const { mode } = action
  const edit = mode !== 'create'
  const isBranch = section.id === 'branches'
  const isDepartment = section.id === 'departments'
  const [detailVersion, setDetailVersion] = useState(0)
  const needDetail = edit && !action.hasDetail
  const detailRequest = useFacilityRequest(needDetail ? section.api.detail : null, {
    id: action.record?.id, accessToken, version: detailVersion, onExpired,
  })
  const record = needDetail ? detailRequest.data : action.record
  const neededRequest = needDetail && detailRequest.status !== 'success' ? detailRequest
    : !isBranch && catalogRequest.status !== 'success' ? catalogRequest : null
  const [submission, setSubmission] = useState(idle)
  const [dirty, setDirty] = useState(false)
  const formRef = useRef(null)
  const inFlight = useRef(false)
  const isUnchangedEdit = edit && !dirty

  function checkDirty(formEl) {
    if (!edit || !record || !formEl) return
    const values = formValues(new FormData(formEl), section.id)
    setDirty(Object.keys(changedValues(values, record)).length > 0)
  }
  const needsParent = isDepartment || (!isBranch && (!edit || mode === 'assign'))
  const missingParents = needsParent && parentOptions(section.id, catalog).length === 0
  const label = section.label.toLowerCase()
  const title = edit ? 'Chỉnh sửa ' + label : 'Thêm ' + label + (section.id === 'rooms' ? ' mới' : '')
  const subtitle = isBranch ? undefined : isDepartment
    ? (edit ? 'Cập nhật thông tin khoa và chi nhánh trực thuộc' : 'Nhập thông tin khoa và liên kết với chi nhánh trực thuộc')
    : (edit ? 'Cập nhật thiết lập và liên kết danh mục' : 'Tạo phòng khám hoặc phòng chức năng thuộc một khoa.')

  function clearField(key) {
    setSubmission((previous) => {
      if (!previous.fields[key] && !previous.error) return previous
      return { ...previous, error: '', fields: { ...previous.fields, [key]: undefined } }
    })
  }

  function focusError(errors) {
    const first = Object.keys(errors)[0]
    if (first) document.getElementById(fields[first])?.focus()
  }

  async function submit(event) {
    event.preventDefault()
    if (inFlight.current || missingParents || neededRequest) return
    const values = formValues(new FormData(event.currentTarget), section.id)
    const errors = validateForm(section.id, values, needsParent)
    if (Object.keys(errors).length) {
      setSubmission({ ...idle, fields: errors })
      focusError(errors)
      return
    }

    const body = edit ? changedValues(values, record) : values
    if (!Object.keys(body).length) {
      onDismiss()
      return
    }
    inFlight.current = true
    setSubmission({ ...idle, busy: true })
    try {
      if (edit) await section.api.update(record.id, body, { accessToken })
      else await section.api.create(body, { accessToken })
      onSaved(edit ? 'Đã lưu thay đổi.' : 'Đã thêm ' + label + '.')
    } catch (error) {
      if (error.status === 401) onExpired(accessToken)
      else {
        const failure = formFailure(error, section.id, values, needsParent)
        setSubmission({ ...idle, ...failure })
        if (failure.fields) requestAnimationFrame(() => focusError(failure.fields))
      }
    } finally {
      inFlight.current = false
    }
  }

  return (
    <Modal title={title} subtitle={subtitle} className={'editor-dialog editor-' + section.id}
      icon={isDepartment ? (edit ? 'edit-department-panel' : 'department-add') : edit && !isBranch ? 'edit-panel' : undefined}
      closeIcon={isBranch ? 'close-dark' : 'close'} busy={submission.busy} onDismiss={onDismiss}
      footer={(close, closing) => (
        <>
          <button className="button button-quiet" type="button" onClick={close} disabled={submission.busy || closing}>Hủy</button>
          <button className={"button " + (isUnchangedEdit ? "button-secondary" : "button-primary") + (submission.busy ? " facility-action-busy" : "")} type="submit" form={formId} aria-busy={submission.busy}
            disabled={Boolean(neededRequest || missingParents || submission.busy || closing || isUnchangedEdit)}>
            {!isBranch && !submission.busy && !isUnchangedEdit && <Icon name={edit ? 'save' : isDepartment ? 'check-white' : 'room-add'} />}
            {submission.busy ? 'Đang lưu…' : edit ? 'Lưu thay đổi' : 'Thêm ' + label}
          </button>
        </>
      )}>
      {neededRequest ? (
        <RequestPanel request={neededRequest} onRetry={neededRequest === detailRequest
          ? () => setDetailVersion((version) => version + 1) : onRetry} />
      ) : (
        <form ref={formRef} id={formId} onSubmit={submit} onInput={(e) => checkDirty(e.currentTarget)} onChange={(e) => checkDirty(e.currentTarget)} noValidate>
          <fieldset className="editor-fields" disabled={submission.busy}>
            {submission.error && <p className="notice notice-error" role="alert">{submission.error}</p>}
            <EditorFields fieldIds={fields} section={section} mode={mode} record={record} catalog={catalog}
              fields={submission.fields} clearField={clearField} onParentChange={() => {
                requestAnimationFrame(() => checkDirty(formRef.current))
              }} />
          </fieldset>
        </form>
      )}
    </Modal>
  )
}
