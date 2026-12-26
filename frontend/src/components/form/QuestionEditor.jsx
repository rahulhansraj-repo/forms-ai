import { FORM_LIMITS, isChoiceQuestionType, QUESTION_TYPE_LABELS, QUESTION_TYPES } from '../../utils/formSchema';
import { IconButton } from '../ui/Button';
import { SelectField, Switch } from '../ui/Fields';
import { OptionsEditor, ScaleEditor } from './AnswerEditors';
import { EditableText } from './EditableText';
import styles from './FormEditor.module.css';

const TYPE_OPTIONS = QUESTION_TYPES.map((type) => ({ value: type, label: QUESTION_TYPE_LABELS[type] }));

export function QuestionEditor({ question, number, index, sectionId, isLast, disabled, onCommit }) {
  const change = (changes) => onCommit([{ type: 'UPDATE_QUESTION', questionId: question.id, changes }]);
  const move = (offset) =>
    onCommit([{ type: 'REORDER_QUESTION', questionId: question.id, sectionId, index: Math.max(index + offset, 0) }]);

  return (
    <article className={styles.question} aria-label={`Question ${number}: ${question.title}`}>
      <div className={styles.questionMain}>
        <span className={styles.questionNumber} aria-hidden="true">
          {number}
        </span>
        <EditableText
          label={`Question ${number} title`}
          hideLabel
          value={question.title}
          required
          maxLength={FORM_LIMITS.titleMaxLength}
          disabled={disabled}
          className={styles.questionTitle}
          onCommit={(title) => change({ title })}
        />
        <SelectField
          label="Question type"
          hideLabel
          value={question.type}
          options={TYPE_OPTIONS}
          disabled={disabled}
          onChange={(event) => change({ type: event.target.value })}
        />
      </div>
      <EditableText
        label="Description (optional)"
        hideLabel
        placeholder="Description (optional)"
        value={question.description}
        multiline
        maxLength={FORM_LIMITS.descriptionMaxLength}
        disabled={disabled}
        onCommit={(description) => change({ description })}
      />
      {isChoiceQuestionType(question.type) ? (
        <OptionsEditor
          questionTitle={question.title}
          options={question.options ?? []}
          disabled={disabled}
          onCommit={(options) => change({ options })}
        />
      ) : null}
      {question.type === 'LINEAR_SCALE' && question.scale ? (
        <ScaleEditor scale={question.scale} disabled={disabled} onCommit={(scale) => change({ scale })} />
      ) : null}
      <footer className={styles.questionFooter}>
        <Switch
          label="Required"
          checked={question.required}
          disabled={disabled}
          onChange={(required) => change({ required })}
        />
        <div className={styles.toolbar}>
          <IconButton
            icon="arrowUp"
            label="Move question up"
            disabled={disabled || index === 0}
            onClick={() => move(-1)}
          />
          <IconButton
            icon="arrowDown"
            label="Move question down"
            disabled={disabled || isLast}
            onClick={() => move(1)}
          />
          <IconButton
            icon="trash"
            label="Delete question"
            disabled={disabled}
            onClick={() => onCommit([{ type: 'REMOVE_QUESTION', questionId: question.id }])}
          />
        </div>
      </footer>
    </article>
  );
}
