import { useState } from 'react'
import { STATUSES, STATUS_LABELS } from '../statuses'

const empty = {
  company: '',
  role: '',
  status: 'APPLIED',
  dateApplied: '',
  followUpDate: '',
  resumeVersion: '',
  jobUrl: '',
  contactName: '',
  contactEmail: '',
  notes: '',
}

export default function ApplicationForm({ initial, onSave, onClose }) {
  const [form, setForm] = useState(initial || empty)

  function update(field, value) {
    setForm(prev => ({ ...prev, [field]: value }))
  }

  function handleSubmit(e) {
    e.preventDefault()
    onSave(form)
  }

  return (
    <div style={overlay} onClick={onClose}>
      <div style={panel} onClick={e => e.stopPropagation()}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 20 }}>
          <h2 style={{ fontFamily: 'var(--font-display)', fontSize: 20, margin: 0 }}>
            {initial ? 'Edit Application' : 'New Application'}
          </h2>
          <button onClick={onClose} style={closeBtn} aria-label="Close">×</button>
        </div>

        <form onSubmit={handleSubmit}>
          <div style={row2}>
            <Field label="Company">
              <input required style={input} value={form.company} onChange={e => update('company', e.target.value)} />
            </Field>
            <Field label="Role">
              <input required style={input} value={form.role} onChange={e => update('role', e.target.value)} />
            </Field>
          </div>

          <div style={row2}>
            <Field label="Status">
              <select style={input} value={form.status} onChange={e => update('status', e.target.value)}>
                {STATUSES.map(s => <option key={s} value={s}>{STATUS_LABELS[s]}</option>)}
              </select>
            </Field>
            <Field label="Resume Version">
              <input style={input} value={form.resumeVersion} onChange={e => update('resumeVersion', e.target.value)} placeholder="e.g. condensed-v3" />
            </Field>
          </div>

          <div style={row2}>
            <Field label="Date Applied">
              <input type="date" style={input} value={form.dateApplied || ''} onChange={e => update('dateApplied', e.target.value)} />
            </Field>
            <Field label="Follow-up Date">
              <input type="date" style={input} value={form.followUpDate || ''} onChange={e => update('followUpDate', e.target.value)} />
            </Field>
          </div>

          <Field label="Job Posting URL">
            <input style={input} value={form.jobUrl} onChange={e => update('jobUrl', e.target.value)} placeholder="https://" />
          </Field>

          <div style={row2}>
            <Field label="Contact Name">
              <input style={input} value={form.contactName} onChange={e => update('contactName', e.target.value)} />
            </Field>
            <Field label="Contact Email">
              <input style={input} value={form.contactEmail} onChange={e => update('contactEmail', e.target.value)} />
            </Field>
          </div>

          <Field label="Notes">
            <textarea style={{ ...input, minHeight: 80, resize: 'vertical' }} value={form.notes} onChange={e => update('notes', e.target.value)} />
          </Field>

          <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10, marginTop: 20 }}>
            <button type="button" onClick={onClose} style={secondaryBtn}>Cancel</button>
            <button type="submit" style={primaryBtn}>{initial ? 'Save Changes' : 'Add Application'}</button>
          </div>
        </form>
      </div>
    </div>
  )
}

function Field({ label, children }) {
  return (
    <label style={{ display: 'block', marginBottom: 14 }}>
      <div style={{ fontSize: 12, color: 'var(--text-muted)', marginBottom: 6, letterSpacing: '0.02em' }}>{label}</div>
      {children}
    </label>
  )
}

const overlay = {
  position: 'fixed',
  inset: 0,
  background: 'rgba(5, 8, 16, 0.7)',
  backdropFilter: 'blur(2px)',
  display: 'flex',
  alignItems: 'center',
  justifyContent: 'center',
  padding: 20,
  zIndex: 50,
}

const panel = {
  background: 'var(--surface-raised)',
  border: '1px solid var(--border)',
  borderRadius: 14,
  padding: 26,
  width: '100%',
  maxWidth: 560,
  maxHeight: '88vh',
  overflowY: 'auto',
}

const row2 = { display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 14 }

const input = {
  width: '100%',
  padding: '9px 12px',
  borderRadius: 8,
  border: '1px solid var(--border)',
  background: 'var(--bg)',
  color: 'var(--text)',
  fontSize: 14,
  fontFamily: 'var(--font-body)',
}

const closeBtn = {
  background: 'transparent',
  border: 'none',
  color: 'var(--text-muted)',
  fontSize: 24,
  lineHeight: 1,
  cursor: 'pointer',
}

const primaryBtn = {
  background: 'var(--accent)',
  color: '#06231f',
  border: 'none',
  borderRadius: 8,
  padding: '10px 18px',
  fontSize: 14,
  fontWeight: 600,
  cursor: 'pointer',
}

const secondaryBtn = {
  background: 'transparent',
  color: 'var(--text-muted)',
  border: '1px solid var(--border)',
  borderRadius: 8,
  padding: '10px 18px',
  fontSize: 14,
  cursor: 'pointer',
}
