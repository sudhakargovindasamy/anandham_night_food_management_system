import { FoodIllustration } from './FoodIllustrations'

export function EmptyState({ title, description, action, illustration }) {
  return (
    <div className="empty-state">
      {illustration && (
        <div style={{ marginBottom: '0.75rem', display: 'flex', justifyContent: 'center' }}>
          <FoodIllustration kind={illustration} size={76} />
        </div>
      )}
      <p className="empty-state-title">{title}</p>
      {description && <p className="empty-state-desc">{description}</p>}
      {action && <div style={{ marginTop: '1rem' }}>{action}</div>}
    </div>
  )
}
