export function LoadingSpinner({ label = 'Loading...' }) {
  return (
    <div className="row-wrap" style={{ padding: '1.5rem 0', color: 'var(--color-text-secondary)' }}>
      <span className="spinner" aria-hidden="true" />
      <span style={{ fontSize: 'var(--text-sm)' }}>{label}</span>
    </div>
  )
}
