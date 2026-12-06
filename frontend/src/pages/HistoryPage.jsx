import { useCallback, useEffect, useState } from 'react'
import { Alert } from '../components/Alert'
import { MemberAvatar } from '../components/Avatar'
import { Badge } from '../components/Badge'
import { Card } from '../components/Card'
import { EmptyState } from '../components/EmptyState'
import { InputField, SelectField } from '../components/FormFields'
import { LoadingSpinner } from '../components/LoadingSpinner'
import { DataTable } from '../components/Table'
import { useAuth } from '../hooks/useAuth'
import { historyApi, membersApi } from '../services/api'
import { addDaysIso, formatDisplayDate, formatTimestamp, todayIsoDate } from '../utils/date'

export function HistoryPage() {
  const { isAdmin } = useAuth()
  const [fromDate, setFromDate] = useState(addDaysIso(todayIsoDate(), -30))
  const [toDate, setToDate] = useState(addDaysIso(todayIsoDate(), 45))
  const [typeFilter, setTypeFilter] = useState('')
  const [memberIdFilter, setMemberIdFilter] = useState('')
  const [members, setMembers] = useState([])
  const [rows, setRows] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  const loadHistory = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const data = await historyApi.search({
        from: fromDate || undefined,
        to: toDate || undefined,
        type: typeFilter || undefined,
        memberId: isAdmin && memberIdFilter ? memberIdFilter : undefined,
      })
      setRows(data || [])
    } catch (err) {
      setError(err.message || 'Failed to load assignment history')
    } finally {
      setLoading(false)
    }
  }, [fromDate, toDate, typeFilter, memberIdFilter, isAdmin])

  useEffect(() => {
    loadHistory()
  }, [loadHistory])

  useEffect(() => {
    if (!isAdmin) return
    membersApi
      .list({ page: 0, size: 100 })
      .then((res) => setMembers(res?.content || []))
      .catch(() => {})
  }, [isAdmin])

  return (
    <div className="stack-lg">
      <div className="page-header">
        <div>
          <h1 className="page-title">Assignment History</h1>
          <p className="page-subtitle">
            {isAdmin
              ? 'Audit log of all cooking and cleaning assignments, reassignments, and completions'
              : 'Your personal record of cooking and cleaning responsibilities'}
          </p>
        </div>
      </div>

      <Alert tone="error" onDismiss={() => setError('')}>
        {error}
      </Alert>

      <Card>
        <div className="row-wrap">
          <InputField
            label="From"
            name="from"
            type="date"
            value={fromDate}
            onChange={(e) => setFromDate(e.target.value)}
          />
          <InputField
            label="To"
            name="to"
            type="date"
            value={toDate}
            onChange={(e) => setToDate(e.target.value)}
          />
          <SelectField
            label="Duty Type"
            name="type"
            value={typeFilter}
            onChange={(e) => setTypeFilter(e.target.value)}
          >
            <option value="">All Duties</option>
            <option value="COOKING">Cooking</option>
            <option value="CLEANING">Cleaning</option>
          </SelectField>
          {isAdmin && (
            <SelectField
              label="Member"
              name="memberId"
              value={memberIdFilter}
              onChange={(e) => setMemberIdFilter(e.target.value)}
            >
              <option value="">All Members</option>
              {members.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.fullName} ({m.memberCode})
                </option>
              ))}
            </SelectField>
          )}
        </div>
      </Card>

      <div className="mobile-only">
        {loading ? (
          <Card>
            <LoadingSpinner label="Loading history..." />
          </Card>
        ) : rows.length === 0 ? (
          <Card>
            <EmptyState
              illustration="roster"
              title="No history records match your filter"
            />
          </Card>
        ) : (
          <div className="mobile-feed-list">
            {rows.map((r) => (
              <div key={r.id} className="mobile-feed-card">
                <div className="mobile-feed-head">
                  <div className="row-wrap" style={{ gap: '0.4rem' }}>
                    <Badge tone={r.assignmentType === 'COOKING' ? 'cooking' : 'cleaning'}>
                      {r.assignmentType}
                    </Badge>
                    <Badge
                      tone={
                        r.action === 'COMPLETED'
                          ? 'success'
                          : r.action === 'REMOVED'
                          ? 'danger'
                          : r.action === 'REVERTED' || r.action === 'REGENERATED_RESET'
                          ? 'warning'
                          : 'neutral'
                      }
                    >
                      {r.action}
                    </Badge>
                  </div>
                  <span className="mobile-feed-meta">{formatDisplayDate(r.assignmentDate)}</span>
                </div>

                <div className="duty-person-main" style={{ marginTop: '0.65rem' }}>
                  <MemberAvatar
                    name={r.member?.fullName}
                    tone={r.assignmentType === 'COOKING' ? 'cooking' : 'cleaning'}
                    size={28}
                  />
                  <div>
                    <div style={{ fontWeight: 600, fontSize: 'var(--text-sm)' }}>
                      {r.member?.fullName}
                    </div>
                    <div className="mono mobile-feed-meta">
                      {r.member?.memberCode}
                      {r.performedByUsername ? ` · By ${r.performedByUsername}` : ''}
                    </div>
                  </div>
                </div>

                {(r.details || r.createdAt) && (
                  <div className="mobile-feed-meta" style={{ marginTop: '0.55rem' }}>
                    {r.details && <div>{r.details}</div>}
                    <div>{formatTimestamp(r.createdAt)}</div>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      <div className="desktop-only">
      <Card title={`Audit Entries (${rows.length})`} icon="history" noPadding>
        {loading ? (
          <div style={{ padding: '0 1.25rem' }}>
            <LoadingSpinner label="Loading history..." />
          </div>
        ) : (
          <DataTable
            rowKey={(r) => r.id}
            rows={rows}
            emptyTitle="No history records match your filter"
            emptyIllustration="roster"
            columns={[
              {
                key: 'assignmentDate',
                header: 'Duty Date',
                render: (r) => formatDisplayDate(r.assignmentDate),
              },
              {
                key: 'assignmentType',
                header: 'Type',
                render: (r) => (
                  <Badge tone={r.assignmentType === 'COOKING' ? 'cooking' : 'cleaning'}>
                    {r.assignmentType}
                  </Badge>
                ),
              },
              {
                key: 'member',
                header: 'Member',
                render: (r) => (
                  <div className="row-wrap" style={{ gap: '0.45rem' }}>
                    <MemberAvatar
                      name={r.member?.fullName}
                      tone={r.assignmentType === 'COOKING' ? 'cooking' : 'cleaning'}
                      size={26}
                    />
                    <div>
                      <span style={{ fontWeight: 500 }}>{r.member?.fullName}</span>{' '}
                      <span className="mono" style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-muted)' }}>
                        ({r.member?.memberCode})
                      </span>
                    </div>
                  </div>
                ),
              },
              {
                key: 'action',
                header: 'Action',
                render: (r) => (
                  <Badge
                    tone={
                      r.action === 'COMPLETED'
                        ? 'success'
                        : r.action === 'REMOVED'
                        ? 'danger'
                        : r.action === 'REVERTED' || r.action === 'REGENERATED_RESET'
                        ? 'warning'
                        : 'neutral'
                    }
                  >
                    {r.action}
                  </Badge>
                ),
              },
              {
                key: 'performedByUsername',
                header: 'Performed By',
                render: (r) => <span className="mono">{r.performedByUsername || '—'}</span>,
              },
              { key: 'details', header: 'Details', render: (r) => r.details || '—' },
              {
                key: 'createdAt',
                header: 'Recorded At',
                render: (r) => formatTimestamp(r.createdAt),
              },
            ]}
          />
        )}
      </Card>
      </div>
    </div>
  )
}
