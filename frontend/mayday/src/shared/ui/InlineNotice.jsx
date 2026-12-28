// Lucian UX/UI Prompt #072 · MIT License (c) 2026 Seokwoooo · https://lucianlabs.dev/uxui-prompt/#072
import { useId, useState } from 'react'
import './inline-notice.css'

const paths = {
  error: 'M8 4.5v4M8 11.2h.01',
  warning: 'M8 2.5l6 10.5H2zM8 7v2.5M8 11.3h.01',
  info: 'M8 7.5v4M8 4.8h.01',
  success: 'M4 8.4l2.6 2.6L12 5.5',
}

export function InlineNotice({ title, children, tone = 'info', details, onDismiss }) {
  const [expanded, setExpanded] = useState(false)
  const detailsId = useId()
  return <div className="ux u072" data-tone={tone}>
    <div className="u072-it"><div>
      <div className="u072-a" role={tone === 'error' ? 'alert' : 'status'}>
        <span className="u072-ic" aria-hidden="true"><svg viewBox="0 0 16 16"><path d={paths[tone] ?? paths.info} /></svg></span>
        <div className="u072-tx">
          <b>{title}</b>{children && <p>{children}</p>}
          {details && <>
            <button className="u072-more" type="button" aria-expanded={expanded} aria-controls={detailsId} onClick={() => setExpanded(!expanded)}>
              {expanded ? 'Thu gọn' : 'Xem chi tiết'}<svg viewBox="0 0 12 12" aria-hidden="true"><path d="M3 4.5l3 3 3-3" /></svg>
            </button>
            <div id={detailsId} className={'u072-log' + (expanded ? ' on' : '')} inert={!expanded} aria-hidden={!expanded}><div><p>{details}</p></div></div>
          </>}
        </div>
        {onDismiss && <button className="u072-x" type="button" aria-label="Đóng thông báo" onClick={onDismiss}>
          <svg viewBox="0 0 13 13" aria-hidden="true"><path d="M3 3l7 7M10 3l-7 7" /></svg>
        </button>}
      </div>
    </div></div>
  </div>
}
