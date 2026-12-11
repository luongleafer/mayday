import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { DashboardHome } from './features/dashboard/DashboardHome.jsx'
import { facilitySections } from './features/facilities/model/sections.js'
import './fonts.css'
import './index.css'
import './App.css'
import './features/facilities/facilities.css'
const previewSession = { roles: ['admin'], isAdmin: true, user: { full_name: 'Minh Anh' } }
const loadPreviewStats = async () => ({ patients: { status: 'success', count: 128 }, records: { status: 'unavailable' }, doctors: { status: 'unavailable' }, branches: { status: 'success', count: 4 }, departments: { status: 'success', count: 12 }, rooms: { status: 'success', count: 36 } })
const noop = () => {}
createRoot(document.getElementById('root')).render(<StrictMode><DashboardHome sections={facilitySections} session={previewSession} onSignOut={noop} onExpired={noop} statsLoader={loadPreviewStats} preview /></StrictMode>)
