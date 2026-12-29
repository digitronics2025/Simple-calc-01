// @vitest-environment jsdom
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import html from '../index.html?raw';
import { type Calculator, mountCalculator, resultSize } from '../src/ui/app';

let calculator: Calculator;
let root: HTMLElement;

const expression = () => root.querySelector('[data-expression]')?.textContent;
const result = () => root.querySelector('[data-result]')?.textContent;
const announcer = () => root.querySelector('[data-announcer]')?.textContent;

function button(key: string): HTMLButtonElement {
  const found = [...root.querySelectorAll<HTMLButtonElement>('button[data-key]')].find((b) => b.dataset.key === key);
  if (!found) throw new Error(`No button for ${key}`);
  return found;
}

const click = (...keys: string[]) => keys.forEach((key) => button(key).click());

function type(key: string, init: KeyboardEventInit = {}, target: EventTarget = document): KeyboardEvent {
  const event = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true, ...init });
  target.dispatchEvent(event);
  return event;
}

beforeEach(() => {
  localStorage.clear();
  const page = new DOMParser().parseFromString(html, 'text/html');
  document.body.innerHTML = page.body.innerHTML;
  root = document.querySelector<HTMLElement>('[data-calculator]') as HTMLElement;
  calculator = mountCalculator(root);
});

afterEach(() => {
  calculator.destroy();
  document.body.innerHTML = '';
});

describe('markup', () => {
  it('has a button for every required key', () => {
    const keys = [...root.querySelectorAll<HTMLButtonElement>('button[data-key]')].map((b) => b.dataset.key);
    expect(keys.sort()).toEqual(
      ['0', '1', '2', '3', '4', '5', '6', '7', '8', '9', '.', '+', '-', '*', '/', '=', 'clear', 'backspace', 'negate'].sort(),
    );
  });

  it('gives symbol buttons a spoken label', () => {
    for (const key of ['.', '+', '-', '*', '/', '=', 'clear', 'backspace', 'negate']) {
      expect(button(key).getAttribute('aria-label'), key).toBeTruthy();
    }
  });

  it('uses real buttons that never submit', () => {
    for (const b of root.querySelectorAll('button')) {
      expect(b.type).toBe('button');
    }
  });

  it('starts showing 0', () => {
    expect(expression()).toBe('');
    expect(result()).toBe('0');
  });
});

describe('clicking buttons', () => {
  it('computes with precedence', () => {
    click('2', '+', '3', '*', '4', '=');
    expect(expression()).toBe('2 + 3 × 4 =');
    expect(result()).toBe('14');
  });

  it('chains from a result', () => {
    click('5', '+', '5', '=', '+', '2', '=');
    expect(result()).toBe('12');
  });

  it('uses the function keys', () => {
    click('1', '2', '3', 'backspace');
    expect(expression()).toBe('12');
    click('negate');
    expect(expression()).toBe('−12');
    click('clear');
    expect(result()).toBe('0');
  });

  it('shows and announces division by zero, then recovers on a digit', () => {
    click('5', '/', '0', '=');
    const resultEl = root.querySelector('[data-result]') as HTMLElement;
    expect(result()).toBe('Cannot divide by zero');
    expect(resultEl.classList.contains('is-error')).toBe(true);
    expect(announcer()).toBe('Cannot divide by zero');
    click('7');
    expect(result()).toBe('7');
    expect(resultEl.classList.contains('is-error')).toBe(false);
  });

  it('stops announcing division by zero once input moves past it', () => {
    click('7', '/', '0', '=');
    expect(announcer()).toBe('Cannot divide by zero');
    click('5');
    expect(result()).toBe('5');
    expect(announcer()).toBe('5');
    click('/', '0', '=');
    expect(announcer()).toBe('Cannot divide by zero');
    click('backspace');
    expect(result()).toBe('0');
    expect(announcer()).toBe('0');
  });

  it('announces results but not every digit', () => {
    click('1', '2');
    expect(announcer()).toBe('');
    click('+', '3', '=');
    expect(announcer()).toBe('equals 15');
  });
});

describe('keyboard', () => {
  it('drives the calculator from the document', () => {
    for (const key of ['0', '.', '1', '+', '0', '.', '2', 'Enter']) type(key);
    expect(result()).toBe('0.3');
    for (const key of ['1', '.', '1', '*', '3', '=']) type(key);
    expect(result()).toBe('3.3');
    for (const key of ['9', '-', '8', '/', '4', '=']) type(key);
    expect(result()).toBe('7');
  });

  it('handles Backspace and Escape', () => {
    for (const key of ['4', '5', 'Backspace']) type(key);
    expect(expression()).toBe('4');
    type('Escape');
    expect(result()).toBe('0');
    expect(expression()).toBe('');
  });

  it('announces cleared only right after Escape', () => {
    type('Escape');
    expect(announcer()).toBe('cleared');
    for (const key of ['4', '5', 'Backspace']) type(key);
    expect(expression()).toBe('4');
    expect(announcer()).toBe('');
  });

  it('prevents the browser default for handled keys only', () => {
    for (const key of ['/', 'Backspace', 'Enter', 'Escape', '5', '*']) {
      expect(type(key).defaultPrevented, key).toBe(true);
    }
    expect(type('Tab').defaultPrevented).toBe(false);
    expect(type('r', { ctrlKey: true }).defaultPrevented).toBe(false);
  });

  it('ignores keys pressed with Ctrl, Meta or Alt', () => {
    type('5', { ctrlKey: true });
    type('5', { metaKey: true });
    type('5', { altKey: true });
    expect(result()).toBe('0');
  });

  it('acts once when Enter is pressed on a focused button', () => {
    type('7');
    type('+');
    type('2');
    const seven = button('7');
    seven.focus();
    // Enter reaches the document handler, which cancels the default action
    // that would otherwise click the focused button too.
    const event = type('Enter', {}, seven);
    expect(event.defaultPrevented).toBe(true);
    expect(result()).toBe('9');
    expect(expression()).toBe('7 + 2 =');
  });

  it('stops listening after destroy', () => {
    calculator.destroy();
    type('5');
    click('5');
    expect(result()).toBe('0');
  });
});

