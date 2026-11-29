import { branchesApi, departmentsApi, roomsApi } from './index.js'

export const loadBranches = (_id, options) => branchesApi.list(options)
export const loadDepartments = (_id, options) => departmentsApi.list(options)
export const loadRooms = (_id, options) => roomsApi.list(options)
