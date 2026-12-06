import { useState } from 'react'
import { NavLink, Outlet, useNavigate } from 'react-router-dom'
import { useAuth } from '../hooks/useAuth'
import { MemberAvatar } from '../components/Avatar'
import { Badge } from '../components/Badge'
import { Button } from '../components/Button'
import { BrandClocheMark } from '../components/FoodIllustrations'
import { Icon } from '../components/Icons'

export function AppLayout() {
  const { user, isAdmin, unreadCount, logout } = useAuth()
  const [sidebarOpen, setSidebarOpen] = useState(false)
  const navigate = useNavigate()

  const closeSidebar = () => setSidebarOpen(false)

  const handleLogout = () => {
    logout()
    navigate('/login', { replace: true })
  }

  const navGroups = [
    {
      label: 'Operations',
      items: [
        { to: '/', label: 'Dashboard', icon: 'dashboard', end: true },
        { to: '/cooking', label: 'Cooking Schedule', icon: 'cooking' },
        { to: '/cleaning', label: 'Cleaning Schedule', icon: 'cleaning' },
        { to: '/food', label: 'Daily Food', icon: 'food' },
      ],
    },
    ...(isAdmin
      ? [
          {
            label: 'Administration',
            items: [{ to: '/members', label: 'Members', icon: 'members' }],
          },
        ]
      : []),
    {
      label: 'Activity & Account',
      items: [
        {
          to: '/notifications',
          label: 'Notifications',
          icon: 'bell',
          badge: unreadCount > 0 ? unreadCount : null,
        },
        { to: '/history', label: 'History', icon: 'history' },
        { to: '/account/password', label: 'Change Password', icon: 'lock' },
      ],
    },
  ]

  const mobileTabs = [
    { to: '/', label: 'Home', icon: 'home', end: true },
    { to: '/cooking', label: 'Cooking', icon: 'cooking' },
    { to: '/cleaning', label: 'Cleaning', icon: 'cleaning' },
    { to: '/history', label: 'History', icon: 'history' },
    { to: '/profile', label: 'Profile', icon: 'user' },
  ]

  return (
    <div className="app-shell">
      <a className="skip-link" href="#main-content">
        Skip to content
      </a>

      <div
        className={`sidebar-backdrop ${sidebarOpen ? 'open' : ''}`}
        onClick={closeSidebar}
        aria-hidden="true"
      />

      <aside
        id="app-sidebar"
        className={`sidebar ${sidebarOpen ? 'open' : ''}`}
        aria-label="Main navigation"
      >
        <div className="sidebar-brand">
          <div className="brand-mark" aria-hidden="true">
            <BrandClocheMark size={20} />
          </div>
          <div>
            <div className="brand-name">Anandham Night Food Monitor</div>
            <div className="brand-sub">Hostel Food &amp; Duty Coordination</div>
            <span className="brand-role-pill">
              {isAdmin ? 'Admin Console' : 'Member Portal'}
            </span>
          </div>
        </div>

        <nav className="sidebar-nav">
          {navGroups.map((group) => (
            <div key={group.label}>
              <div className="nav-section-label">{group.label}</div>
              {group.items.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  onClick={closeSidebar}
                  className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
                >
                  <span className="nav-link-main">
                    <Icon name={item.icon} size={17} />
                    <span>{item.label}</span>
                  </span>
                  {item.badge !== null && item.badge !== undefined && (
                    <Badge tone="warning">{item.badge}</Badge>
                  )}
                </NavLink>
              ))}
            </div>
          ))}
        </nav>

        <div className="sidebar-footer">
          <div className="user-summary">
            <MemberAvatar
              name={user?.fullName || user?.username}
              tone={isAdmin ? 'cooking' : 'neutral'}
              size={34}
            />
            <div style={{ minWidth: 0 }}>
              <div className="user-summary-name">{user?.fullName || user?.username}</div>
              <div className="user-summary-role">
                {user?.role === 'ADMIN' ? 'Hostel Admin' : `Member · ${user?.memberCode || user?.username}`}
              </div>
            </div>
          </div>
          <Button
            variant="secondary"
            size="sm"
            onClick={handleLogout}
            style={{ width: '100%' }}
          >
            <Icon name="logout" size={15} />
            Sign Out
          </Button>
        </div>
      </aside>

      <div className="main-area">
        <header className="mobile-topbar">
          <div className="row-wrap" style={{ gap: '0.6rem' }}>
            <button
              type="button"
              className="btn btn-ghost btn-sm"
              onClick={() => setSidebarOpen((prev) => !prev)}
              aria-label="Toggle navigation menu"
              aria-expanded={sidebarOpen}
              aria-controls="app-sidebar"
            >
              <Icon name={sidebarOpen ? 'close' : 'menu'} size={20} />
            </button>
            <span style={{ fontWeight: 700, fontSize: 'var(--text-sm)' }}>
              Anandham Night Food Monitor
            </span>
          </div>
          <Badge tone={isAdmin ? 'info' : 'neutral'}>{user?.role}</Badge>
        </header>

        <header className="phone-topbar" aria-label="Mobile top bar">
          <NavLink to="/" className="phone-topbar-brand">
            <span className="phone-brand-mark" aria-hidden="true">
              <BrandClocheMark size={16} />
            </span>
            <span className="phone-brand-text">
              <span className="phone-brand-title">Anandham</span>
              <span className="phone-brand-sub">
                {isAdmin ? 'Admin Console' : 'Night Food Monitor'}
              </span>
            </span>
          </NavLink>
          <div className="phone-topbar-actions">
            <NavLink
              to="/food"
              className={({ isActive }) => `phone-icon-btn ${isActive ? 'active' : ''}`}
              aria-label="Daily Night Food"
              title="Daily Night Food"
            >
              <Icon name="food" size={19} />
            </NavLink>
            {isAdmin && (
              <NavLink
                to="/members"
                className={({ isActive }) => `phone-icon-btn ${isActive ? 'active' : ''}`}
                aria-label="Members Directory"
                title="Members Directory"
              >
                <Icon name="members" size={19} />
              </NavLink>
            )}
            <NavLink
              to="/notifications"
              className={({ isActive }) => `phone-icon-btn ${isActive ? 'active' : ''}`}
              aria-label={unreadCount > 0 ? `Notifications (${unreadCount} unread)` : 'Notifications'}
              title="Notifications"
            >
              <Icon name="bell" size={19} />
              {unreadCount > 0 && (
                <span className="phone-bell-count">{unreadCount > 9 ? '9+' : unreadCount}</span>
              )}
            </NavLink>
          </div>
        </header>

        <main id="main-content" className="main-content" tabIndex={-1}>
          <Outlet />
        </main>

        <nav className="phone-bottom-nav" aria-label="Mobile primary navigation">
          {mobileTabs.map((tab) => (
            <NavLink
              key={tab.to}
              to={tab.to}
              end={tab.end}
              className={({ isActive }) => `phone-bottom-link ${isActive ? 'active' : ''}`}
            >
              <span className="phone-bottom-icon">
                <Icon name={tab.icon} size={20} />
              </span>
              <span className="phone-bottom-label">{tab.label}</span>
            </NavLink>
          ))}
        </nav>
      </div>
    </div>
  )
}
