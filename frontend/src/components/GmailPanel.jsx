import { useEffect, useState } from 'react'
import { api } from '../api'
import { STATUSES, STATUS_LABELS, STATUS_COLORS } from '../statuses'

export default function GmailPanel({ onImported }) {
  const [status, setStatus] = useState({ connected: false, email: '' })
  const [scanning, setScanning] = useState(false)
  const [detected, setDetected] = useState(null) // null = no scan yet
  const [selected, setSelected] = useState({})
  const [importing, setImporting] = useState(false)
  const [error, setError] = useState(null)

  useEffect(() => {
    refreshStatus()
    const params = new URLSearchParams(window.location.search)
    if (params.get('gmail') === 'connected') {
      window.history.replaceState({}, '', window.location.pathname)
      refreshStatus()
    }
  }, [])

  async function refreshStatus() {
    try {
      const s = await api.gmail.status()
      setStatus(s)
    } catch {
      // Backend may not have Gmail configured yet - fail quietly
    }
  }

  async function handleConnect() {
    const { url } = await api.gmail.authUrl()
    window.location.href = url
  }

  async function handleScan() {
    setScanning(true)
    setError(null)
    try {
      const results = await api.gmail.scan()
      setDetected(results)
      setSelected(Object.fromEntries(results.map(r => [r.gmailMessageId, true])))
    } catch (err) {
      setError('Could not scan your inbox. Your Gmail connection may need to be refreshed.')
    } finally {
      setScanning(false)
    }
  }

  function updateField(id, field, value) {
    setDetected(prev => prev.map(d => (d.gmailMessageId === id ? { ...d, [field]: value } : d)))
  }

  async function handleImport() {
    setImporting(true)
    const toImport = detected.filter(d => selected[d.gmailMessageId])
    try {
      await api.gmail.import(toImport)
      setDetected(null)
      onImported()
    } catch {
      setError('Import failed. Try again in a moment.')
    } finally {
      setImporting(false)
    }
  }

  if (!status.connected) {
    return (
      <div style={panelStyle}>
        <div>
          <div style={{ fontSize: 13.5, color: 'var(--text)' }}>Auto-detect applications from Gmail</div>
          <div style={{ fontSize: 12.5, color: 'var(--text-muted)', marginTop: 2 }}>
            Scans for application confirmation emails so you don't have to enter them by hand.
          </div>
        </div>
        <button onClick={handleConnect} style={connectBtn}>Connect Gmail</button>
      </div>
    )
  }

  return (
    <div style={{ ...panelStyle, flexDirection: 'column', alignItems: 'stretch', gap: 14 }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <div style={{ fontSize: 13, color: 'var(--text-muted)' }}>
          Connected as <span style={{ color: 'var(--text)' }}>{status.email}</span>
        </div>
        <button onClick={handleScan} disabled={scanning} style={connectBtn}>
          {scanning ? 'Scanning…' : 'Scan inbox'}
        </button>
      </div>

      {error && <div style={{ color: 'var(--danger)', fontSize: 13 }}>{error}</div>}

      {detected && (
        detected.length === 0 ? (
          <div style={{ fontSize: 13.5, color: 'var(--text-muted)' }}>No application emails found in the last 180 days.</div>
        ) : (
          <div>
            <div style={{ fontSize: 12.5, color: 'var(--text-muted)', marginBottom: 10 }}>
              Found {detected.length}. Review and edit before importing — nothing is added automatically.
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8, maxHeight: 340, overflowY: 'auto' }}>
              {detected.map(d => (
                <div key={d.gmailMessageId} style={{ display: 'flex', gap: 10, alignItems: 'flex-start', padding: '10px 12px', border: '1px solid var(--border)', borderRadius: 8 }}>
                  <input
                    type="checkbox"
                    checked={!!selected[d.gmailMessageId]}
                    onChange={(e) => setSelected(prev => ({ ...prev, [d.gmailMessageId]: e.target.checked }))}
                    style={{ marginTop: 6 }}
                  />
                  <div style={{ flex: 1, display: 'grid', gridTemplateColumns: '1fr 1fr auto', gap: 8 }}>
                    <input
                      value={d.company}
                      onChange={(e) => updateField(d.gmailMessageId, 'company', e.target.value)}
                      placeholder="Company"
                      style={smallInput}
                    />
                    <input
                      value={d.role}
                      onChange={(e) => updateField(d.gmailMessageId, 'role', e.target.value)}
                      placeholder="Role"
                      style={smallInput}
                    />
                    <select
                      value={d.status || 'APPLIED'}
                      onChange={(e) => updateField(d.gmailMessageId, 'status', e.target.value)}
                      style={{ ...smallInput, color: statusColor(d.status) }}
                    >
                      {STATUSES.map(s => (
                        <option key={s} value={s}>{STATUS_LABELS[s]}</option>
                      ))}
                    </select>
                    <div style={{ gridColumn: '1 / -1', fontSize: 12, color: 'var(--text-muted)' }}>
                      {d.subject} · {d.dateApplied}
                    </div>
                  </div>
                </div>
              ))}
            </div>
            <button onClick={handleImport} disabled={importing} style={{ ...connectBtn, marginTop: 12 }}>
              {importing ? 'Importing…' : `Import ${Object.values(selected).filter(Boolean).length} selected`}
            </button>
          </div>
        )
      )}
    </div>
  )
}

function statusColor(status) {
  return STATUS_COLORS[status] || 'var(--text)'
}

const panelStyle = {
  display: 'flex',
  justifyContent: 'space-between',
  alignItems: 'center',
  gap: 16,
  background: 'var(--surface)',
  border: '1px solid var(--border)',
  borderRadius: 12,
  padding: '16px 18px',
}

const connectBtn = {
  background: 'var(--accent)',
  color: '#06231f',
  border: 'none',
  borderRadius: 8,
  padding: '9px 16px',
  fontSize: 13.5,
  fontWeight: 600,
  cursor: 'pointer',
  whiteSpace: 'nowrap',
}

const smallInput = {
  padding: '7px 10px',
  borderRadius: 6,
  border: '1px solid var(--border)',
  background: 'var(--bg)',
  color: 'var(--text)',
  fontSize: 13,
}
