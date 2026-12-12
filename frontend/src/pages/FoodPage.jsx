import { useCallback, useEffect, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { Alert } from '../components/Alert'
import { MemberAvatar } from '../components/Avatar'
import { Badge } from '../components/Badge'
import { Button } from '../components/Button'
import { Card } from '../components/Card'
import { EmptyState } from '../components/EmptyState'
import { InputField, TextareaField } from '../components/FormFields'
import { LoadingSpinner } from '../components/LoadingSpinner'
import { DataTable } from '../components/Table'
import { useAuth } from '../hooks/useAuth'
import { foodApi } from '../services/api'
import { formatApiError } from '../services/apiClient'
import { addDaysIso, formatDisplayDate, formatTimestamp, todayIsoDate } from '../utils/date'

const EMPTY_ITEM = { itemName: '', quantityOrPortion: '', notes: '' }

export function FoodPage() {
  const { user, isAdmin } = useAuth()
  const [searchParams] = useSearchParams()
  const initialDate = searchParams.get('date')
  const [selectedDate, setSelectedDate] = useState(
    initialDate && /^\d{4}-\d{2}-\d{2}$/.test(initialDate) ? initialDate : todayIsoDate()
  )
  const [record, setRecord] = useState(null)
  const [recentRecords, setRecentRecords] = useState([])
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState('')
  const [feedback, setFeedback] = useState('')

  const [mealInfo, setMealInfo] = useState('')
  const [notes, setNotes] = useState('')
  const [items, setItems] = useState([{ ...EMPTY_ITEM }])

  const loadFood = useCallback(async () => {
    setLoading(true)
    setError('')
    try {
      const [dayRecord, rangeRecords] = await Promise.all([
        foodApi.byDate(selectedDate),
        foodApi.list({
          from: addDaysIso(todayIsoDate(), -10),
          to: addDaysIso(todayIsoDate(), 7),
        }),
      ])
      setRecord(dayRecord)
      setRecentRecords(rangeRecords || [])
      setMealInfo(dayRecord?.mealInfo || '')
      setNotes(dayRecord?.notes || '')
      setItems(
        dayRecord?.items?.length > 0
          ? dayRecord.items.map((item) => ({
              itemName: item.itemName || '',
              quantityOrPortion: item.quantityOrPortion || '',
              notes: item.notes || '',
            }))
          : [{ ...EMPTY_ITEM }]
      )
    } catch (err) {
      setError(err.message || 'Failed to load food records')
    } finally {
      setLoading(false)
    }
  }, [selectedDate])

  useEffect(() => {
    loadFood()
  }, [loadFood])

  useEffect(() => {
    if (!feedback) return
    const timer = setTimeout(() => setFeedback(''), 3000)
    return () => clearTimeout(timer)
  }, [feedback])

  const isAssignedCook = Boolean(
    user?.memberId && record?.assignedCooks?.some((cook) => cook.id === user.memberId)
  )
  const canEditSelectedDate = isAdmin || isAssignedCook
  const hasSavedFoodDetails = Boolean(
    record?.mealInfo?.trim() &&
      record?.items?.length > 0 &&
      record.items.every((item) => item.itemName?.trim() && item.quantityOrPortion?.trim())
  )

  const handleItemChange = (index, field, value) => {
    setItems((prev) =>
      prev.map((item, i) => (i === index ? { ...item, [field]: value } : item))
    )
  }

  const addItemRow = () => {
    setItems((prev) => [...prev, { ...EMPTY_ITEM }])
  }

  const removeItemRow = (index) => {
    setItems((prev) => (prev.length > 1 ? prev.filter((_, i) => i !== index) : prev))
  }

  const handleSave = async (event) => {
    event.preventDefault()
    setError('')
    setFeedback('')

    const trimmedMealInfo = mealInfo.trim()
    if (!trimmedMealInfo) {
      setError('Meal Summary is required before saving.')
      return
    }

    const nonEmptyRows = items.filter(
      (item) =>
        item.itemName.trim().length > 0 ||
        item.quantityOrPortion.trim().length > 0 ||
        item.notes.trim().length > 0
    )

    if (nonEmptyRows.length === 0) {
      setError('Add at least one food item with its name and quantity/portion before saving.')
      return
    }

    const hasMissingRequiredField = nonEmptyRows.some(
      (item) => !item.itemName.trim() || !item.quantityOrPortion.trim()
    )
    if (hasMissingRequiredField) {
      setError('Item Name and Quantity / Portion are required for every food item.')
      return
    }

    const cleanedItems = nonEmptyRows.map((item) => ({
      itemName: item.itemName.trim(),
      quantityOrPortion: item.quantityOrPortion.trim(),
      notes: item.notes.trim() || null,
    }))

    setSaving(true)
    try {
      await foodApi.upsert(selectedDate, {
        mealInfo: trimmedMealInfo,
        notes: notes.trim() || null,
        items: cleanedItems,
      })
      setFeedback(`Saved night meal details for ${selectedDate}.`)
      await loadFood()
    } catch (err) {
      setError(formatApiError(err, 'Unable to save food record'))
    } finally {
      setSaving(false)
    }
  }

  return (
    <div className="stack-lg">
      <div className="page-header">
        <div>
          <h1 className="page-title">Daily Night Food</h1>
          <p className="page-subtitle">
            View planned menus and log items cooked for each evening
          </p>
        </div>
        <div className="row-wrap">
          <InputField
            name="selectedDate"
            type="date"
            value={selectedDate}
            onChange={(e) => {
              if (e.target.value) {
                setFeedback('')
                setSelectedDate(e.target.value)
              }
            }}
            aria-label="Select date"
          />
          <Button
            variant="secondary"
            onClick={() => {
              setFeedback('')
              setSelectedDate(todayIsoDate())
            }}
          >
            Today
          </Button>
        </div>
      </div>

      <Alert tone="error" onDismiss={() => setError('')}>
        {error}
      </Alert>
      <Alert tone="success" onDismiss={() => setFeedback('')}>
        {feedback}
      </Alert>

      {loading ? (
        <LoadingSpinner label="Loading meal details..." />
      ) : (
        <>
          <Card
            title={`Meal Plan · ${formatDisplayDate(selectedDate)}`}
            icon="dish"
            subtitle={
              record?.assignedCooks?.length > 0
                ? (
                  <span className="row-wrap" style={{ gap: '0.4rem', marginTop: '0.2rem' }}>
                    <span>Assigned cooks:</span>
                    {record.assignedCooks.map((c) => (
                      <span key={c.id || c.fullName} className="row-wrap" style={{ gap: '0.3rem' }}>
                        <MemberAvatar name={c.fullName} tone="cooking" size={20} />
                        <span style={{ color: 'var(--color-text)', fontWeight: 500 }}>{c.fullName}</span>
                      </span>
                    ))}
                  </span>
                )
                : 'No cooking assignment scheduled for this date'
            }
            actions={
              <Badge tone={canEditSelectedDate ? 'success' : 'neutral'}>
                {canEditSelectedDate ? 'Editable' : 'View Only'}
              </Badge>
            }
          >
            {canEditSelectedDate ? (
              <form className="stack-md" onSubmit={handleSave}>
                {isAssignedCook && !hasSavedFoodDetails && (
                  <Alert tone="warning">
                    Mandatory for your cooking duty: fill Meal Summary, Item Name, and Quantity / Portion and save before marking cooking completed.
                  </Alert>
                )}
                <InputField
                  label="Meal Summary *"
                  name="mealInfo"
                  value={mealInfo}
                  onChange={(e) => setMealInfo(e.target.value)}
                  placeholder="e.g., Chapathi & Veg Kurma"
                  maxLength={255}
                  required
                />
                <TextareaField
                  label="Preparation Notes (Optional)"
                  name="notes"
                  value={notes}
                  onChange={(e) => setNotes(e.target.value)}
                  placeholder="Serving time, dietary notes, or ingredient updates..."
                  maxLength={2000}
                />

                <div className="stack-sm">
                  <div className="row-wrap" style={{ justifyContent: 'space-between' }}>
                    <span className="field-label">Food Items *</span>
                    <Button variant="secondary" size="sm" onClick={addItemRow}>
                      + Add Item
                    </Button>
                  </div>

                  {items.map((item, idx) => (
                    <div key={idx} className="food-item-row">
                      <InputField
                        label={idx === 0 ? 'Item Name *' : undefined}
                        aria-label={`Item ${idx + 1} name`}
                        name={`itemName-${idx}`}
                        placeholder="e.g., Chapathi"
                        value={item.itemName}
                        onChange={(e) => handleItemChange(idx, 'itemName', e.target.value)}
                        maxLength={120}
                        required
                      />
                      <InputField
                        label={idx === 0 ? 'Quantity / Portion *' : undefined}
                        aria-label={`Item ${idx + 1} quantity or portion`}
                        name={`quantity-${idx}`}
                        placeholder="e.g., 45 pcs"
                        value={item.quantityOrPortion}
                        onChange={(e) => handleItemChange(idx, 'quantityOrPortion', e.target.value)}
                        maxLength={80}
                        required
                      />
                      <InputField
                        label={idx === 0 ? 'Item Notes' : undefined}
                        aria-label={`Item ${idx + 1} notes`}
                        name={`itemNotes-${idx}`}
                        placeholder="Optional note"
                        value={item.notes}
                        onChange={(e) => handleItemChange(idx, 'notes', e.target.value)}
                        maxLength={255}
                      />
                      <Button
                        variant="ghost"
                        size="sm"
                        onClick={() => removeItemRow(idx)}
                        disabled={items.length <= 1}
                      >
                        Remove
                      </Button>
                    </div>
                  ))}
                </div>

                <div className="row-wrap" style={{ justifyContent: 'space-between' }}>
                  <span className="field-hint">
                    {record?.updatedAt
                      ? `Last updated ${formatTimestamp(record.updatedAt)}${
                          record.lastUpdatedBy ? ` by ${record.lastUpdatedBy.fullName}` : ''
                        }`
                      : 'Not recorded yet'}
                  </span>
                  <Button type="submit" disabled={saving}>
                    {saving ? 'Saving...' : 'Save Daily Food'}
                  </Button>
                </div>
              </form>
            ) : (
              <div className="stack-md">
                <Alert tone="info">
                  {record?.assignedCooks?.length > 0
                    ? `View only: only the cooks assigned on this date (${record.assignedCooks.map((c) => c.fullName).join(', ')}) can add or edit food details.`
                    : 'View only: no cooks are assigned for this date yet.'}
                </Alert>
                {record?.items?.length > 0 ? (
                  <div className="stack-md">
                    {record.mealInfo && (
                      <p style={{ fontWeight: 600 }}>{record.mealInfo}</p>
                    )}
                    {record.notes && (
                      <p style={{ fontSize: 'var(--text-sm)', color: 'var(--color-text-secondary)' }}>
                        {record.notes}
                      </p>
                    )}
                    <div className="mobile-only stack-sm">
                      {record.items.map((item) => (
                        <div key={item.id || item.itemName} className="duty-person-row">
                          <div>
                            <div style={{ fontWeight: 600, fontSize: 'var(--text-sm)' }}>{item.itemName}</div>
                            {item.notes && <div className="mobile-feed-meta">{item.notes}</div>}
                          </div>
                          <span className="mobile-feed-meta">{item.quantityOrPortion || '—'}</span>
                        </div>
                      ))}
                    </div>
                    <div className="desktop-only">
                      <DataTable
                        rowKey={(item) => item.id || item.itemName}
                        rows={record.items}
                        columns={[
                          { key: 'itemName', header: 'Item' },
                          { key: 'quantityOrPortion', header: 'Quantity / Portion', render: (r) => r.quantityOrPortion || '—' },
                          { key: 'notes', header: 'Notes', render: (r) => r.notes || '—' },
                        ]}
                      />
                    </div>
                    {record?.updatedAt && (
                      <span className="field-hint">
                        Last updated {formatTimestamp(record.updatedAt)}
                        {record.lastUpdatedBy ? ` by ${record.lastUpdatedBy.fullName}` : ''}
                      </span>
                    )}
                  </div>
                ) : (
                  <EmptyState
                    title="No meal items logged for this date"
                    description={
                      record?.assignedCooks?.length > 0
                        ? 'Meal details will appear here once added by an assigned cook.'
                        : 'Only the admin or cooks assigned on this date can add or edit meal records.'
                    }
                    illustration="empty-plate"
                  />
                )}
              </div>
            )}
          </Card>

          <div className="mobile-only">
            <Card title="Recent & Upcoming Meal Logs" icon="food">
              {recentRecords.length === 0 ? (
                <EmptyState illustration="empty-plate" title="No recorded meals in the recent window" />
              ) : (
                <div className="stack-sm">
                  {recentRecords.map((r) => (
                    <button
                      key={r.id || r.assignmentDate}
                      type="button"
                      className="mobile-feed-card"
                      style={{ textAlign: 'left', width: '100%' }}
                      onClick={() => setSelectedDate(r.assignmentDate)}
                    >
                      <div className="mobile-feed-head">
                        <span style={{ fontWeight: 700, fontSize: 'var(--text-sm)' }}>
                          {formatDisplayDate(r.assignmentDate)}
                        </span>
                        <span className="mobile-feed-meta">{formatTimestamp(r.updatedAt)}</span>
                      </div>
                      <div style={{ fontWeight: 600, fontSize: 'var(--text-sm)', marginTop: '0.25rem' }}>
                        {r.mealInfo || 'Meal summary'}
                      </div>
                      <div className="mobile-feed-meta" style={{ marginTop: '0.2rem' }}>
                        {r.items
                          ?.map((i) => `${i.itemName}${i.quantityOrPortion ? ` (${i.quantityOrPortion})` : ''}`)
                          .join(', ') || 'No item breakdown'}
                      </div>
                    </button>
                  ))}
                </div>
              )}
            </Card>
          </div>

          <div className="desktop-only">
          <Card title="Recent & Upcoming Meal Logs" icon="food" noPadding>
            <DataTable
              rowKey={(r) => r.id || r.assignmentDate}
              rows={recentRecords}
              emptyTitle="No recorded meals in the recent window"
              emptyIllustration="empty-plate"
              columns={[
                {
                  key: 'assignmentDate',
                  header: 'Date',
                  render: (r) => (
                    <button
                      type="button"
                      className="btn btn-ghost btn-sm"
                      onClick={() => setSelectedDate(r.assignmentDate)}
                      style={{ paddingLeft: 0 }}
                    >
                      {formatDisplayDate(r.assignmentDate)}
                    </button>
                  ),
                },
                {
                  key: 'mealInfo',
                  header: 'Meal Info',
                  render: (r) => r.mealInfo || '—',
                },
                {
                  key: 'items',
                  header: 'Items',
                  render: (r) =>
                    r.items?.map((i) => `${i.itemName}${i.quantityOrPortion ? ` (${i.quantityOrPortion})` : ''}`).join(', ') || '—',
                },
                {
                  key: 'updatedAt',
                  header: 'Updated',
                  render: (r) => formatTimestamp(r.updatedAt),
                },
              ]}
            />
          </Card>
          </div>
        </>
      )}
    </div>
  )
}
