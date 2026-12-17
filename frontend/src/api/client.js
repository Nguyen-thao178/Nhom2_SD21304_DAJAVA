const API_BASE = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/+$/, '')
const apiUrl = (path) => (path.startsWith('http') ? path : API_BASE + path)

let csrf = null
let csrfRequest = null
export class ApiError extends Error {
  constructor(status, body) { super(body.message || 'Không thể thực hiện yêu cầu.'); this.status = status; this.body = body }
}
export function clearCsrf() { csrf = null; csrfRequest = null }
async function token() {
  if (csrf) return csrf
  if (!csrfRequest) csrfRequest = fetch(apiUrl('/api/v1/auth/csrf'), { credentials: 'include' }).then(async response => {
    if (!response.ok) throw new Error('Không lấy được phiên bảo mật. Kiểm tra kết nối server.')
    return response.json()
  }).then(value => { csrf = value; return value }).finally(() => { csrfRequest = null })
  return csrfRequest
}
function normalizeNfc(value) {
  if (typeof value === 'string') return value.normalize('NFC')
  if (Array.isArray(value)) return value.map(normalizeNfc)
  if (value && typeof value === 'object') {
    const out = {}
    for (const [k, v] of Object.entries(value)) out[k] = normalizeNfc(v)
    return out
  }
  return value
}

export async function api(path, options = {}) {
  const method = options.method || 'GET', headers = { Accept: 'application/json', ...options.headers }
  if (!['GET', 'HEAD'].includes(method)) { const value = await token(); headers[value.headerName] = value.token; headers['Content-Type'] = 'application/json' }
  let response
  const body = options.body === undefined ? undefined : JSON.stringify(normalizeNfc(options.body))
  try { response = await fetch(apiUrl(path), { ...options, method, headers, credentials: 'include', body }) }
  catch { throw new Error('Không kết nối được server. Chưa xác định kết quả; giữ mã yêu cầu và tải lại để kiểm tra trước khi thao tác tiếp.') }
  const data = normalizeNfc(await response.json().catch(() => ({})))
  if (!response.ok) { if ([401, 403].includes(response.status)) clearCsrf(); throw new ApiError(response.status, data) }
  return data
}
export const command = (path, body) => api('/api/v1/operations' + path, { method: 'POST', body })
export const requestId = () => crypto.randomUUID()