describe('long numbers', () => {
  it('shrinks the result line as it grows', () => {
    expect(resultSize('123456789')).toBe('lg');
    expect(resultSize('12345678901234')).toBe('md');
    expect(resultSize('123456789012345')).toBe('sm');
    for (const digit of '123456789012345') type(digit);
    expect(root.querySelector<HTMLElement>('[data-result]')?.dataset.size).toBe('sm');
  });

  it('keeps a 30-digit entry intact in the expression line', () => {
    const digits = '123456789012345678901234567890';
    for (const digit of digits) type(digit);
    expect(expression()).toBe(digits);
  });
});

describe('copy and paste', () => {
  const clipboard = { writeText: vi.fn(), readText: vi.fn() };
  const tool = (name: string) => root.querySelector<HTMLButtonElement>(`[data-tool="${name}"]`)?.click();
  const message = () => root.querySelector('[data-message]')?.textContent;

  beforeEach(() => {
    vi.stubGlobal('navigator', { clipboard });
    clipboard.writeText.mockReset().mockResolvedValue(undefined);
    clipboard.readText.mockReset();
  });
  afterEach(() => vi.unstubAllGlobals());

  it('copies the result with a plain minus', async () => {
    click('2', '-', '5', '=');
    tool('copy');
    await vi.waitFor(() => expect(message()).toBe('Copied'));
    expect(clipboard.writeText).toHaveBeenCalledWith('-3');
    expect(announcer()).toBe('Copied');
  });

  it('does not copy an error', () => {
    click('5', '/', '0', '=');
    tool('copy');
    expect(message()).toBe('Nothing to copy');
    expect(clipboard.writeText).not.toHaveBeenCalled();
  });

  it('pastes a number into the calculation', async () => {
    click('2', '*');
    clipboard.readText.mockResolvedValue('1 234,50 DH');
    tool('paste');
    await vi.waitFor(() => expect(message()).toBe('Pasted'));
    expect(expression()).toBe('2 × 1234.50');
    expect(result()).toBe('2469');
  });

  it('explains when nothing can be pasted', async () => {
    click('7');
    clipboard.readText.mockResolvedValue('hello');
    tool('paste');
    await vi.waitFor(() => expect(message()).toBe('No number to paste'));
    clipboard.readText.mockRejectedValue(new Error('denied'));
    tool('paste');
    await vi.waitFor(() => expect(message()).toBe('Paste was blocked'));
    expect(result()).toBe('7');
  });

  it('answers the keyboard copy and paste commands', () => {
    const data = { getData: () => '0.5', setData: vi.fn() };
    const send = (type: string) => {
      const event = Object.assign(new Event(type, { bubbles: true, cancelable: true }), { clipboardData: data });
      document.dispatchEvent(event);
      return event;
    };
    expect(send('paste').defaultPrevented).toBe(true);
    expect(result()).toBe('0.5');
    expect(send('copy').defaultPrevented).toBe(true);
    expect(data.setData).toHaveBeenCalledWith('text/plain', '0.5');
  });
});

describe('history', () => {
  const tool = (name: string) => root.querySelector<HTMLButtonElement>(`[data-tool="${name}"]`)?.click();
  const panel = () => root.querySelector<HTMLElement>('[data-history]') as HTMLElement;
  const rows = () => [...panel().querySelectorAll<HTMLButtonElement>('.history__use')];

  it('lists finished calculations, newest first, and keeps them for next time', () => {
    click('1', '/', '3', '=', '2', '+', '2', '=', '5', '=', '5', '/', '0', '=');
    calculator.destroy();
    calculator = mountCalculator(root);
    tool('history');
    expect(rows().map((row) => row.textContent)).toEqual(['2 + 2 =4', '1 ÷ 3 =0.333333333333']);
  });

  it('uses an earlier result at full precision', () => {
    click('1', '/', '3', '=', '3', '*');
    tool('history');
    rows()[0]?.click();
    expect(panel().hidden).toBe(true);
    click('=');
    expect(result()).toBe('1');
  });

  it('can be used and closed from the keyboard', () => {
    click('1', '+', '1', '=');
    tool('history');
    expect(document.activeElement).toBe(rows()[0]);
    expect(type('Enter', {}, rows()[0]).defaultPrevented).toBe(false);
    type('Escape');
    expect(panel().hidden).toBe(true);
    expect(result()).toBe('2');
    tool('history');
    type('7');
    expect(panel().hidden).toBe(true);
    expect(result()).toBe('7');
  });

  it('is cleared only by a second press', () => {
    click('1', '+', '1', '=');
    tool('history');
    tool('clear-history');
    expect(rows()).toHaveLength(1);
    tool('clear-history');
    expect(rows()).toHaveLength(0);
    expect(localStorage.getItem('simple-calc.history')).toBe('[]');
  });

  it('starts empty when the saved history is damaged', () => {
    localStorage.setItem('simple-calc.history', '{"broken');
    calculator.destroy();
    calculator = mountCalculator(root);
    tool('history');
    expect(rows()).toHaveLength(0);
  });
});
