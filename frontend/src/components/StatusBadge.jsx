import { STATUS_LABELS, STATUS_COLORS } from '../statuses'

export default function StatusBadge({ status }) {
  const color = STATUS_COLORS[status] || '#8695b7'
  return (
    <span
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: 6,
        padding: '4px 10px',
        borderRadius: 999,
        fontSize: 12,
        fontFamily: 'var(--font-mono)',
        letterSpacing: '0.02em',
        color: color,
        background: `${color}1a`,
        border: `1px solid ${color}44`,
        whiteSpace: 'nowrap',
      }}
    >
      <span style={{ width: 6, height: 6, borderRadius: '50%', background: color, display: 'inline-block' }} />
      {STATUS_LABELS[status] || status}
    </span>
  )
}
