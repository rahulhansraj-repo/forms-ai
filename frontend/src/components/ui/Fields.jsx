import { forwardRef, useId } from 'react';
import styles from './Fields.module.css';

function FieldFrame({ id, label, hideLabel = false, error, hint, children }) {
  return (
    <div className={styles.field}>
      <label htmlFor={id} className={hideLabel ? 'visually-hidden' : styles.label}>
        {label}
      </label>
      {children}
      {hint && !error ? (
        <p id={`${id}-hint`} className={styles.hint}>
          {hint}
        </p>
      ) : null}
      {error ? (
        <p id={`${id}-error`} className={styles.error} role="alert">
          {error}
        </p>
      ) : null}
    </div>
  );
}

function describedBy(id, error, hint) {
  if (error) {
    return `${id}-error`;
  }
  return hint ? `${id}-hint` : undefined;
}

export const TextField = forwardRef(function TextField({ label, hideLabel, error, hint, className, id, ...rest }, ref) {
  const generatedId = useId();
  const fieldId = id ?? generatedId;
  return (
    <FieldFrame id={fieldId} label={label} hideLabel={hideLabel} error={error} hint={hint}>
      <input
        {...rest}
        ref={ref}
        id={fieldId}
        className={[styles.control, className ?? ''].filter(Boolean).join(' ')}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(fieldId, error, hint)}
      />
    </FieldFrame>
  );
});

export const TextAreaField = forwardRef(function TextAreaField(
  { label, hideLabel, error, hint, className, id, ...rest },
  ref,
) {
  const generatedId = useId();
  const fieldId = id ?? generatedId;
  return (
    <FieldFrame id={fieldId} label={label} hideLabel={hideLabel} error={error} hint={hint}>
      <textarea
        {...rest}
        ref={ref}
        id={fieldId}
        className={[styles.control, styles.textarea, className ?? ''].filter(Boolean).join(' ')}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(fieldId, error, hint)}
      />
    </FieldFrame>
  );
});

export function SelectField({ label, hideLabel, error, hint, options, className, id, ...rest }) {
  const generatedId = useId();
  const fieldId = id ?? generatedId;
  return (
    <FieldFrame id={fieldId} label={label} hideLabel={hideLabel} error={error} hint={hint}>
      <select
        {...rest}
        id={fieldId}
        className={[styles.control, styles.select, className ?? ''].filter(Boolean).join(' ')}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy(fieldId, error, hint)}
      >
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
    </FieldFrame>
  );
}

export function Switch({ label, checked, onChange, description, disabled = false }) {
  const labelId = useId();
  const descriptionId = useId();
  return (
    <div className={styles.switchRow}>
      <div className={styles.switchText}>
        <span id={labelId} className={styles.switchLabel}>
          {label}
        </span>
        {description ? (
          <span id={descriptionId} className={styles.switchDescription}>
            {description}
          </span>
        ) : null}
      </div>
      <button
        type="button"
        role="switch"
        aria-checked={checked}
        aria-labelledby={labelId}
        aria-describedby={description ? descriptionId : undefined}
        disabled={disabled}
        className={styles.track}
        onClick={() => onChange(!checked)}
      >
        <span className={styles.thumb} />
      </button>
    </div>
  );
}
