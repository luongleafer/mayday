import { formatDateTime, formatRecordCode } from '../model/medicalRecords.js'
import { StatusBadge } from './StatusBadge.jsx'
import { EntityStatus } from '../../../shared/ui/EntityStatus.jsx'

export function RecordHeaderCard({ record, summary }) {
  const patientName = summary?.patient_name
    || record?.patient_name
    || (record?.patient_id ? `Bệnh nhân #${record.patient_id}` : 'Bệnh nhân')

  const recordCode = formatRecordCode(record?.medical_record_id ?? summary?.medical_record_id)
  const createdAt = formatDateTime(record?.created_at ?? summary?.created_at)
  const createdBy = record?.created_by_name
    || summary?.created_by_name
    || (record?.created_by ? `Người dùng #${record.created_by}` : 'Chưa ghi nhận')
  const doctorId = record?.assigned_doctor_id ?? summary?.assigned_doctor_id
  const doctorName = record?.assigned_doctor_name ?? summary?.assigned_doctor_name
  const hasAssignmentData = record && Object.hasOwn(record, 'assigned_doctor_id') || summary && Object.hasOwn(summary, 'assigned_doctor_id')
  const assignedDoctor = doctorName || (doctorId ? `Bác sĩ #${doctorId}` : '')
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
          <dd>{createdAt === '—' ? 'Chưa ghi nhận' : createdAt}</dd>
        </div>
        <div>
          <dt>Người tạo</dt>
          <dd>{createdBy}</dd>
        </div>
        <div>
          <dt>Bác sĩ phụ trách</dt>
          <dd>{assignedDoctor || <EntityStatus tone={hasAssignmentData ? 'warning' : 'neutral'}>
            {hasAssignmentData ? 'Chưa phân công' : 'Chưa có thông tin'}
          </EntityStatus>}</dd>
        </div>
        {record?.updated_at && <div><dt>Cập nhật gần nhất</dt><dd>{formatDateTime(record.updated_at)}</dd></div>}
      </dl>
    </section>
  )
}
