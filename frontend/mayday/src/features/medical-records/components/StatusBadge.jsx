import { getStatusMeta } from '../model/medicalRecords.js'
import { EntityStatus } from '../../../shared/ui/EntityStatus.jsx'

export function StatusBadge({ status, variant = 'default' }) {
  const meta = getStatusMeta(status)
  const text = variant === 'list' ? meta.listLabel : meta.label
  const tone = { pending: 'warning', 'in-progress': 'info', completed: 'success', cancelled: 'danger' }[meta.tone] ?? 'neutral'
  return <EntityStatus tone={tone}>{text}</EntityStatus>
}
