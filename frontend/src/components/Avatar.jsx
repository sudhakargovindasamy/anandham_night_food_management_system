export function MemberAvatar({ name, tone = 'neutral', size = 32 }) {
  const words = (name || '?').trim().split(/\s+/)
  const initials = words.length > 1
    ? `${words[0][0]}${words[words.length - 1][0]}`.toUpperCase()
    : (words[0]?.slice(0, 2) || '?').toUpperCase()

  const palette =
    tone === 'cooking'
      ? { bg: 'var(--color-primary-soft)', color: 'var(--color-primary)', border: 'var(--color-primary-border)' }
      : tone === 'cleaning'
        ? { bg: 'var(--color-accent-teal-soft)', color: 'var(--color-accent-teal)', border: '#99f6e4' }
        : { bg: 'var(--color-bg-subtle)', color: 'var(--color-text-secondary)', border: 'var(--color-border)' }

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
        border: `1px solid ${palette.border}`,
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
