export function MedicalSessionPicker({ sessions, value, onChange, hasSessionList, recordDetail }) {
  const prompt = !recordDetail ? 'Chờ thông tin bệnh án'
    : !hasSessionList ? 'Chưa tải được danh sách phiên khám'
      : sessions.length ? '-- Chọn phiên khám --' : 'Không có phiên khám hợp lệ'
  return (
    <label className="rxlab-field">
      <span className="rxlab-field-label">Phiên khám</span>
      <select className="rxlab-input-sm" value={value} disabled={!sessions.length}
        onChange={event => onChange(event.target.value)}>
        <option value="">{prompt}</option>
        {sessions.map(item => (
          <option key={item.medical_session_id} value={item.medical_session_id}>
            Phiên #{item.medical_session_id}
            {item.visit_number != null ? ` · Lần ${item.visit_number}` : ''}
            {item.visit_date ? ` · ${item.visit_date}` : ''}
            {item.doctor_name ? ` · ${item.doctor_name}` : ''}
          </option>
        ))}
      </select>
    </label>
  )
}
