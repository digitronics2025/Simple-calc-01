import { describe, expect, it } from 'vitest';
import type { Decimal } from '../src/calc/decimal';
import { type Key, createState, finishedCalculation, getDisplay, paste, press, recall } from '../src/calc/engine';

/*
 * The Windows and Android apps have their own copy of the calculation rules.
 * This suite records what the web engine shows after every key press, and the
 * native test suites replay the same file, so the three can never disagree
 * unnoticed. After an intended rule change run `npx vitest run -u` and update
 * the native engines until they pass again.
 *
 * Besides keys there are two actions: "paste <text>", and "recall <n>", which
 * picks the n-th newest result of the case from the history.
 *
 * File format: one action per line (action, expression, result, "error" or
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
].map((keys) => keys.trim().split(/\s+/));

/** What people may copy from a page, a message or a spreadsheet. */
const PASTED = [
  '12', ' 12.50 ', '-3', '\u22123', '+7', '007', '-0', '.5', '5.', ',5', '0,1', '1,234', '1.234', '2,500', '-12,000', '$1,000', '999,999 DH', '1000,000', '0,125', '00,125', '12,50', '1,2345', '1 234,567',
  '1  234', '1\u2007234\u2003567', '1,234.56', '1.234,56',
  '1 234,56', '1\u00a0234\u202f567.8', '1,234,567', '1.234.567', "1'234.5", '1\u2019234', '12 345 678', '2 490 DH', '2490dh', 'MAD 15',
  '$1,000.50', '-$5', '$-5', '\u20ac 3', '\u200e42\u200f', '1.5e+15', '9.999e-10', '1.23456789012E+3', '2e2', '5e-1', '-1e-3', '1e39',
  '1e40', '1e999', '1'.repeat(40), '1'.repeat(41), '', '-', '.', 'e5', 'abc', '12abc', '1 2', '12 34', '1,23,456', '1.2.3', '1,234.567.8',
  '1.234,567,8', '1 234.567 8', '--5', '-$-5', '2+3', '12%', '\u0661\u0662', '1,', '1 234 ', '1, 234',
].map((text) => ['9', `paste ${text}`, '+', '1', '=']);

const HISTORY = [
  ['1', '/', '3', '=', 'clear', '3', '*', 'recall 1', '='],
  ['1', '/', '3', '=', '2', '*', '5', '=', 'recall 2', '*', '3', '='],
  ['4', '+', '5', '=', '7', '-', '2', 'recall 1', '=', 'recall 1', '=', '='],
  ['6', '=', '8', '+', 'recall 1', '1', '=', '8', '+', 'recall 1', 'backspace', 'backspace', '2', '='],
  ['6', '=', '8', '+', 'recall 1', '.', '5', '=', '8', '*', 'recall 2', 'negate', 'negate', 'negate', '='],
  ['6', '=', '5', '/', '0', '=', 'recall 1', '+', '1', '='],
  ['5', '/', '0', '=', 'paste 4', '+', 'paste x', 'paste 2', 'paste 3', '=', 'paste 8', 'backspace', '1', '='],
  ['2', '+', '3', 'paste 1.5', 'backspace', '7', 'negate', '*', '2', '=', 'paste nothing', '+', '1', '='],
];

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

function record(actions: string[]): string {
  let state = createState();
  const results: Decimal[] = [];
  return actions
    .map((key) => {
      if (key.startsWith('paste ')) state = paste(state, key.slice('paste '.length));
      else if (key.startsWith('recall ')) state = recall(state, results.at(-Number(key.slice('recall '.length))) as Decimal);
      else state = press(state, key as Key);
      const finished = key === '=' ? finishedCalculation(state) : null;
      if (finished) results.push(finished.value);
      const { expression, result, isError } = getDisplay(state);
      return [key, expression, result, isError ? 'error' : ''].join('\t');
    })
    .join('\n');
}

describe('cases shared with the native apps', () => {
  it('match the recorded file', async () => {
    const text = [...WRITTEN, ...PASTED, ...HISTORY, ...randomCases(150, 24)].map(record).join('\n\n');
    await expect(`${text}\n`).toMatchFileSnapshot('./shared/calculator-cases.tsv');
  });
});
