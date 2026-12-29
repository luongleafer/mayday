import { canAccess, dashboardLink } from './permissions.js'
import { getFacilityRoute } from '../features/facilities/model/sections.js'
import { parseMedicalRecordRoute } from '../features/medical-records/model/medicalRecords.js'
import { parseRxLabRoute } from '../features/rx-lab/model/rxLab.js'
import { parseNotificationsRoute } from '../features/notifications/model/notifications.js'
import { parseTemplatesRoute } from '../features/templates/model/templates.js'
import { parseAdminRoute } from '../features/admin/model/admin.js'
import { parseLesionRoute } from '../features/lesions/api.js'
import { uas7Route } from '../features/uas7/model.js'

// Resolve URLs independently of rendering, using each feature's existing parser.
export function getAppRoute(pathname) {
  try {
    if (pathname === '/account/profile') return { page: 'account', permissions: ['account-profile:view'] }
    if (pathname === '/account/password') return { page: 'account', permissions: ['account-password:view'], props: { password: true } }
    if (pathname === '/' || pathname === dashboardLink.path) return { page: 'dashboard', permissions: ['dashboard:view'] }
    const facility = getFacilityRoute(pathname)
    if (facility) return { page: 'facilities', permissions: [facility.section.id + ':view'], props: { route: facility, pathname } }
    const lesion = parseLesionRoute(pathname)
    if (lesion) return { page: 'lesions', permissions: ['lesions:view'], props: { route: lesion } }
    if (['/media', '/media/answer-images'].includes(pathname)) return { page: 'media', permissions: ['media:view'], props: { answers: pathname.endsWith('/answer-images') } }
    if (uas7Route(pathname)) return { page: 'uas7', permissions: ['uas7:view'] }
    if (/^\/patients\/?$/.test(pathname)) return { page: 'patients', permissions: ['patients:view'] }
    const medical = parseMedicalRecordRoute(pathname)
    if (medical) {
      if (medical.view === 'visit-detail') {
        return {
          page: 'medical-records',
          permissions: [medical.scope === 'patient' ? 'patient-visits:view' : 'staff-visits:view'],
        }
      }
      const permissions = medical.scope === 'patient'
        ? medical.view === 'my-history' ? ['my-history:view', 'my-medical-record:view'] : ['my-medical-record:view']
        : ['history', 'history-lookup'].includes(medical.view) ? ['medical-history:view'] : ['medical-records:view']
      return { page: 'medical-records', permissions }
    }
    const rxLab = parseRxLabRoute(pathname)
    if (rxLab) return { page: 'rx-lab', permissions: [rxLab.view + ':view'] }
    if (parseNotificationsRoute(pathname)) return { page: 'notifications', permissions: ['notifications:view'] }
    if (parseTemplatesRoute(pathname)) return { page: 'templates', permissions: ['templates:view'] }
    const admin = parseAdminRoute(pathname)
    if (admin?.section === 'users') return { page: 'users', permissions: ['users:view'], props: { route: admin } }
    if (admin) return {
      page: 'roles-permissions', permissions: [admin.section + ':view'],
      props: { initialTab: admin.section === 'permissions' ? 'permissions' : 'roles', activeSectionId: admin.section, showTabs: admin.section === 'roles-permissions' },
    }
    return null
  } catch (error) {
    if (error instanceof URIError) return null
    throw error
  }
}

export function canAccessRoute(session, route) {
  return Boolean(route?.permissions.some(permission => canAccess(session, permission)))
}
