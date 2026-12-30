import { StrictMode, Suspense } from 'react'
import { createRoot } from 'react-dom/client'
import './fonts.css'
import './index.css'
import './shared/ui/list-layout.css'
import App from './App.jsx'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <Suspense fallback={<div className="app-loading" role="status"><span className="loading-wave" aria-hidden="true">{[0, 1, 2, 3, 4].map(i => <i key={i} style={{ '--i': i }} />)}</span>Đang tải DrMayDay…</div>}>
      <App />
    </Suspense>
  </StrictMode>,
)
