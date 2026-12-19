import { useEffect, useState } from 'react'

const loading = { status: 'loading' }
const idle = { status: 'idle' }

export function useFacilityRequest(load, { id, version, accessToken, onExpired }) {
  const [result, setResult] = useState(null)

  useEffect(() => {
    if (!load) return
    const controller = new AbortController()
    const request = { load, id, version, accessToken }

    // Skip a request if React already cleaned up this effect before dispatch.
    Promise.resolve().then(() => {
      if (!controller.signal.aborted) return load(id, { accessToken, signal: controller.signal })
    })
      .then((data) => {
        if (!controller.signal.aborted) {
          setResult({ ...request, status: 'success', data })
        }
      })
      .catch((error) => {
        if (!controller.signal.aborted) {
          if (error.status === 401) onExpired(accessToken)
          else setResult({ ...request, status: 'error', error })
        }
      })

    return () => controller.abort()
  }, [load, id, version, accessToken, onExpired])

  if (!load) return idle
  if (result?.load === load && result.id === id &&
      result.version === version && result.accessToken === accessToken) return result
  return loading
}
