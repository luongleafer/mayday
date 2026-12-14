import { Modal } from '../../../shared/ui/Modal.jsx'
import { formatRecordCode } from '../model/medicalRecords.js'

export function DeleteRecordModal({ recordId, patientName, busy, onConfirm, onDismiss }) {
  const code = formatRecordCode(recordId)
  return (
    <Modal
      title={`Xóa bệnh án «${code}»?`}
      compact
      danger
      busy={busy}
      onDismiss={onDismiss}
      footer={(close) => (
        <>
          <button className="button button-secondary" type="button" onClick={close} disabled={busy}>
            Hủy
          </button>
          <button
            className="button button-danger"
            type="button"
            data-initial-focus
            disabled={busy}
            onClick={onConfirm}
          >
            {busy ? 'Đang xóa…' : 'Xóa bệnh án'}
          </button>
        </>
      )}
    >
      <p className="mr-modal-copy">
        Các câu trả lời trong phiếu sẽ bị xóa cùng bệnh án. Tệp đính kèm vẫn được giữ lại và không còn gắn với hồ sơ này.
      </p>
      <div className="mr-modal-info-box">
        <strong>Mã bệnh án: {code}</strong>
        <span>Bệnh nhân: {patientName}</span>
      </div>
    </Modal>
  )
}
