export function FoodIllustration({ kind = 'empty-plate', size = 84 }) {
  const shared = {
    width: size,
    height: size,
    viewBox: '0 0 96 96',
    fill: 'none',
    'aria-hidden': 'true',
  }

  switch (kind) {
    case 'cooking-pot':
      return (
        <svg {...shared}>
          <circle cx="48" cy="48" r="42" fill="#FEF2F2" />
          <path d="M35 28c0-3 2.5-4.5 2.5-7.5" stroke="#B91C1C" strokeWidth="2.2" strokeLinecap="round" />
          <path d="M48 26c0-3 2.5-4.5 2.5-7.5" stroke="#B91C1C" strokeWidth="2.2" strokeLinecap="round" />
          <path d="M61 28c0-3 2.5-4.5 2.5-7.5" stroke="#B91C1C" strokeWidth="2.2" strokeLinecap="round" />
          <rect x="24" y="38" width="48" height="4" rx="2" fill="#B91C1C" />
          <path d="M27 42h42v17a12 12 0 0 1-12 12H39a12 12 0 0 1-12-12V42z" fill="#FFFFFF" stroke="#18181B" strokeWidth="2.2" />
          <path d="M20 46h7M69 46h7" stroke="#18181B" strokeWidth="2.2" strokeLinecap="round" />
          <path d="M36 53h16" stroke="#D6D3D1" strokeWidth="2.2" strokeLinecap="round" />
        </svg>
      )
    case 'clean-kitchen':
      return (
        <svg {...shared}>
          <circle cx="48" cy="48" r="42" fill="#F0FDFA" />
          <rect x="24" y="54" width="48" height="14" rx="3" fill="#FFFFFF" stroke="#18181B" strokeWidth="2.2" />
          <path d="M32 54V37a4 4 0 0 1 4-4h24a4 4 0 0 1 4 4v17" fill="#FFFFFF" stroke="#18181B" strokeWidth="2.2" />
          <path d="M48 22l2 4.5 4.5 2-4.5 2-2 4.5-2-4.5-4.5-2 4.5-2 2-4.5z" fill="#0F766E" />
          <path d="M67 28l1.2 2.8 2.8 1.2-2.8 1.2-1.2 2.8-1.2-2.8-2.8-1.2 2.8-1.2L67 28z" fill="#0F766E" />
          <path d="M39 45h18" stroke="#CCFBF1" strokeWidth="2.5" strokeLinecap="round" />
        </svg>
      )
    case 'empty-plate':
      return (
        <svg {...shared}>
          <circle cx="48" cy="48" r="42" fill="#FEF2F2" />
          <circle cx="48" cy="50" r="21" fill="#FFFFFF" stroke="#18181B" strokeWidth="2.2" />
          <circle cx="48" cy="50" r="13.5" stroke="#FECACA" strokeWidth="2" />
          <path d="M20 34v14a3 3 0 0 0 6 0V34M23 34v30" stroke="#B91C1C" strokeWidth="2.2" strokeLinecap="round" />
          <path d="M74 34v30M74 34c2.8 0 4.5 2.4 4.5 5.8S76.8 45.5 74 45.5" stroke="#B91C1C" strokeWidth="2.2" strokeLinecap="round" />
        </svg>
      )
    case 'bell-quiet':
      return (
        <svg {...shared}>
          <circle cx="48" cy="48" r="42" fill="#FEF2F2" />
          <path d="M61 44a13 13 0 0 0-26 0c0 12-5 15-5 15h36s-5-3-5-15z" fill="#FFFFFF" stroke="#18181B" strokeWidth="2.2" strokeLinejoin="round" />
          <path d="M44 63a4.5 4.5 0 0 0 8 0" stroke="#B91C1C" strokeWidth="2.2" strokeLinecap="round" />
          <circle cx="62" cy="30" r="4.5" fill="#B91C1C" />
        </svg>
      )
    case 'roster':
      return (
        <svg {...shared}>
          <circle cx="48" cy="48" r="42" fill="#FEF2F2" />
          <rect x="26" y="25" width="44" height="48" rx="6" fill="#FFFFFF" stroke="#18181B" strokeWidth="2.2" />
          <circle cx="48" cy="42" r="6.5" fill="#FECACA" stroke="#B91C1C" strokeWidth="2" />
          <path d="M36 60c0-5 5.4-8 12-8s12 3 12 8" stroke="#18181B" strokeWidth="2.2" strokeLinecap="round" />
        </svg>
      )
    default:
      return null
  }
}

export function BrandClocheMark({ size = 20 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M4.5 16.5C4.5 12.1 7.9 8.5 12 8.5C16.1 8.5 19.5 12.1 19.5 16.5H4.5Z"
        stroke="currentColor"
        strokeWidth="1.9"
        strokeLinejoin="round"
      />
      <path d="M3 19.5H21" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" />
      <circle cx="12" cy="6.2" r="1.3" fill="currentColor" />
      <path d="M8.5 5.2C8.5 4 9.3 3.5 9.3 2.5" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" opacity="0.85" />
      <path d="M15.5 5.2C15.5 4 14.7 3.5 14.7 2.5" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" opacity="0.85" />
    </svg>
  )
}
