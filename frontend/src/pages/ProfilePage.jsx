import { Link, useNavigate } from 'react-router-dom'
import { MemberAvatar } from '../components/Avatar'
import { Badge } from '../components/Badge'
import { Button } from '../components/Button'
import { Card } from '../components/Card'
import { Icon } from '../components/Icons'
import { useAuth } from '../hooks/useAuth'

function ProfileLinkRow({ to, icon, title, subtitle, badge }) {
  return (
    <Link to={to} className="mobile-profile-link">
      <div className="mobile-profile-link-main">
        <span className="mobile-profile-link-icon" aria-hidden="true">
          <Icon name={icon} size={18} />
        </span>
        <div style={{ minWidth: 0 }}>
          <div className="mobile-profile-link-title">{title}</div>
          {subtitle && <div className="mobile-profile-link-sub">{subtitle}</div>}
        </div>
      </div>
      <div className="row-wrap" style={{ gap: '0.45rem', flexShrink: 0 }}>
        {badge}
        <Icon name="chevronRight" size={16} />
      </div>
    </Link>
  )
}

export function ProfilePage() {
  const { user, isAdmin, unreadCount, logout } = useAuth()
  const navigate = useNavigate()

  const handleLogout = () => {
    logout()
    navigate('/login', { replace: true })
  }

  return (
    <div className="stack-lg">
      <div className="page-header">
        <div>
          <h1 className="page-title">Profile &amp; Account</h1>
          <p className="page-subtitle">Your role, shortcuts, and security settings</p>
        </div>
      </div>

      <Card>
        <div className="mobile-profile-hero">
          <MemberAvatar
            name={user?.fullName || user?.username}
            tone={isAdmin ? 'cooking' : 'cleaning'}
            size={56}
          />
          <div style={{ minWidth: 0, flex: 1 }}>
            <div className="row-wrap" style={{ gap: '0.5rem' }}>
              <h2 style={{ fontSize: 'var(--text-lg)', fontWeight: 700, margin: 0 }}>
                {user?.fullName || user?.username}
              </h2>
              <Badge tone={isAdmin ? 'cooking' : 'info'}>
                {isAdmin ? 'ADMIN' : 'MEMBER'}
              </Badge>
            </div>
            <div style={{ fontSize: 'var(--text-sm)', color: 'var(--color-text-secondary)', marginTop: '0.2rem' }}>
              Username: <span className="mono">{user?.username || '—'}</span>
            </div>
            {user?.memberCode && (
              <div style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-muted)', marginTop: '0.15rem' }}>
                Member ID: <span className="mono">{user.memberCode}</span>
              </div>
            )}
          </div>
        </div>
      </Card>

      <Card title="Quick Access" icon="dish" noPadding>
        <div className="mobile-profile-list">
          <ProfileLinkRow
            to="/food"
            icon="food"
            title="Daily Night Food Log"
            subtitle="View today's meal plan or log food items"
          />
          <ProfileLinkRow
            to="/notifications"
            icon="bell"
            title="Notifications &amp; Alerts"
            subtitle={isAdmin ? 'Dispatch duty reminders & view SMS logs' : 'Check duty alerts and reminders'}
            badge={unreadCount > 0 ? <Badge tone="warning">{unreadCount} unread</Badge> : null}
          />
          <ProfileLinkRow
            to="/history"
            icon="history"
            title="Activity History"
            subtitle="Review cooking and cleaning audit feed"
          />
        </div>
      </Card>

      {isAdmin && (
        <Card title="Admin Management" icon="members" noPadding>
          <div className="mobile-profile-list">
            <ProfileLinkRow
              to="/members"
              icon="members"
              title="Members Directory"
              subtitle="Register members, logins, and rotation status"
              badge={<Badge tone="cooking">Admin</Badge>}
            />
            <ProfileLinkRow
              to="/cooking"
              icon="cooking"
              title="Cooking Schedule Controls"
              subtitle="Generate rotations, reassign cooks, or override status"
            />
            <ProfileLinkRow
              to="/cleaning"
              icon="cleaning"
              title="Cleaning Schedule Controls"
              subtitle="Generate cleaner rotations or reassign duties"
            />
          </div>
        </Card>
      )}

      <Card title="Account Settings" icon="lock" noPadding>
        <div className="mobile-profile-list">
          <ProfileLinkRow
            to="/account/password"
            icon="lock"
            title="Change Password"
            subtitle="Update your login password"
          />
        </div>
      </Card>

      <Button variant="danger" onClick={handleLogout} style={{ width: '100%' }}>
        <Icon name="logout" size={16} />
        Sign Out
      </Button>
    </div>
  )
}
