import { Icon } from './Icons'

export function Card({ title, subtitle, icon, actions, children, className = '', noPadding = false }) {
  return (
    <section className={`card ${className}`.trim()}>
      {(title || actions) && (
        <header className="card-header">
          <div className="card-heading-group">
            {icon && (
              <span className="card-heading-icon" aria-hidden="true">
                <Icon name={icon} size={17} />
              </span>
            )}
            <div>
              {title && <h2 className="card-title">{title}</h2>}
              {subtitle && <p className="card-subtitle">{subtitle}</p>}
            </div>
          </div>
          {actions && <div className="row-wrap">{actions}</div>}
        </header>
      )}
      <div className={noPadding ? '' : 'card-body'}>{children}</div>
    </section>
  )
}
