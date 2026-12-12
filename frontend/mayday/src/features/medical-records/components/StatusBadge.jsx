import { getStatusMeta } from '../model/medicalRecords.js'

export function StatusBadge({ status, variant = 'default' }) {
  const meta = getStatusMeta(status)
  const text = variant === 'list' ? meta.listLabel : meta.label
  return (
    <span className={`mr-status-badge mr-status-${meta.tone}`}>
      {text}
    </span>
  )
}
