import { useState } from 'react'
import StatusBadge from './StatusBadge'
import { STATUSES, STATUS_LABELS } from '../statuses'

export default function ApplicationTable({ applications, onEdit, onDelete }) {
  const [filter, setFilter] = useState('ALL')

  const visible = filter === 'ALL' ? applications : applications.filter(a => a.status === filter)

  const sorted = [...visible].sort((a, b) => {
    const da = a.dateApplied || ''
    const db = b.dateApplied || ''
    return db.localeCompare(da)
  })

  return (
    <div style={{ background: 'var(--surface)', border: '1px solid var(--border)', borderRadius: 12, overflow: 'hidden' }}>
      <div style={{
        display: 'flex',
        gap: 8,
        padding: '14px 18px',
        borderBottom: '1px solid var(--border)',
        overflowX: 'auto',
      }}>
        <FilterChip label="All" active={filter === 'ALL'} onClick={() => setFilter('ALL')} />
        {STATUSES.map(s => (
          <FilterChip key={s} label={STATUS_LABELS[s]} active={filter === s} onClick={() => setFilter(s)} />
        ))}
      </div>

      {sorted.length === 0 ? (
        <div style={{ padding: '48px 24px', textAlign: 'center', color: 'var(--text-muted)' }}>
          No applications here yet. Add one to start tracking.
        </div>
      ) : (
        <div style={{ overflowX: 'auto' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: 14 }}>
            <thead>
              <tr style={{ textAlign: 'left', color: 'var(--text-muted)', fontSize: 11, textTransform: 'uppercase', letterSpacing: '0.06em' }}>
                <th style={th}>Company</th>
                <th style={th}>Role</th>
                <th style={th}>Status</th>
                <th style={th}>Applied</th>
                <th style={th}>Follow-up</th>
                <th style={th}>Resume</th>
                <th style={th}></th>
              </tr>
            </thead>
            <tbody>
              {sorted.map(app => (
                <tr key={app.id} style={{ borderTop: '1px solid var(--border)' }}>
                  <td style={td}>
                    <div style={{ fontWeight: 500 }}>{app.company}</div>
                    {app.jobUrl && (
                      <a href={app.jobUrl} target="_blank" rel="noreferrer" style={{ fontSize: 12, color: 'var(--accent)' }}>
                        job posting
                      </a>
                    )}
                  </td>
                  <td style={td}>{app.role}</td>
                  <td style={td}><StatusBadge status={app.status} /></td>
                  <td style={{ ...td, fontFamily: 'var(--font-mono)', fontSize: 13, color: 'var(--text-muted)' }}>
                    {app.dateApplied || '—'}
                  </td>
                  <td style={{ ...td, fontFamily: 'var(--font-mono)', fontSize: 13, color: 'var(--text-muted)' }}>
                    {app.followUpDate || '—'}
                  </td>
                  <td style={{ ...td, fontSize: 13, color: 'var(--text-muted)' }}>{app.resumeVersion || '—'}</td>
                  <td style={{ ...td, textAlign: 'right', whiteSpace: 'nowrap' }}>
                    <button onClick={() => onEdit(app)} style={actionBtn}>Edit</button>
                    <button onClick={() => onDelete(app.id)} style={{ ...actionBtn, color: 'var(--danger)' }}>Delete</button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  )
}

function FilterChip({ label, active, onClick }) {
  return (
    <button
      onClick={onClick}
      style={{
        padding: '6px 12px',
        borderRadius: 999,
        border: `1px solid ${active ? 'var(--accent)' : 'var(--border)'}`,
        background: active ? 'rgba(94, 234, 212, 0.1)' : 'transparent',
        color: active ? 'var(--accent)' : 'var(--text-muted)',
        fontSize: 12.5,
        fontFamily: 'var(--font-mono)',
        cursor: 'pointer',
        whiteSpace: 'nowrap',
      }}
    >
      {label}
    </button>
  )
}

const th = { padding: '10px 18px' }
const td = { padding: '12px 18px', verticalAlign: 'top' }
const actionBtn = {
  background: 'transparent',
  border: 'none',
  color: 'var(--text-muted)',
  cursor: 'pointer',
  fontSize: 13,
  marginLeft: 12,
  padding: 0,
}
