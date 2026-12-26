import { useEffect, useState } from 'react';

const HERO_PHRASES = [
  'What do you want to create?',
  'Turn your idea into a form',
  'Brainstorm your next idea',
  "What's on your mind?",
  'Describe what you need',
  "Let's build something",
  'Start with an idea',
  'Create something amazing',
];

class RandomPhrasePicker {
  #phrases;
  #random;
  #last = null;

  constructor(phrases, random = Math.random) {
    if (phrases.length < 2) {
      throw new Error('RandomPhrasePicker needs at least two phrases.');
    }
    this.#phrases = phrases;
    this.#random = random;
  }

  next() {
    const candidates = this.#phrases.filter((phrase) => phrase !== this.#last);
    const index = Math.min(Math.floor(this.#random() * candidates.length), candidates.length - 1);
    const phrase = candidates[index];
    this.#last = phrase;
    return phrase;
  }
}

const VISIBLE_MS = 3600;
const TRANSITION_MS = 360;
const SETTLE_MS = 30;

export function useHeroPhrase(animate) {
  const [picker] = useState(() => new RandomPhrasePicker(HERO_PHRASES));
  const [state, setState] = useState(() => ({ phrase: picker.next(), phase: 'visible' }));

  useEffect(() => {
    if (!animate) {
      return;
    }
    const timers = new Set();
    const schedule = (work, delay) => {
      const timer = window.setTimeout(() => {
        timers.delete(timer);
        work();
      }, delay);
      timers.add(timer);
    };
    const cycle = window.setInterval(() => {
      setState((current) => ({ ...current, phase: 'leaving' }));
      schedule(() => {
        setState({ phrase: picker.next(), phase: 'entering' });
        schedule(() => setState((current) => ({ ...current, phase: 'visible' })), SETTLE_MS);
      }, TRANSITION_MS);
    }, VISIBLE_MS + TRANSITION_MS);
    return () => {
      window.clearInterval(cycle);
      timers.forEach((timer) => window.clearTimeout(timer));
    };
  }, [animate, picker]);

  return state;
}
