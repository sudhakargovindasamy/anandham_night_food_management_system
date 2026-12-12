import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { Alert } from './Alert'
import { Badge } from './Badge'
import { Button } from './Button'
import { InputField, SelectField, TextareaField } from './FormFields'
import { Modal } from './Modal'
import { formatApiError } from '../services/apiClient'
import { addDaysIso, formatDisplayDate, todayIsoDate } from '../utils/date'

export function assignmentStatusBadge(status) {
  if (status === 'COMPLETED') {
    return <Badge tone="success">Completed</Badge>
  }
  if (status === 'REMOVED') {
    return <Badge tone="neutral">Removed</Badge>
  }
  return <Badge tone="warning">Pending</Badge>
}

export function GenerateScheduleModal({
  open,
  title,
  overlapHint,
  onClose,
  onGenerate,
}) {
  const [startDate, setStartDate] = useState(todayIsoDate())
  const [endDate, setEndDate] = useState(addDaysIso(todayIsoDate(), 6))
  const [allowSameDayOverlap, setAllowSameDayOverlap] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    if (open) {
      setError('')
    }
  }, [open])

  const handleSubmit = async (event) => {
    event.preventDefault()
    setError('')
    setSubmitting(true)
    try {
      await onGenerate({ startDate, endDate, allowSameDayOverlap })
      onClose()
    } catch (err) {
      setError(formatApiError(err, 'Unable to generate schedule'))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Modal
      open={open}
      title={title}
      onClose={onClose}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button type="submit" form="generate-schedule-form" disabled={submitting}>
            {submitting ? 'Generating...' : 'Generate Schedule'}
          </Button>
        </>
      }
    >
      <form id="generate-schedule-form" className="stack-md" onSubmit={handleSubmit}>
        <Alert tone="error">{error}</Alert>
        <div className="grid-two-col">
          <InputField
            label="Start Date"
            name="startDate"
            type="date"
            value={startDate}
            onChange={(e) => setStartDate(e.target.value)}
            required
          />
          <InputField
            label="End Date"
            name="endDate"
            type="date"
            value={endDate}
            onChange={(e) => setEndDate(e.target.value)}
            required
          />
        </div>
        <label className="row-wrap" style={{ fontSize: 'var(--text-sm)', cursor: 'pointer' }}>
          <input
            type="checkbox"
            checked={allowSameDayOverlap}
            onChange={(e) => setAllowSameDayOverlap(e.target.checked)}
          />
          <span>Allow same-day cooking/cleaning overlap if eligible non-overlapping members are unavailable</span>
        </label>
        {overlapHint && <p className="field-hint">{overlapHint}</p>}
      </form>
    </Modal>
  )
}

export function StatusUpdateModal({
  assignment,
  label,
  isAdmin = false,
  onClose,
  onSubmit,
}) {
  const getInitialStatus = (item) => {
    if (!item) return 'COMPLETED'
    if (!isAdmin) return 'COMPLETED'
    return item.status === 'COMPLETED' ? 'PENDING' : 'COMPLETED'
  }

  const [status, setStatus] = useState(getInitialStatus(assignment))
  const [notes, setNotes] = useState(assignment?.notes || '')
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')

  useEffect(() => {
    if (assignment) {
      setStatus(isAdmin && assignment.status === 'COMPLETED' ? 'PENDING' : 'COMPLETED')
      setNotes(assignment.notes || '')
      setError('')
    }
  }, [assignment, isAdmin])

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (!assignment) return
    setError('')
    setSubmitting(true)
    try {
      await onSubmit(assignment.id, { status, notes })
      onClose()
    } catch (err) {
      setError(formatApiError(err, 'Unable to update status'))
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <Modal
      open={Boolean(assignment)}
      title={
        isAdmin && assignment?.status === 'COMPLETED'
          ? `Admin Status Override · ${label} (${assignment?.assignmentDate || ''})`
          : `Mark ${label} Completed (${assignment?.assignmentDate || ''})`
      }
      onClose={onClose}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button type="submit" form="status-update-form" disabled={submitting}>
            {submitting ? 'Saving...' : isAdmin ? 'Save Status' : 'Mark Completed'}
          </Button>
        </>
      }
    >
      <form id="status-update-form" className="stack-md" onSubmit={handleSubmit}>
        <Alert tone="error">{error}</Alert>
        {error && error.includes('Daily Food') && assignment?.assignmentDate && (
          <div>
            <Link to={`/food?date=${assignment.assignmentDate}`} className="btn btn-secondary btn-sm" onClick={onClose}>
              Go to Daily Food ({assignment.assignmentDate})
            </Link>
          </div>
        )}
        {isAdmin ? (
          <SelectField
            label="Completion Status"
            name="status"
            value={status}
            onChange={(e) => setStatus(e.target.value)}
          >
            <option value="COMPLETED">Completed</option>
            <option value="PENDING">Pending (Reverse Completion)</option>
          </SelectField>
        ) : (
          <p className="field-hint">
            Once marked completed, only an admin can reverse or modify this task.
          </p>
        )}
        <TextareaField
          label="Notes (optional)"
          name="notes"
          value={notes}
          onChange={(e) => setNotes(e.target.value)}
          placeholder="Add any handover or completion note..."
          maxLength={250}
        />
      </form>
    </Modal>
  )
}

