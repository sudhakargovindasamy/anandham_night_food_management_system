export function MemberAvatar({ name, tone = 'neutral', size = 32 }) {
  const words = (name || '?').trim().split(/\s+/)
  const initials = words.length > 1
    ? `${words[0][0]}${words[words.length - 1][0]}`.toUpperCase()
    : (words[0]?.slice(0, 2) || '?').toUpperCase()

  const palette =
    tone === 'cooking'
      ? {
          bg: 'var(--color-primary-soft)',
          color: 'var(--color-primary)',
          border: 'var(--color-primary-border)',
          shadow: '0 4px 10px -3px rgba(190, 30, 30, 0.2), inset 0 2px 3px rgba(255, 255, 255, 0.9), inset -1px -2px 4px rgba(190, 30, 30, 0.14)',
        }
      : tone === 'cleaning'
        ? {
            bg: 'var(--color-accent-teal-soft)',
            color: 'var(--color-accent-teal)',
            border: 'var(--color-accent-teal-border)',
            shadow: '0 4px 10px -3px rgba(15, 118, 110, 0.2), inset 0 2px 3px rgba(255, 255, 255, 0.9), inset -1px -2px 4px rgba(15, 118, 110, 0.14)',
          }
        : {
            bg: 'var(--color-surface-elevated)',
            color: 'var(--color-text-secondary)',
            border: 'var(--color-border)',
            shadow: 'var(--clay-shadow-pill)',
          }

  return (
    <span
      aria-hidden="true"
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        justifyContent: 'center',
        width: size,
        height: size,
        borderRadius: 'var(--radius-full)',
        backgroundColor: palette.bg,
        color: palette.color,
        border: `1.5px solid ${palette.border}`,
        boxShadow: palette.shadow,
        fontSize: size < 30 ? '0.72rem' : '0.78rem',
        fontWeight: 700,
        flexShrink: 0,
        letterSpacing: '0.02em',
      }}
    >
      {initials}
    </span>
  )
}
