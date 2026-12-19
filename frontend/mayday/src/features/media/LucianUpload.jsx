// Lucian UX/UI Prompt #032 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#032
import { useRef, useState } from 'react'
import './lucian-upload.css'

export function LucianUpload({ busy, error, onSelect }) {
  const input = useRef(null)
  const [over, setOver] = useState(false)
  const [file, setFile] = useState(null)
  return <div className={'ux u032' + (over ? ' is-over' : '')}>
    <button className="u032-zone" type="button" disabled={busy} onClick={() => input.current.click()}
      onDragOver={(event) => { event.preventDefault(); setOver(true) }}
      onDragLeave={() => setOver(false)}
      onDrop={(event) => {
        event.preventDefault()
        setOver(false)
        if (busy || !event.dataTransfer.files.length) return
        const transfer = new DataTransfer()
        transfer.items.add(event.dataTransfer.files[0])
        input.current.files = transfer.files
        setFile(transfer.files[0])
        onSelect?.()
      }}>
      <svg className="u032-dash" aria-hidden="true"><rect width="100%" height="100%" rx="25" /></svg>
      <span className="u032-orb" aria-hidden="true"><svg viewBox="0 0 28 28"><path d="M8.5 20.5H7a5 5 0 0 1-.6-10 7 7 0 0 1 13.4-1.6A5.5 5.5 0 0 1 21 20.5h-1.5M14 13v10M10.5 16.5L14 13l3.5 3.5" /></svg></span>
      <b>Kéo ảnh vào đây hoặc <em>chọn ảnh</em></b>
      <small>Tệp ảnh · tối đa 10 MB</small>
    </button>
    <input ref={input} className="u032-file" name="file" type="file" accept="image/*"
      aria-label="Tệp ảnh" tabIndex={-1} onChange={(event) => { setFile(event.target.files[0] ?? null); onSelect?.() }} />
    {file && <ul className="u032-list" aria-live="polite"><li className="u032-row">
      <span className="u032-ic" aria-hidden="true">ẢNH</span>
      <span className="u032-meta"><b>{file.name}</b><small>{(file.size / 1024 / 1024).toFixed(2)} MB · {busy ? 'Đang tải lên…' : error ? 'Tải lên chưa thành công' : 'Sẵn sàng tải lên'}</small></span>
      {busy && <span className="u032-spin" aria-label="Đang tải" />}
    </li></ul>}
  </div>
}
