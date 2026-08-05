export default function StatCards({ stats }) {
  const cards = [
    { label: 'Total Applications', value: stats?.total ?? 0 },
    { label: 'Interview Rate', value: `${stats?.interviewRate ?? 0}%` },
    { label: 'Offer Rate', value: `${stats?.offerRate ?? 0}%` },
  ]

  return (
    <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(160px, 1fr))', gap: 12 }}>
      {cards.map(c => (
        <div key={c.label} style={{
          background: 'var(--surface)',
          border: '1px solid var(--border)',
          borderRadius: 12,
          padding: '16px 18px',
        }}>
          <div style={{ fontSize: 11, letterSpacing: '0.08em', color: 'var(--text-muted)', textTransform: 'uppercase', marginBottom: 8 }}>
            {c.label}
          </div>
          <div style={{ fontFamily: 'var(--font-display)', fontSize: 28, fontWeight: 600, color: 'var(--text)' }}>
            {c.value}
          </div>
        </div>
      ))}
    </div>
  )
}
