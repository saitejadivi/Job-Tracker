import { useEffect, useState, useCallback } from 'react'
import { api } from './api'
import { getCredentials } from './auth'
import StatCards from './components/StatCards'
import PipelineScope from './components/PipelineScope'
import ApplicationTable from './components/ApplicationTable'
import ApplicationForm from './components/ApplicationForm'
import GmailPanel from './components/GmailPanel'
import LoginGate from './components/LoginGate'

export default function App() {
  const [authed, setAuthed] = useState(!!getCredentials())
  const [applications, setApplications] = useState([])
  const [stats, setStats] = useState(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [formState, setFormState] = useState(null) // null | {} (new) | application (edit)

  const refresh = useCallback(async () => {
    try {
      const [apps, statsData] = await Promise.all([api.list(), api.stats()])
      setApplications(apps)
      setStats(statsData)
      setError(null)
    } catch (err) {
      setError('Could not reach the backend. Make sure it is running and reachable.')
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    if (authed) refresh()
  }, [authed, refresh])

  async function handleSave(payload) {
    if (payload.id) {
      await api.update(payload.id, payload)
    } else {
      await api.create(payload)
    }
    setFormState(null)
    refresh()
  }

  async function handleDelete(id) {
    if (!confirm('Delete this application? This cannot be undone.')) return
    await api.remove(id)
    refresh()
  }

  if (!authed) {
    return <LoginGate onSuccess={() => setAuthed(true)} />
  }

  return (
    <div style={{ maxWidth: 1100, margin: '0 auto', padding: '32px 20px 80px' }}>
      <header style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start', marginBottom: 28, flexWrap: 'wrap', gap: 16 }}>
        <div>
          <div style={{ fontFamily: 'var(--font-mono)', fontSize: 11, letterSpacing: '0.14em', color: 'var(--accent)', textTransform: 'uppercase', marginBottom: 6 }}>
            Job Search Control
          </div>
          <h1 style={{ fontFamily: 'var(--font-display)', fontSize: 32, margin: 0, fontWeight: 600 }}>
            Job Application Tracker
          </h1>
        </div>
        <button onClick={() => setFormState({})} style={addBtn}>+ New Application</button>
      </header>

      {error && (
        <div style={{
          background: 'rgba(240, 101, 79, 0.1)',
          border: '1px solid rgba(240, 101, 79, 0.4)',
          color: 'var(--danger)',
          borderRadius: 10,
          padding: '14px 18px',
          marginBottom: 20,
          fontSize: 14,
        }}>
          {error}
        </div>
      )}

      {!loading && !error && (
        <>
          <div style={{ display: 'grid', gap: 16, marginBottom: 20 }}>
            <StatCards stats={stats} />
            <PipelineScope stats={stats} />
            <GmailPanel onImported={refresh} />
          </div>

          <ApplicationTable
            applications={applications}
            onEdit={(app) => setFormState(app)}
            onDelete={handleDelete}
          />
        </>
      )}

      {formState !== null && (
        <ApplicationForm
          initial={Object.keys(formState).length ? formState : null}
          onSave={handleSave}
          onClose={() => setFormState(null)}
        />
      )}
    </div>
  )
}

const addBtn = {
  background: 'var(--accent)',
  color: '#06231f',
  border: 'none',
  borderRadius: 8,
  padding: '10px 18px',
  fontSize: 14,
  fontWeight: 600,
  cursor: 'pointer',
}
