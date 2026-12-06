import { useId } from 'react'

export function InputField({ label, id, error, hint, className = '', ...props }) {
  const generatedId = useId()
  const inputId = id || props.name || generatedId
  const describedBy = error
    ? `${inputId}-error`
    : hint
      ? `${inputId}-hint`
      : undefined

  return (
    <div className="field">
      {label && (
        <label className="field-label" htmlFor={inputId}>
          {label}
        </label>
      )}
      <input
        id={inputId}
        className={`input ${error ? 'input-error' : ''} ${className}`.trim()}
        aria-invalid={error ? 'true' : undefined}
        aria-describedby={describedBy}
        {...props}
      />
      {hint && !error && (
        <span id={`${inputId}-hint`} className="field-hint">
          {hint}
        </span>
      )}
      {error && (
        <span id={`${inputId}-error`} className="field-error" role="alert">
          {error}
        </span>
      )}
    </div>
  )
}

export function SelectField({ label, id, error, hint, children, className = '', ...props }) {
  const generatedId = useId()
  const selectId = id || props.name || generatedId
  const describedBy = error
    ? `${selectId}-error`
    : hint
      ? `${selectId}-hint`
      : undefined

  return (
    <div className="field">
      {label && (
        <label className="field-label" htmlFor={selectId}>
          {label}
        </label>
      )}
      <select
        id={selectId}
        className={`select ${error ? 'input-error' : ''} ${className}`.trim()}
        aria-invalid={error ? 'true' : undefined}
        aria-describedby={describedBy}
        {...props}
      >
        {children}
      </select>
      {hint && !error && (
        <span id={`${selectId}-hint`} className="field-hint">
          {hint}
        </span>
      )}
      {error && (
        <span id={`${selectId}-error`} className="field-error" role="alert">
          {error}
        </span>
      )}
    </div>
  )
}

export function TextareaField({ label, id, error, hint, className = '', ...props }) {
  const generatedId = useId()
  const textareaId = id || props.name || generatedId
  const describedBy = error
    ? `${textareaId}-error`
    : hint
      ? `${textareaId}-hint`
      : undefined

  return (
    <div className="field">
      {label && (
        <label className="field-label" htmlFor={textareaId}>
          {label}
        </label>
      )}
      <textarea
        id={textareaId}
        className={`textarea ${error ? 'input-error' : ''} ${className}`.trim()}
        aria-invalid={error ? 'true' : undefined}
        aria-describedby={describedBy}
        {...props}
      />
      {hint && !error && (
        <span id={`${textareaId}-hint`} className="field-hint">
          {hint}
        </span>
      )}
      {error && (
        <span id={`${textareaId}-error`} className="field-error" role="alert">
          {error}
        </span>
      )}
    </div>
  )
}
