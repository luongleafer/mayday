import { formatDateTime, formatRecordCode } from '../model/medicalRecords.js'
import { StatusBadge } from './StatusBadge.jsx'

export function RecordHeaderCard({ record, summary }) {
  const patientName = summary?.patient_name
    || record?.patient_name
    || (record?.patient_id ? `Bệnh nhân #${record.patient_id}` : 'Bệnh nhân')

  const recordCode = formatRecordCode(record?.medical_record_id ?? summary?.medical_record_id)
  const createdAt = formatDateTime(record?.created_at ?? summary?.created_at)
  const createdBy = record?.created_by_name
    || (record?.created_by ? `Người dùng #${record.created_by}` : '—')
  const assignedDoctor = record?.assigned_doctor_name
    || (record?.assigned_doctor_id ? `Bác sĩ #${record.assigned_doctor_id}` : 'Chưa có bác sĩ phụ trách')
  const status = record?.status ?? summary?.status

  return (
    <section className="mr-card mr-summary-card" aria-label="Thông tin hồ sơ bệnh án">
      <div className="mr-summary-top">
        <h2>{patientName}</h2>
        <StatusBadge status={status} />
      </div>
      <dl className="mr-meta-grid">
        <div>
          <dt>Mã bệnh án</dt>
          <dd className="mr-meta-strong">{recordCode}</dd>
        </div>
        <div>
          <dt>Ngày tạo</dt>
          <dd>{createdAt}</dd>
        </div>
        <div>
          <dt>Người tạo</dt>
          <dd>{createdBy}</dd>
        </div>
        <div>
          <dt>Bác sĩ phụ trách</dt>
          <dd>{assignedDoctor}</dd>
        </div>
      </dl>
    </section>
  )
}
