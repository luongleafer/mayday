import { useState } from 'react'
import { EntityStatus } from './EntityStatus.jsx'
import './status-image.css'

export function StatusImage({ src, alt, loading = 'lazy', className = '' }) {
  const [result, setResult] = useState({ src, phase: 'loading' })
  const phase = result.src === src ? result.phase : 'loading'
  return <span className={'status-image ' + className}>
    {src && <img src={src} alt={alt} loading={loading} hidden={phase === 'error'}
      onLoad={() => setResult({ src, phase: 'ready' })}
      onError={() => setResult({ src, phase: 'error' })} />}
    {(!src || phase !== 'ready') && <span className="status-image-feedback" role="status">
      <EntityStatus tone={src && phase === 'loading' ? 'info' : 'warning'}>
        {!src ? 'Chưa có đường dẫn ảnh' : phase === 'error' ? 'Không tải được ảnh' : 'Đang tải ảnh'}
      </EntityStatus>
    </span>}
  </span>
}
