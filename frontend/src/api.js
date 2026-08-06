import axios from 'axios'

const client = axios.create({
  baseURL: 'http://localhost:8080/api',
})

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
