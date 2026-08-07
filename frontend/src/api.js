import axios from 'axios'
import { getAuthHeader, clearCredentials } from './auth'

const baseURL = import.meta.env.VITE_API_URL || 'http://localhost:8080/api'

const client = axios.create({ baseURL })

client.interceptors.request.use((config) => {
  Object.assign(config.headers, getAuthHeader())
  return config
})

client.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      clearCredentials()
      window.location.reload()
    }
    return Promise.reject(error)
  }
)

export const api = {
  list: () => client.get('/applications').then(r => r.data),
  get: (id) => client.get(`/applications/${id}`).then(r => r.data),
  create: (payload) => client.post('/applications', payload).then(r => r.data),
  update: (id, payload) => client.put(`/applications/${id}`, payload).then(r => r.data),
  remove: (id) => client.delete(`/applications/${id}`),
  stats: () => client.get('/applications/stats').then(r => r.data),

  gmail: {
    authUrl: () => client.get('/gmail/auth-url').then(r => r.data),
    status: () => client.get('/gmail/status').then(r => r.data),
    scan: () => client.post('/gmail/scan').then(r => r.data),
    import: (approved) => client.post('/gmail/import', approved).then(r => r.data),
  },
}
