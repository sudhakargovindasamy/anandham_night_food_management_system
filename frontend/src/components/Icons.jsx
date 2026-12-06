export function Icon({ name, size = 18 }) {
  const props = {
    width: size,
    height: size,
    viewBox: '0 0 24 24',
    fill: 'none',
    stroke: 'currentColor',
    strokeWidth: 1.75,
    strokeLinecap: 'round',
    strokeLinejoin: 'round',
    'aria-hidden': 'true',
  }

  switch (name) {
    case 'dashboard':
      return (
        <svg {...props}>
          <rect x="3" y="3" width="7.5" height="9" rx="1.5" />
          <rect x="13.5" y="3" width="7.5" height="5.5" rx="1.5" />
          <rect x="13.5" y="11.5" width="7.5" height="9.5" rx="1.5" />
          <rect x="3" y="15" width="7.5" height="6" rx="1.5" />
        </svg>
      )
    case 'cooking':
      return (
        <svg {...props}>
          <path d="M4 11h16" />
          <path d="M5.5 11v5a4.5 4.5 0 0 0 4.5 4.5h4a4.5 4.5 0 0 0 4.5-4.5v-5" />
          <path d="M2 12.5h2" />
          <path d="M20 12.5h2" />
          <path d="M9 7.5c0-1.1.8-1.5.8-2.5" />
          <path d="M12 7.5c0-1.1.8-1.5.8-2.5" />
          <path d="M15 7.5c0-1.1.8-1.5.8-2.5" />
        </svg>
      )
    case 'chef':
      return (
        <svg {...props}>
          <path d="M6 13.5a4 4 0 0 1-.8-7.9A4.5 4.5 0 0 1 14 4.5a4.5 4.5 0 0 1 4.8 1.1 4 4 0 0 1-.8 7.9" />
          <path d="M6 13.5V19a1 1 0 0 0 1 1h10a1 1 0 0 0 1-1v-5.5" />
          <path d="M6 16.5h12" />
        </svg>
      )
    case 'cleaning':
      return (
        <svg {...props}>
          <path d="M12 3l1.7 4.1L18 9l-4.3 1.9L12 15l-1.7-4.1L6 9l4.3-1.9L12 3z" />
          <path d="M5 17.5l.9 2.1L8 20.5l-2.1.9L5 23.5l-.9-2.1L2 20.5l2.1-.9L5 17.5z" />
          <path d="M18.5 14.5l.7 1.5 1.5.7-1.5.7-.7 1.5-.7-1.5-1.5-.7 1.5-.7.7-1.5z" />
        </svg>
      )
    case 'food':
      return (
        <svg {...props}>
          <path d="M4.5 3v6.5a2.5 2.5 0 0 0 5 0V3" />
          <path d="M7 3v18" />
          <path d="M16 3v18" />
          <path d="M16 3c2.4 0 4 2 4 4.8 0 2.6-1.6 4.7-4 4.7" />
        </svg>
      )
    case 'dish':
      return (
        <svg {...props}>
          <path d="M4 13a8 8 0 0 1 16 0H4z" />
          <path d="M2.5 16.5h19" />
          <circle cx="12" cy="4.5" r="1" />
          <path d="M8.5 20h7" />
        </svg>
      )
    case 'members':
      return (
        <svg {...props}>
          <circle cx="9" cy="8" r="3.5" />
          <path d="M3 20c0-3.2 2.7-5 6-5s6 1.8 6 5" />
          <circle cx="17" cy="9" r="2.5" />
          <path d="M17.5 14.5c2.1.4 3.5 1.8 3.5 4.5" />
        </svg>
      )
    case 'bell':
      return (
        <svg {...props}>
          <path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" />
          <path d="M13.73 21a2 2 0 0 1-3.46 0" />
        </svg>
      )
    case 'history':
      return (
        <svg {...props}>
          <path d="M3 12a9 9 0 1 0 3-6.7L3 8" />
          <path d="M3 3v5h5" />
          <path d="M12 7v5l3 2" />
        </svg>
      )
    case 'calendar':
      return (
        <svg {...props}>
          <rect x="3" y="4.5" width="18" height="16.5" rx="2" />
          <path d="M16 2.5v4" />
          <path d="M8 2.5v4" />
          <path d="M3 9.5h18" />
        </svg>
      )
    case 'check':
      return (
        <svg {...props}>
          <circle cx="12" cy="12" r="9" />
          <path d="M8.5 12.5l2.3 2.3 4.7-4.8" />
        </svg>
      )
    case 'menu':
      return (
        <svg {...props}>
          <line x1="4" y1="6" x2="20" y2="6" />
          <line x1="4" y1="12" x2="20" y2="12" />
          <line x1="4" y1="18" x2="20" y2="18" />
        </svg>
      )
    case 'close':
      return (
        <svg {...props}>
          <line x1="18" y1="6" x2="6" y2="18" />
          <line x1="6" y1="6" x2="18" y2="18" />
        </svg>
      )
    case 'lock':
      return (
        <svg {...props}>
          <rect x="4" y="11" width="16" height="10" rx="2" />
          <path d="M8 11V7a4 4 0 0 1 8 0v4" />
        </svg>
      )
    case 'logout':
      return (
        <svg {...props}>
          <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
          <polyline points="16 17 21 12 16 7" />
          <line x1="21" y1="12" x2="9" y2="12" />
        </svg>
      )
    case 'user':
      return (
        <svg {...props}>
          <circle cx="12" cy="8" r="4" />
          <path d="M4.5 20.5a7.5 7.5 0 0 1 15 0" />
        </svg>
      )
    case 'home':
      return (
        <svg {...props}>
          <path d="M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5.5v-6h-5v6H4a1 1 0 0 1-1-1v-9.5z" />
        </svg>
      )
    case 'chevronRight':
      return (
        <svg {...props}>
          <polyline points="9 6 15 12 9 18" />
        </svg>
      )
    default:
      return null
  }
}
