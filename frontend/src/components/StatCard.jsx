export function StatCard({ label, value, meta, badge }) {
  return (
    <div className="stat-card">
      <div className="stat-card-top">
        <span className="stat-card-label">{label}</span>
        {badge}
      </div>
      <div className="stat-card-value">{value}</div>
      {meta && <div className="stat-card-meta">{meta}</div>}
    </div>
  )
}

export function KpiStrip({ items }) {
  return (
    <section className="kpi-strip" aria-label="Summary metrics">
      {items.map((item) => (
        <div key={item.label} className="kpi-cell">
          <div className="kpi-cell-top">
            <span className="stat-card-label">{item.label}</span>
            {item.badge}
          </div>
          <div className="stat-card-value">{item.value}</div>
          {item.meta && <div className="stat-card-meta">{item.meta}</div>}
        </div>
      ))}
    </section>
  )
}
