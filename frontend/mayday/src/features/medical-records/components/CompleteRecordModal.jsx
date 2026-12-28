import { Modal } from '../../../shared/ui/Modal.jsx'
import { formatRecordCode } from '../model/medicalRecords.js'

export function CompleteRecordModal({ recordId, patientName, busy, onConfirm, onDismiss }) {
  const code = formatRecordCode(recordId)
  return (
    <Modal
      title={`Chốt bệnh án ${code}?`}
      compact
      busy={busy}
      onDismiss={onDismiss}
      footer={(close) => (
        <>
          <button className="button button-secondary" type="button" onClick={close} disabled={busy}>
            Hủy
          </button>
          <button
            className="button button-primary"
            type="button"
            data-initial-focus
            disabled={busy}
            onClick={onConfirm}
          >
            {busy ? 'Đang chốt…' : 'Xác nhận chốt'}
          </button>
        </>
      )}
    >
      <p className="mr-modal-copy">
        Chỉ dẫn đang nhập sẽ được lưu. Bệnh án chuyển sang Đã chốt và phiếu trả lời không thể chỉnh sửa.
      </p>
      <div className="mr-modal-info-box">
        <strong>Mã bệnh án: {code}</strong>
        <span>Bệnh nhân: {patientName}</span>
      </div>
    </Modal>
  )
}
