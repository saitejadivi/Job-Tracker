import { STATUSES, STATUS_LABELS, STATUS_COLORS } from '../statuses'

export default function PipelineScope({ stats }) {
  const byStatus = stats?.byStatus || {}
  const stages = STATUSES.filter(s => s !== 'WITHDRAWN')
  const max = Math.max(1, ...stages.map(s => byStatus[s] || 0))

  return (
    <div style={{
      background: 'var(--surface)',
      border: '1px solid var(--border)',
      borderRadius: 12,
      padding: '20px 24px',
    }}>
      <div style={{
        display: 'flex',
        justifyContent: 'space-between',
        alignItems: 'baseline',
        marginBottom: 18,
      }}>
        <span style={{
          fontFamily: 'var(--font-mono)',
          fontSize: 11,
          letterSpacing: '0.12em',
          color: 'var(--text-muted)',
          textTransform: 'uppercase',
        }}>Pipeline Scope</span>
        <span style={{ fontFamily: 'var(--font-mono)', fontSize: 11, color: 'var(--text-muted)' }}>
          {stats?.total ?? 0} total &middot; {stats?.interviewRate ?? 0}% reaching interview
        </span>
      </div>

      <div style={{ display: 'flex', gap: 14, alignItems: 'flex-end', height: 120 }}>
        {stages.map(stage => {
          const count = byStatus[stage] || 0
          const color = STATUS_COLORS[stage]
          const heightPct = Math.max(6, (count / max) * 100)
          return (
            <div key={stage} style={{ flex: 1, display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 8 }}>
              <span style={{ fontFamily: 'var(--font-mono)', fontSize: 18, fontWeight: 500, color: 'var(--text)' }}>
                {count}
              </span>
              <div style={{
                width: '100%',
                height: 64,
                display: 'flex',
                alignItems: 'flex-end',
                background: 'linear-gradient(180deg, transparent, rgba(255,255,255,0.02))',
                borderRadius: 6,
                overflow: 'hidden',
              }}>
                <div style={{
                  width: '100%',
                  height: `${heightPct}%`,
                  background: `linear-gradient(180deg, ${color}, ${color}55)`,
                  borderRadius: '4px 4px 0 0',
                  transition: 'height 0.4s ease',
                }} />
              </div>
              <span style={{
                fontFamily: 'var(--font-mono)',
                fontSize: 10.5,
                letterSpacing: '0.04em',
                color: 'var(--text-muted)',
                textTransform: 'uppercase',
                textAlign: 'center',
              }}>{STATUS_LABELS[stage]}</span>
            </div>
          )
        })}
      </div>
    </div>
  )
}
