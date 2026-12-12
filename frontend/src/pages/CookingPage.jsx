import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Alert } from '../components/Alert'
import { MemberAvatar } from '../components/Avatar'
import { Badge } from '../components/Badge'
import { Button } from '../components/Button'
import { Card } from '../components/Card'
import { EmptyState } from '../components/EmptyState'
import { InputField, SelectField } from '../components/FormFields'
import { LoadingSpinner } from '../components/LoadingSpinner'
import { Modal } from '../components/Modal'
import {
  ManualCookingModal,
  StatusUpdateModal,
  assignmentStatusBadge,
} from '../components/ScheduleActionModals'
import { DataTable } from '../components/Table'
import { useAuth } from '../hooks/useAuth'
import { cookingApi, foodApi, membersApi } from '../services/api'
import { formatApiError } from '../services/apiClient'
import { addDaysIso, formatDisplayDate, formatTimestamp, todayIsoDate } from '../utils/date'

export function CookingPage() {
  const { user, isAdmin, isMember } = useAuth()
  const [myOnly, setMyOnly] = useState(false)
  const [assignments, setAssignments] = useState([])
  const [completeFoodDates, setCompleteFoodDates] = useState(() => new Set())
  const [activeMembers, setActiveMembers] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')
  const [feedback, setFeedback] = useState('')

  const [manualOpen, setManualOpen] = useState(false)
  const [manualInitialDate, setManualInitialDate] = useState('')
  const [statusTarget, setStatusTarget] = useState(null)
  const [reassignTarget, setReassignTarget] = useState(null)
  const [reassignSlot, setReassignSlot] = useState('1')
  const [reassignMemberId, setReassignMemberId] = useState('')
  const [reassignReason, setReassignReason] = useState('')
  const [reassignBusy, setReassignBusy] = useState(false)
  const [reassignError, setReassignError] = useState('')

  const loadData = useCallback(async () => {
    setError('')
    setLoading(true)
    const from = addDaysIso(todayIsoDate(), -7)
    const to = addDaysIso(todayIsoDate(), 60)
    try {
      const [data, foodList] = await Promise.all([
        myOnly && isMember
          ? cookingApi.my()
          : cookingApi.list({ from, to }),
        foodApi.list({ from, to }).catch(() => []),
      ])
      setAssignments(data || [])
      const readyDates = new Set(
        (foodList || [])
          .filter(
            (r) =>
              r?.mealInfo?.trim() &&
              r?.items?.length > 0 &&
              r.items.every((item) => item.itemName?.trim() && item.quantityOrPortion?.trim())
          )
          .map((r) => r.assignmentDate)
      )
      setCompleteFoodDates(readyDates)
    } catch (err) {
      setError(formatApiError(err, 'Failed to load cooking assignments'))
    } finally {
      setLoading(false)
    }
  }, [myOnly, isMember])

  useEffect(() => {
    loadData()
  }, [loadData])

  useEffect(() => {
    if (!isAdmin) return
    membersApi
      .list({ status: 'ACTIVE', page: 0, size: 100 })
      .then((membersPage) => setActiveMembers(membersPage?.content || []))
      .catch(() => {})
  }, [isAdmin])

  useEffect(() => {
    if (!feedback) return undefined
    const timer = setTimeout(() => setFeedback(''), 3000)
    return () => clearTimeout(timer)
  }, [feedback])

  const openManualModal = (date = '') => {
    setManualInitialDate(date || todayIsoDate())
    setManualOpen(true)
  }

  const openReassignModal = (assignment) => {
    setReassignTarget(assignment)
    setReassignSlot('1')
    const candidate = activeMembers.find(
      (m) => !assignment.cooks?.some((c) => c.member?.id === m.id)
    )
    setReassignMemberId(String(candidate?.id || ''))
    setReassignReason('')
    setReassignError('')
  }

  const handleSaveManualSingle = async (payload) => {
    await cookingApi.manual(payload)
    setFeedback(`Saved manual cooking assignment for ${payload.assignmentDate}.`)
    await loadData()
  }

  const handleSaveManualBulk = async (payload) => {
    const saved = await cookingApi.manualBulk(payload)
    setFeedback(`Saved ${saved?.length ?? payload.entries.length} cooking assignment(s).`)
    await loadData()
  }

  const handleStatusUpdate = async (id, payload) => {
    await cookingApi.updateStatus(id, payload)
    setFeedback('Cooking status updated.')
    await loadData()
  }

  const handleReassignSubmit = async (event) => {
    event.preventDefault()
    if (!reassignTarget) return
    setReassignError('')
    setReassignBusy(true)
    try {
      await cookingApi.reassign(reassignTarget.id, {
        slotOrder: Number(reassignSlot),
        newMemberId: Number(reassignMemberId),
        reason: reassignReason.trim(),
      })
      setReassignTarget(null)
      setFeedback(`Cooking assignment on ${reassignTarget.assignmentDate} reassigned.`)
      await loadData()
    } catch (err) {
      setReassignError(formatApiError(err, 'Unable to reassign cook'))
    } finally {
      setReassignBusy(false)
    }
  }

  const canUpdateAssignment = (assignment) => {
    if (isAdmin) return true
    const isAssigned = Boolean(
      user?.memberId && assignment.cooks?.some((s) => s.member?.id === user.memberId)
    )
    return isAssigned && assignment.status !== 'COMPLETED'
  }

  const eligibleReplacements = reassignTarget
    ? activeMembers.filter((m) => !reassignTarget.cooks?.some((c) => c.member?.id === m.id))
    : []

  return (
    <div className="stack-lg">
      <div className="page-header">
        <div>
          <h1 className="page-title">Cooking Schedule</h1>
          <p className="page-subtitle">
            Admin manually assigns 2 mandatory cooks (optional 3rd cook); once all assigned duties complete, the next round-robin cycle auto-continues
          </p>
        </div>
        {isAdmin && (
          <Button onClick={() => openManualModal(todayIsoDate())}>Assign Cooking Schedule</Button>
        )}
      </div>

      <Alert tone="error" onDismiss={() => setError('')}>
        {error}
      </Alert>
      <Alert tone="success" onDismiss={() => setFeedback('')}>
        {feedback}
      </Alert>

      {isMember && (
        <div className="mobile-only">
          <Card>
            <label className="row-wrap" style={{ fontSize: 'var(--text-sm)', cursor: 'pointer' }}>
              <input
                type="checkbox"
                checked={myOnly}
                onChange={(e) => setMyOnly(e.target.checked)}
              />
              <span>Show only my cooking duties</span>
            </label>
          </Card>
        </div>
      )}

      <div className="mobile-only">
        {loading ? (
          <Card>
            <LoadingSpinner label="Loading cooking schedule..." />
          </Card>
        ) : assignments.length === 0 ? (
          <Card>
            <EmptyState
              illustration="cooking-pot"
              title="No cooking assignments in this range"
              description={
                isAdmin
                  ? 'Tap "Assign Cooking Schedule" to assign cooks manually.'
                  : 'No cooking shifts found for the selected filter.'
              }
            />
          </Card>
        ) : (
          <div className="mobile-feed-list">
            {assignments.map((r) => {
              const isToday = r.assignmentDate === todayIsoDate()
              const isUpcoming = r.assignmentDate > todayIsoDate() && r.status === 'PENDING'
              return (
                <div
                  key={r.id}
                  className={`mobile-feed-card ${isToday ? 'mobile-feed-card-today' : ''}`}
                >
                  <div className="mobile-feed-head">
                    <div>
                      <div className="row-wrap" style={{ gap: '0.4rem' }}>
                        <span style={{ fontWeight: 700, fontSize: 'var(--text-base)' }}>
                          {formatDisplayDate(r.assignmentDate)}
                        </span>
                        {isToday && <Badge tone="cooking">Today</Badge>}
                        {isUpcoming && <Badge tone="neutral">Upcoming</Badge>}
                      </div>
                      <div className="mono mobile-feed-meta">{r.assignmentDate}</div>
                    </div>
                    {assignmentStatusBadge(r.status)}
                  </div>

                  <div className="stack-sm" style={{ marginTop: '0.7rem' }}>
                    {r.cooks.map((slot) => (
                      <div key={slot.slotOrder} className="duty-person-row">
                        <div className="duty-person-main">
                          <MemberAvatar name={slot.member?.fullName} tone="cooking" size={28} />
                          <div>
                            <div style={{ fontWeight: 600, fontSize: 'var(--text-sm)' }}>
                              {slot.member?.fullName}
                            </div>
                            <div className="mono mobile-feed-meta">{slot.member?.memberCode}</div>
                          </div>
                        </div>
                        <Badge tone="cooking">#{slot.slotOrder}</Badge>
                      </div>
                    ))}
                  </div>

                  {(r.notes || r.completedAt) && (
                    <div className="mobile-feed-meta" style={{ marginTop: '0.6rem' }}>
                      {r.notes && <div>Note: {r.notes}</div>}
                      {r.completedAt && <div>Completed: {formatTimestamp(r.completedAt)}</div>}
                    </div>
                  )}

                  {(canUpdateAssignment(r) || isAdmin) && (
                    <div className="mobile-feed-actions">
                      {canUpdateAssignment(r) &&
                        (isAdmin || completeFoodDates.has(r.assignmentDate) ? (
                          <Button
                            variant={isAdmin ? 'secondary' : 'primary'}
                            size="sm"
                            onClick={() => setStatusTarget(r)}
                          >
                            {isAdmin ? 'Update Status' : 'Mark Completed'}
                          </Button>
                        ) : (
                          <Link to={`/food?date=${r.assignmentDate}`} className="btn btn-primary btn-sm">
                            Fill Daily Food First
                          </Link>
                        ))}
                      {isAdmin && r.status === 'PENDING' && (
                        <Button variant="ghost" size="sm" onClick={() => openManualModal(r.assignmentDate)}>
                          Edit Cooks
                        </Button>
                      )}
                      {isAdmin && (
                        <Button variant="ghost" size="sm" onClick={() => openReassignModal(r)}>
                          Reassign Cook
                        </Button>
                      )}
                    </div>
                  )}
                </div>
              )
            })}
          </div>
        )}
      </div>

      <div className="desktop-only">
      <Card
        title="Scheduled Nights"
        icon="cooking"
        actions={
          isMember ? (
            <label className="row-wrap" style={{ fontSize: 'var(--text-sm)', cursor: 'pointer' }}>
              <input
                type="checkbox"
                checked={myOnly}
                onChange={(e) => setMyOnly(e.target.checked)}
              />
              <span>Show only my cooking duties</span>
            </label>
          ) : undefined
        }
        noPadding
      >
        {loading ? (
          <div style={{ padding: '0 1.25rem' }}>
            <LoadingSpinner label="Loading cooking schedule..." />
          </div>
        ) : (
          <DataTable
            rowKey={(r) => r.id}
            rows={assignments}
            emptyTitle="No cooking assignments in this range"
            emptyDescription={
              isAdmin
                ? 'Click "Assign Cooking Schedule" to assign cooks manually.'
                : 'No cooking shifts found for the selected filter.'
            }
            emptyIllustration="cooking-pot"
            columns={[
              {
                key: 'assignmentDate',
                header: 'Date',
                render: (r) => (
                  <div className="stack-sm" style={{ gap: '0.2rem' }}>
                    <div className="row-wrap" style={{ gap: '0.4rem' }}>
                      <span style={{ fontWeight: 600 }}>{formatDisplayDate(r.assignmentDate)}</span>
                      {r.assignmentDate === todayIsoDate() && <Badge tone="cooking">Today</Badge>}
                    </div>
                    <div className="mono" style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-muted)' }}>
                      {r.assignmentDate}
                    </div>
                  </div>
                ),
              },
              {
                key: 'cooks',
                header: 'Assigned Cooks',
                render: (r) => (
                  <div className="stack-sm" style={{ gap: '0.35rem' }}>
                    {r.cooks.map((slot) => (
                      <div key={slot.slotOrder} className="row-wrap" style={{ gap: '0.45rem' }}>
                        <MemberAvatar name={slot.member?.fullName} tone="cooking" size={26} />
                        <Badge tone="cooking">#{slot.slotOrder}</Badge>
                        <span style={{ fontWeight: 500 }}>{slot.member?.fullName}</span>
                        <span className="mono" style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-muted)' }}>
                          ({slot.member?.memberCode})
                        </span>
                      </div>
                    ))}
                  </div>
                ),
              },
              {
                key: 'status',
                header: 'Status',
                render: (r) => (
                  <div className="stack-sm" style={{ gap: '0.25rem' }}>
                    <div>{assignmentStatusBadge(r.status)}</div>
                    {r.completedAt && (
                      <span style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-muted)' }}>
                        {formatTimestamp(r.completedAt)}
                      </span>
                    )}
                  </div>
                ),
              },
              {
                key: 'notes',
                header: 'Notes',
                render: (r) => r.notes || '—',
              },
              {
                key: 'actions',
                header: 'Actions',
                render: (r) => (
                  <div className="row-wrap">
                    {canUpdateAssignment(r) &&
                      (isAdmin || completeFoodDates.has(r.assignmentDate) ? (
                        <Button
                          variant={isAdmin ? 'secondary' : 'primary'}
                          size="sm"
                          onClick={() => setStatusTarget(r)}
                        >
                          {isAdmin ? 'Update Status' : 'Mark Completed'}
                        </Button>
                      ) : (
                        <Link to={`/food?date=${r.assignmentDate}`} className="btn btn-primary btn-sm">
                          Fill Daily Food First
                        </Link>
                      ))}
                    {isAdmin && r.status === 'PENDING' && (
                      <Button variant="ghost" size="sm" onClick={() => openManualModal(r.assignmentDate)}>
                        Edit Cooks
                      </Button>
                    )}
                    {isAdmin && (
                      <Button variant="ghost" size="sm" onClick={() => openReassignModal(r)}>
                        Reassign Cook
                      </Button>
                    )}
                  </div>
                ),
              },
            ]}
          />
        )}
      </Card>
      </div>

      <ManualCookingModal
        open={manualOpen}
        initialDate={manualInitialDate}
        activeMembers={activeMembers}
        existingAssignments={assignments}
        onClose={() => setManualOpen(false)}
        onSaveSingle={handleSaveManualSingle}
        onSaveBulk={handleSaveManualBulk}
      />

      <StatusUpdateModal
        assignment={statusTarget}
        label="Cooking"
        isAdmin={isAdmin}
        onClose={() => setStatusTarget(null)}
        onSubmit={handleStatusUpdate}
      />

      <Modal
        open={Boolean(reassignTarget)}
        title={`Reassign Cook (${reassignTarget?.assignmentDate || ''})`}
        onClose={() => setReassignTarget(null)}
        footer={
          <>
            <Button variant="secondary" onClick={() => setReassignTarget(null)} disabled={reassignBusy}>
              Cancel
            </Button>
            <Button type="submit" form="reassign-cook-form" disabled={reassignBusy}>
              {reassignBusy ? 'Saving...' : 'Confirm Reassignment'}
            </Button>
          </>
        }
      >
        <form id="reassign-cook-form" className="stack-md" onSubmit={handleReassignSubmit}>
          <Alert tone="error">{reassignError}</Alert>
          <SelectField
            label="Cooking Slot to Replace"
            name="slotOrder"
            value={reassignSlot}
            onChange={(e) => setReassignSlot(e.target.value)}
          >
            {reassignTarget?.cooks?.map((slot) => (
              <option key={slot.slotOrder} value={slot.slotOrder}>
                Slot {slot.slotOrder}: {slot.member?.fullName} ({slot.member?.memberCode})
              </option>
            ))}
          </SelectField>
          <SelectField
            label="Replacement Active Member"
            name="newMemberId"
            value={reassignMemberId}
            onChange={(e) => setReassignMemberId(e.target.value)}
            required
          >
            <option value="">Select member...</option>
            {eligibleReplacements.map((m) => (
              <option key={m.id} value={m.id}>
                {m.fullName} ({m.memberCode})
              </option>
            ))}
          </SelectField>
          <InputField
            label="Reason"
            name="reason"
            value={reassignReason}
            onChange={(e) => setReassignReason(e.target.value)}
            placeholder="e.g., Exam schedule or leave"
            hint="Recorded in audit history with your admin username and timestamp."
            maxLength={250}
            required
          />
        </form>
      </Modal>
    </div>
  )
}