function slotsToMemberIds(cooks = []) {
  return [
    String(cooks[0]?.member?.id || ''),
    String(cooks[1]?.member?.id || ''),
    String(cooks[2]?.member?.id || ''),
  ]
}

function buildManualDayRows(startDate, daysCount, existingAssignments) {
  const byDate = new Map((existingAssignments || []).map((a) => [a.assignmentDate, a]))
  const rows = []
  for (let i = 0; i < daysCount; i += 1) {
    const date = addDaysIso(startDate, i)
    const existing = byDate.get(date)
    rows.push({
      assignmentDate: date,
      existingStatus: existing?.status || null,
      cooks: existing ? slotsToMemberIds(existing.cooks) : ['', '', ''],
      notes: existing?.notes || '',
    })
  }
  return rows
}

function parseUniqueCookIds(slotValues, dateLabel) {
  const [cook1, cook2, cook3] = slotValues
  if (!cook1 || !cook2) {
    return {
      error: `Select both Cook #1 and Cook #2 (2 cooks mandatory, 3rd cook optional) for ${dateLabel}.`,
      ids: [],
    }
  }
  const selectedIds = [cook1, cook2, cook3].filter(Boolean).map(Number)
  if (new Set(selectedIds).size !== selectedIds.length) {
    return { error: `Cannot assign the same member more than once on ${dateLabel}.`, ids: [] }
  }
  return { error: '', ids: selectedIds }
}

