import { FORM_LIMITS } from '../../utils/formSchema';
import { Button, IconButton } from '../ui/Button';
import { SelectField } from '../ui/Fields';
import { Icon } from '../ui/Icon';
import { EditableText } from './EditableText';
import styles from './FormEditor.module.css';

function nextOptionLabel(options) {
  const taken = new Set(options.map((option) => option.toLowerCase()));
  let number = options.length + 1;
  while (taken.has(`option ${number}`)) {
    number += 1;
  }
  return `Option ${number}`;
}

export function OptionsEditor({ questionTitle, options, disabled, onCommit }) {
  const replace = (index, value) => {
    const next = [...options];
    if (value.length === 0) {
      next.splice(index, 1);
    } else {
      next[index] = value;
    }
    if (next.length > 0) {
      onCommit(next);
    }
  };

  return (
    <fieldset className={styles.options} disabled={disabled}>
      <legend className="visually-hidden">Options for {questionTitle}</legend>
      <ul className={styles.optionList}>
        {options.map((option, index) => (
          <li key={`${index}-${option}`} className={styles.optionRow}>
            <span className={styles.optionMarker} aria-hidden="true" />
            <EditableText
              label={`Option ${index + 1}`}
              hideLabel
              value={option}
              onCommit={(value) => replace(index, value)}
              maxLength={FORM_LIMITS.optionMaxLength}
            />
            <IconButton
              icon="close"
              label={`Remove option ${option}`}
              iconSize={16}
              disabled={options.length <= 1}
              onClick={() => onCommit(options.filter((_option, position) => position !== index))}
            />
          </li>
        ))}
      </ul>
      <Button
        variant="ghost"
        size="sm"
        icon={<Icon name="plus" size={16} />}
        disabled={options.length >= FORM_LIMITS.maxOptions}
        onClick={() => onCommit([...options, nextOptionLabel(options)])}
      >
        Add option
      </Button>
    </fieldset>
  );
}

const SCALE_UPPER_BOUNDS = Array.from({ length: FORM_LIMITS.scaleMaxUpperBound - 1 }, (_value, index) => index + 2);

export function ScaleEditor({ scale, disabled, onCommit }) {
  return (
    <fieldset className={styles.scale} disabled={disabled}>
      <legend className="visually-hidden">Scale range</legend>
      <div className={styles.scaleRange}>
        <SelectField
          label="From"
          value={String(scale.min)}
          options={[
            { value: '0', label: '0' },
            { value: '1', label: '1' },
          ]}
          onChange={(event) => onCommit({ ...scale, min: event.target.value === '0' ? 0 : 1 })}
        />
        <SelectField
          label="To"
          value={String(scale.max)}
          options={SCALE_UPPER_BOUNDS.map((bound) => ({ value: String(bound), label: String(bound) }))}
          onChange={(event) => onCommit({ ...scale, max: Number(event.target.value) })}
        />
      </div>
      <div className={styles.scaleRange}>
        <EditableText
          label="Low label (optional)"
          value={scale.minLabel}
          onCommit={(minLabel) => onCommit({ ...scale, minLabel })}
          maxLength={FORM_LIMITS.scaleLabelMaxLength}
        />
        <EditableText
          label="High label (optional)"
          value={scale.maxLabel}
          onCommit={(maxLabel) => onCommit({ ...scale, maxLabel })}
          maxLength={FORM_LIMITS.scaleLabelMaxLength}
        />
      </div>
    </fieldset>
  );
}
