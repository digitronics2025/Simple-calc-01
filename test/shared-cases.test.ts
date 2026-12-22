import { describe, expect, it } from 'vitest';
import { type Key, createState, getDisplay, press } from '../src/calc/engine';

/*
 * The Windows and Android apps have their own copy of the calculation rules.
 * This suite records what the web engine shows after every key press, and the
 * native test suites replay the same file, so the three can never disagree
 * unnoticed. After an intended rule change run `npx vitest run -u` and update
 * the native engines until they pass again.
 *
 * File format: one key press per line (key, expression, result, "error" or
 * nothing), separated by tabs. An empty line starts a new case from clear.
 */

const DIGITS = [...'0123456789'] as Key[];
const OPERATORS = [...'+-*/'] as Key[];

/** Named situations worth keeping even if the random cases change. */
const WRITTEN = [
  '2 + 3 * 4 =',
  '8 - 6 / 4 * 2 + 1 =',
  '0 . 1 + 0 . 2 =',
  '1 . 1 * 3 =',
  '2 / 3 = * 3 =',
  '1 / 3 = = + 1 =',
  '5 / 0 = + = negate 7',
  '5 / 0 = . 5 =',
  '5 / 0 = backspace 4',
  '5 / 0 + 1 =',
  '0 / 5 =',
  '+ 5 =',
  '- - * 5 =',
  '7 + * - 2 =',
  '7 + = backspace negate 2 =',
  '0 0 0 5 . . 5 0 backspace backspace backspace backspace backspace',
  '. = negate 5 negate negate',
  '5 negate backspace 3 negate + 4 negate =',
  '0 . 0 negate 5 negate backspace backspace backspace',
  '5 = negate = backspace 9',
  '5 = . 2 5 =',
  '5 . + 5 . =',
  '1 2 clear 3 =',
  '9 9 9 9 9 9 9 9 9 9 9 9 = + . 5 = + 1 =',
  '1 / 1 0 0 0 0 0 0 0 0 0 = / 1 0 =',
  '9 . 9 9 9 / 1 0 0 0 0 0 0 0 0 0 0 =',
  '1 2 3 4 5 6 7 8 9 0 1 2 5 * 1 =',
  '1 . 0 0 0 0 0 0 0 0 0 0 5 + 0 =',
  '. 9 9 9 9 9 9 9 9 9 9 9 9 5 =',
  '9 9 9 9 9 9 9 9 9 * 9 9 9 9 9 9 9 9 9 = * 9 9 9 9 9 9 9 9 9 = negate',
  `${'1 2 3 4 5 6 7 8 9 0 '.repeat(4)}1 . 5 =`,
].map((keys) => keys.trim().split(/\s+/) as Key[]);

/** Small fixed-seed generator (mulberry32), so the file is reproducible. */
function randomSource(seed: number): () => number {
  let a = seed;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function randomCases(count: number, length: number): Key[][] {
  const random = randomSource(20261222);
  const pick = (keys: Key[]): Key => keys[Math.floor(random() * keys.length)] as Key;
  const next = (): Key => {
    const roll = random();
    if (roll < 0.55) return pick(DIGITS);
    if (roll < 0.63) return '.';
    if (roll < 0.83) return pick(OPERATORS);
    if (roll < 0.9) return '=';
    if (roll < 0.945) return 'negate';
    return roll < 0.99 ? 'backspace' : 'clear';
  };
  return Array.from({ length: count }, () => Array.from({ length }, next));
}

function record(keys: Key[]): string {
  let state = createState();
  return keys
    .map((key) => {
      state = press(state, key);
      const { expression, result, isError } = getDisplay(state);
      return [key, expression, result, isError ? 'error' : ''].join('\t');
    })
    .join('\n');
}

describe('cases shared with the native apps', () => {
  it('match the recorded file', async () => {
    const text = [...WRITTEN, ...randomCases(150, 24)].map(record).join('\n\n');
    await expect(`${text}\n`).toMatchFileSnapshot('./shared/calculator-cases.tsv');
  });
});