export function ManualCookingModal({
  open,
  initialDate = '',
  activeMembers = [],
  existingAssignments = [],
  onClose,
  onSaveSingle,
  onSaveBulk,
}) {
  const hasOddRemainder = activeMembers.length >= 2 && activeMembers.length % 2 !== 0
  const autoDays = activeMembers.length >= 2 ? Math.ceil(activeMembers.length / 2) : 0
  const [mode, setMode] = useState('single')
  const [singleDate, setSingleDate] = useState(todayIsoDate())
  const [singleCooks, setSingleCooks] = useState(['', '', ''])
  const [singleNotes, setSingleNotes] = useState('')

  const [bulkStartDate, setBulkStartDate] = useState(todayIsoDate())
  const [bulkRows, setBulkRows] = useState([])

  const [allowSameDayOverlap, setAllowSameDayOverlap] = useState(false)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState('')

  const applySinglePrefill = (targetDate) => {
    const existing = existingAssignments.find((a) => a.assignmentDate === targetDate)
    if (existing) {
      setSingleCooks(slotsToMemberIds(existing.cooks))
      setSingleNotes(existing.notes || '')
    } else {
      setSingleCooks(['', '', ''])
      setSingleNotes('')
    }
  }

  useEffect(() => {
    if (!open) return
    const targetDate = initialDate || todayIsoDate()
    setMode('single')
    setSingleDate(targetDate)
    applySinglePrefill(targetDate)
    setBulkStartDate(targetDate)
    setBulkRows(buildManualDayRows(targetDate, autoDays, existingAssignments))
    setAllowSameDayOverlap(false)
    setError('')
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, initialDate, autoDays])

  const existingForSingle = existingAssignments.find((a) => a.assignmentDate === singleDate)
  const singleCompleted = existingForSingle?.status === 'COMPLETED'

  const handleSingleDateChange = (nextDate) => {
    setSingleDate(nextDate)
    applySinglePrefill(nextDate)
    setError('')
  }

  const handleBulkStartChange = (nextStart) => {
    setBulkStartDate(nextStart)
    setBulkRows(buildManualDayRows(nextStart, autoDays, existingAssignments))
    setError('')
  }

  const handleBulkCookChange = (rowIndex, slotIdx, value) => {
    setBulkRows((prev) =>
      prev.map((row, idx) => {
        if (idx !== rowIndex) return row
        const nextCooks = [...row.cooks]
        nextCooks[slotIdx] = value
        return { ...row, cooks: nextCooks }
      })
    )
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    setError('')

    if (mode === 'single') {
      if (!singleDate) {
        setError('Select an assignment date.')
        return
      }
      if (singleCompleted) {
        setError('Completed cooking duties cannot be overwritten. Revert status to PENDING first.')
        return
      }
      const { error: cookErr, ids } = parseUniqueCookIds(singleCooks, singleDate)
      if (cookErr) {
        setError(cookErr)
        return
      }
      setSubmitting(true)
      try {
        await onSaveSingle({
          assignmentDate: singleDate,
          memberIds: ids,
          allowSameDayOverlap,
          notes: singleNotes.trim() || null,
        })
        onClose()
      } catch (err) {
        setError(formatApiError(err, 'Unable to save cooking assignment'))
      } finally {
        setSubmitting(false)
      }
      return
    }

    const entries = []
    for (const row of bulkRows) {
      if (row.existingStatus === 'COMPLETED') continue
      if (!row.cooks.some(Boolean)) continue
      const { error: rowErr, ids } = parseUniqueCookIds(row.cooks, row.assignmentDate)
      if (rowErr) {
        setError(rowErr)
        return
      }
      entries.push({
        assignmentDate: row.assignmentDate,
        memberIds: ids,
        allowSameDayOverlap,
        notes: row.notes?.trim() || null,
      })
    }

    if (entries.length === 0) {
      setError('Select cooks for at least one editable date before saving.')
      return
    }

    setSubmitting(true)
    try {
      await onSaveBulk({ entries })
      onClose()
    } catch (err) {
      setError(formatApiError(err, 'Unable to save multi-day cooking schedule'))
    } finally {
      setSubmitting(false)
    }
  }

  const renderCookOptions = () =>
    activeMembers.map((m) => (
      <option key={m.id} value={m.id}>
        {m.fullName} ({m.memberCode})
      </option>
    ))

  return (
    <Modal
      open={open}
      title="Manual Cooking Schedule Assignment"
      panelClassName="modal-panel-wide"
      onClose={onClose}
      footer={
        <>
          <Button variant="secondary" onClick={onClose} disabled={submitting}>
            Cancel
          </Button>
          <Button
            type="submit"
            form="manual-cooking-form"
            disabled={submitting || (mode === 'single' && singleCompleted) || (mode === 'bulk' && autoDays === 0)}
          >
            {submitting
              ? 'Saving...'
              : mode === 'single'
              ? existingForSingle?.status === 'PENDING'
                ? 'Update Cooks'
                : 'Assign Cooks'
              : 'Save Multi-Day Schedule'}
          </Button>
        </>
      }
    >
      <form id="manual-cooking-form" className="stack-md" noValidate onSubmit={handleSubmit}>
        <Alert tone="error">{error}</Alert>

        <div className="start-option-grid" role="tablist" aria-label="Assignment mode">
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'single'}
            className={`start-option-card ${mode === 'single' ? 'selected' : ''}`}
            onClick={() => {
              setMode('single')
              setError('')
            }}
            disabled={submitting}
          >
            <span style={{ fontWeight: 700, fontSize: 'var(--text-sm)' }}>Single Date</span>
            <span className="mobile-feed-meta">2 cooks mandatory · 3rd cook optional</span>
          </button>

          <button
            type="button"
            role="tab"
            aria-selected={mode === 'bulk'}
            className={`start-option-card ${mode === 'bulk' ? 'selected' : ''}`}
            onClick={() => {
              setMode('bulk')
              setError('')
            }}
            disabled={submitting}
          >
            <span style={{ fontWeight: 700, fontSize: 'var(--text-sm)' }}>Multi-Day Schedule</span>
            <span className="mobile-feed-meta">
              Auto {autoDays} day{autoDays === 1 ? '' : 's'} ({activeMembers.length} ÷ 2{hasOddRemainder ? ' + 1 optional' : ''})
            </span>
          </button>
        </div>

        {mode === 'single' ? (
          <>
            <InputField
              label="Cooking Date"
              name="assignmentDate"
              type="date"
              value={singleDate}
              onChange={(e) => handleSingleDateChange(e.target.value)}
              required
            />

            {existingForSingle?.status === 'PENDING' && (
              <Alert tone="info">
                Pending cooking schedule exists on {formatDisplayDate(singleDate)} — saving will update its cooks.
              </Alert>
            )}
            {singleCompleted && (
              <Alert tone="warning">
                {formatDisplayDate(singleDate)} is already Completed. Revert its status to Pending first before editing.
              </Alert>
            )}

            <div className="manual-cooks-grid">
              {[0, 1, 2].map((slotIdx) => (
                <SelectField
                  key={slotIdx}
                  label={slotIdx < 2 ? `Cook #${slotIdx + 1} *` : 'Cook #3 (Optional)'}
                  name={`singleCook${slotIdx + 1}`}
                  value={singleCooks[slotIdx]}
                  disabled={singleCompleted || submitting}
                  onChange={(e) => {
                    const next = [...singleCooks]
                    next[slotIdx] = e.target.value
                    setSingleCooks(next)
                  }}
                >
                  <option value="">{slotIdx < 2 ? 'Select member...' : 'None (2 cooks)'}</option>
                  {renderCookOptions()}
                </SelectField>
              ))}
            </div>

            <InputField
              label="Notes (optional)"
              name="manualNotes"
              value={singleNotes}
              onChange={(e) => setSingleNotes(e.target.value)}
              placeholder="e.g., Festival dinner shift"
              disabled={singleCompleted || submitting}
              maxLength={500}
            />
          </>
        ) : (
          <div className="stack-md">
            <div className="grid-two-col" style={{ alignItems: 'end' }}>
              <InputField
                label="Start Date"
                name="bulkStartDate"
                type="date"
                value={bulkStartDate}
                onChange={(e) => handleBulkStartChange(e.target.value)}
                disabled={submitting}
              />
              <div className="manual-day-card" style={{ padding: '0.55rem 0.75rem' }}>
                <div className="row-wrap" style={{ justifyContent: 'space-between' }}>
                  <span style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-muted)' }}>
                    Auto Schedule Days
                  </span>
                  <Badge tone="cooking">
                    {autoDays} Day{autoDays === 1 ? '' : 's'}
                  </Badge>
                </div>
                <span style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-secondary)', fontWeight: 500 }}>
                  {autoDays > 0
                    ? `${formatDisplayDate(bulkStartDate)} to ${formatDisplayDate(addDaysIso(bulkStartDate, autoDays - 1))}`
                    : 'At least 2 active members are required'}
                </span>
              </div>
            </div>

            <p className="field-hint">
              {hasOddRemainder
                ? `${activeMembers.length} active members ÷ 2 leaves 1 odd member, so 1 extra optional day is included (2 mandatory cooks per day if filled; leave blank to skip).`
                : `Auto days = ${activeMembers.length} active members ÷ 2 (2 mandatory cooks per day, optional 3rd cook). Dates left blank are skipped.`}
            </p>

            <div className="stack-sm">
              {bulkRows.map((row, rowIdx) => {
                const isCompleted = row.existingStatus === 'COMPLETED'
                const isOptionalOddDay = hasOddRemainder && rowIdx === bulkRows.length - 1
                return (
                  <div key={row.assignmentDate} className="manual-day-card">
                    <div className="row-wrap" style={{ justifyContent: 'space-between' }}>
                      <div>
                        <span style={{ fontWeight: 600, fontSize: 'var(--text-sm)' }}>
                          {formatDisplayDate(row.assignmentDate)}
                        </span>{' '}
                        <span className="mono" style={{ fontSize: 'var(--text-xs)', color: 'var(--color-text-muted)' }}>
                          ({row.assignmentDate})
                        </span>
                      </div>
                      <div className="row-wrap" style={{ gap: '0.35rem' }}>
                        {isOptionalOddDay && !isCompleted && (
                          <Badge tone="info">Extra Day (Optional)</Badge>
                        )}
                        {row.existingStatus === 'COMPLETED' ? (
                          <Badge tone="success">Completed (Locked)</Badge>
                        ) : row.existingStatus === 'PENDING' ? (
                          <Badge tone="warning">Pending (Will Update)</Badge>
                        ) : (
                          <Badge tone="neutral">New</Badge>
                        )}
                      </div>
                    </div>
                    <div className="manual-cooks-grid">
                      {[0, 1, 2].map((slotIdx) => (
                        <SelectField
                          key={slotIdx}
                          label={slotIdx < 2 ? `Cook #${slotIdx + 1} *` : 'Cook #3 (Opt.)'}
                          name={`bulk_${row.assignmentDate}_${slotIdx}`}
                          value={row.cooks[slotIdx]}
                          disabled={isCompleted || submitting}
                          onChange={(e) => handleBulkCookChange(rowIdx, slotIdx, e.target.value)}
                        >
                          <option value="">{slotIdx < 2 ? 'Select cook...' : 'None (2 cooks)'}</option>
                          {renderCookOptions()}
                        </SelectField>
                      ))}
                    </div>
                  </div>
                )
              })}
            </div>
          </div>
        )}

        <label className="row-wrap" style={{ fontSize: 'var(--text-sm)', cursor: 'pointer' }}>
          <input
            type="checkbox"
            checked={allowSameDayOverlap}
            onChange={(e) => setAllowSameDayOverlap(e.target.checked)}
            disabled={submitting}
          />
          <span>Allow same-day overlap with kitchen cleaner if needed</span>
        </label>
      </form>
    </Modal>
  )
}
