import { useEffect, useState } from 'react'
import { Alert } from './Alert'
import { Badge } from './Badge'
import { Button } from './Button'
import { InputField, SelectField, TextareaField } from './FormFields'
import { Modal } from './Modal'
import { formatApiError } from '../services/apiClient'
import { addDaysIso, todayIsoDate } from '../utils/date'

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
