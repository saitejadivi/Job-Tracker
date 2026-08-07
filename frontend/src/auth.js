const STORAGE_KEY = 'job-tracker-auth'

export function getCredentials() {
  return localStorage.getItem(STORAGE_KEY)
}

export function setCredentials(username, password) {
  const encoded = btoa(`${username}:${password}`)
  localStorage.setItem(STORAGE_KEY, encoded)
  return encoded
}

export function clearCredentials() {
  localStorage.removeItem(STORAGE_KEY)
}

export function getAuthHeader() {
  const creds = getCredentials()
  return creds ? { Authorization: `Basic ${creds}` } : {}
}
