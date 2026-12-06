import { useCallback, useEffect, useState } from 'react'
import { Alert } from '../components/Alert'
import { Badge } from '../components/Badge'
import { Button } from '../components/Button'
import { Card } from '../components/Card'
import { EmptyState } from '../components/EmptyState'
import { InputField, SelectField } from '../components/FormFields'
import { LoadingSpinner } from '../components/LoadingSpinner'
import { DataTable } from '../components/Table'
import { useAuth } from '../hooks/useAuth'
import { notificationsApi } from '../services/api'
import { formatApiError } from '../services/apiClient'
import { addDaysIso, formatDisplayDate, formatTimestamp, todayIsoDate } from '../utils/date'

function deliveryBadge(status) {
  switch (status) {
    case 'SENT':
      return <Badge tone="success">Sent</Badge>
    case 'PROVIDER_NOT_CONFIGURED':
      return <Badge tone="neutral">SMS Not Configured</Badge>
    case 'FAILED':
      return <Badge tone="danger">Failed</Badge>
    default:
      return <Badge tone="warning">{status}</Badge>
  }
}

export function NotificationsPage() {
  const { user, isAdmin, setUnreadCount } = useAuth()
  const [myNotifications, setMyNotifications] = useState([])
  const [logs, setLogs] = useState([])
  const [channelFilter, setChannelFilter] = useState('')
  const [statusFilter, setStatusFilter] = useState('')
  const [typeFilter, setTypeFilter] = useState('')
  const [reminderDate, setReminderDate] = useState(addDaysIso(todayIsoDate(), 1))
  const [loading, setLoading] = useState(true)
  const [dispatching, setDispatching] = useState(false)
  const [error, setError] = useState('')
  const [feedback, setFeedback] = useState('')

  const loadNotifications = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const [myData, logData] = await Promise.all([
        user?.memberId ? notificationsApi.my() : Promise.resolve({ unreadCount: 0, notifications: [] }),
        isAdmin
          ? notificationsApi.logs({
              channel: channelFilter || undefined,
              deliveryStatus: statusFilter || undefined,
              type: typeFilter || undefined,
            })
          : Promise.resolve([]),
      ])
      setMyNotifications(myData?.notifications || [])
      setUnreadCount(myData?.unreadCount || 0)
      if (isAdmin) {
        setLogs(logData || [])
      }
    } catch (err) {
      setError(formatApiError(err, 'Failed to load notifications'))
    } finally {
      setLoading(false)
    }
  }, [user?.memberId, isAdmin, channelFilter, statusFilter, typeFilter, setUnreadCount])

  useEffect(() => {
    loadNotifications()
  }, [loadNotifications])

  const handleMarkRead = async (id) => {
    setError('')
    try {
      await notificationsApi.markRead(id)
      await loadNotifications()
    } catch (err) {
      setError(err.message || 'Unable to mark notification as read')
    }
  }

  const handleDispatchReminders = async (event) => {
    event.preventDefault()
    setDispatching(true)
    setError('')
    setFeedback('')
    try {
      const res = await notificationsApi.dispatchReminders(reminderDate)
      setFeedback(
        `Dispatched ${res.dispatchedCount} reminder(s) for ${formatDisplayDate(res.targetDate)}.`
      )
      await loadNotifications()
    } catch (err) {
      setError(err.message || 'Unable to dispatch reminders')
    } finally {
      setDispatching(false)
    }
  }

  return (
    <div className="stack-lg">
      <div className="page-header">
        <div>
          <h1 className="page-title">Notifications</h1>
          <p className="page-subtitle">
            In-app duty alerts and SMS delivery logs
          </p>
        </div>
      </div>

      <Alert tone="error" onDismiss={() => setError('')}>
        {error}
      </Alert>
      <Alert tone="success" onDismiss={() => setFeedback('')}>
        {feedback}
      </Alert>

      {user?.memberId && (
        <Card title="My In-App Notifications" icon="bell">
          {loading ? (
            <LoadingSpinner label="Loading your notifications..." />
          ) : myNotifications.length === 0 ? (
            <EmptyState
              title="No notifications yet"
              description="Cooking, cleaning, and reminder alerts will appear here."
              illustration="bell-quiet"
            />
          ) : (
            <div className="stack-sm">
              {myNotifications.map((n) => (
                <div
                  key={n.id}
                  style={{
                    display: 'flex',
                    flexWrap: 'wrap',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    gap: '0.75rem',
                    padding: '0.85rem 1rem',
                    borderRadius: 'var(--radius-md)',
                    border: '1px solid var(--color-border)',
                    backgroundColor: n.read ? 'var(--color-surface)' : 'var(--color-primary-soft)',
                  }}
                >
                  <div className="stack-sm" style={{ gap: '0.25rem', flex: '1 1 300px' }}>
                    <div className="row-wrap" style={{ gap: '0.5rem' }}>
                      <strong>{n.title}</strong>
                      {!n.read && <Badge tone="warning">Unread</Badge>}
                      <Badge tone="neutral">{n.type}</Badge>
                    </div>
                    <p style={{ fontSize: 'var(--text-sm)', color: 'var(--color-text-secondary)' }}>
                      {n.message}
                    </p>
                    <span style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-muted)' }}>
                      {formatTimestamp(n.createdAt)}
                    </span>
                  </div>
                  {!n.read && (
                    <Button variant="secondary" size="sm" onClick={() => handleMarkRead(n.id)}>
                      Mark as Read
                    </Button>
                  )}
                </div>
              ))}
            </div>
          )}
        </Card>
      )}

      {isAdmin && (
        <>
          <Card title="Dispatch Upcoming Duty Reminders" icon="calendar">
            <form className="row-wrap" style={{ alignItems: 'end' }} onSubmit={handleDispatchReminders}>
              <InputField
                label="Target Date"
                name="reminderDate"
                type="date"
                value={reminderDate}
                onChange={(e) => setReminderDate(e.target.value)}
                required
              />
              <Button type="submit" disabled={dispatching}>
                {dispatching ? 'Dispatching...' : 'Dispatch Reminders'}
              </Button>
            </form>
          </Card>

          <Card
            title="All Notification Dispatch Logs"
            icon="bell"
            actions={
              <div className="row-wrap">
                <SelectField
                  label="Channel"
                  name="channelFilter"
                  value={channelFilter}
                  onChange={(e) => setChannelFilter(e.target.value)}
                >
                  <option value="">All Channels</option>
                  <option value="IN_APP">IN_APP</option>
                  <option value="SMS">SMS</option>
                </SelectField>
                <SelectField
                  label="Status"
                  name="statusFilter"
                  value={statusFilter}
                  onChange={(e) => setStatusFilter(e.target.value)}
                >
                  <option value="">All Statuses</option>
                  <option value="SENT">SENT</option>
                  <option value="PROVIDER_NOT_CONFIGURED">PROVIDER_NOT_CONFIGURED</option>
                  <option value="FAILED">FAILED</option>
                </SelectField>
                <SelectField
                  label="Type"
                  name="typeFilter"
                  value={typeFilter}
                  onChange={(e) => setTypeFilter(e.target.value)}
                >
                  <option value="">All Types</option>
                  <option value="COOKING_ASSIGNED">COOKING_ASSIGNED</option>
                  <option value="CLEANING_ASSIGNED">CLEANING_ASSIGNED</option>
                  <option value="ASSIGNMENT_CHANGED">ASSIGNMENT_CHANGED</option>
                  <option value="UPCOMING_REMINDER">UPCOMING_REMINDER</option>
                </SelectField>
              </div>
            }
            noPadding
          >
            {loading ? (
              <div style={{ padding: '0 1.25rem' }}>
                <LoadingSpinner label="Loading notification logs..." />
              </div>
            ) : (
              <>
                <div className="mobile-only" style={{ padding: '0.85rem' }}>
                  {logs.length === 0 ? (
                    <EmptyState
                      illustration="bell-quiet"
                      title="No notification logs match the current filter"
                    />
                  ) : (
                    <div className="mobile-feed-list">
                      {logs.map((r) => (
                        <div key={r.id} className="mobile-feed-card">
                          <div className="mobile-feed-head">
                            <div>
                              <div style={{ fontWeight: 600, fontSize: 'var(--text-sm)' }}>
                                {r.recipientName}
                              </div>
                              <div className="mono mobile-feed-meta">{r.recipientPhone}</div>
                            </div>
                            {deliveryBadge(r.deliveryStatus)}
                          </div>
                          <div className="row-wrap" style={{ gap: '0.4rem', marginTop: '0.5rem' }}>
                            <Badge tone="info">{r.channel}</Badge>
                            <Badge tone="neutral">{r.type}</Badge>
                          </div>
                          <div className="mobile-feed-meta" style={{ marginTop: '0.45rem' }}>
                            Duty: {formatDisplayDate(r.referenceDate)} · Logged {formatTimestamp(r.createdAt)}
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
                <div className="desktop-only">
                  <DataTable
                    rowKey={(r) => r.id}
                    rows={logs}
                    emptyTitle="No notification logs match the current filter"
                    emptyIllustration="bell-quiet"
                    columns={[
                      {
                        key: 'recipientName',
                        header: 'Recipient',
                        render: (r) => (
                          <div>
                            <div style={{ fontWeight: 500 }}>{r.recipientName}</div>
                            <div className="mono" style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-muted)' }}>
                              {r.recipientPhone}
                            </div>
                          </div>
                        ),
                      },
                      {
                        key: 'channel',
                        header: 'Channel',
                        render: (r) => <Badge tone="info">{r.channel}</Badge>,
                      },
                      {
                        key: 'type',
                        header: 'Type',
                        render: (r) => <Badge tone="neutral">{r.type}</Badge>,
                      },
                      {
                        key: 'deliveryStatus',
                        header: 'Delivery',
                        render: (r) => deliveryBadge(r.deliveryStatus),
                      },
                      {
                        key: 'referenceDate',
                        header: 'Duty Date',
                        render: (r) => formatDisplayDate(r.referenceDate),
                      },
                      {
                        key: 'createdAt',
                        header: 'Logged At',
                        render: (r) => formatTimestamp(r.createdAt),
                      },
                    ]}
                  />
                </div>
              </>
            )}
          </Card>
        </>
      )}
    </div>
  )
}
