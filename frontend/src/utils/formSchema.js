export const QUESTION_TYPE_LABELS = {
  SHORT_ANSWER: 'Short answer',
  PARAGRAPH: 'Paragraph',
  EMAIL: 'Email',
  MULTIPLE_CHOICE: 'Multiple choice',
  CHECKBOXES: 'Checkboxes',
  DROPDOWN: 'Dropdown',
  LINEAR_SCALE: 'Linear scale',
  DATE: 'Date',
  TIME: 'Time',
};

export const QUESTION_TYPES = Object.keys(QUESTION_TYPE_LABELS);

export const FORM_LIMITS = {
  titleMaxLength: 300,
  descriptionMaxLength: 4000,
  maxSections: 50,
  maxOptions: 100,
  optionMaxLength: 300,
  scaleMaxUpperBound: 10,
  scaleLabelMaxLength: 100,
};

const CHOICE_QUESTION_TYPES = ['MULTIPLE_CHOICE', 'CHECKBOXES', 'DROPDOWN'];

export function isChoiceQuestionType(type) {
  return CHOICE_QUESTION_TYPES.includes(type);
}

export function firstQuestionNumbers(schema) {
  const numbers = [];
  let next = 1;
  for (const section of schema.sections) {
    numbers.push(next);
    next += section.questions.length;
  }
  return numbers;
}
