/**
 * DOM wiring for the calculator: buttons and keyboard feed `press`, and the
 * display is redrawn from `getDisplay`. All calculation rules live in calc/.
 */
import {
  type CalcState,
  type Calculation,
  type Key,
  createState,
  finishedCalculation,
  getDisplay,
  paste,
  press,
  recall,
  resultText,
} from '../calc/engine';
import { History } from './history';
import { keyFromEvent } from './keys';

const PRESSED_CLASS = 'is-pressed';
const PRESSED_MS = 120;
const MESSAGE_MS = 2000;

export interface Calculator {
  /** Applies a key as if it were pressed, and redraws. */
  press(key: Key): void;
  /** Removes the listeners added by `mountCalculator`. */
  destroy(): void;
}

function requireElement<T extends Element>(root: ParentNode, selector: string): T {
  const element = root.querySelector<T>(selector);
  if (!element) throw new Error(`Calculator markup is missing ${selector}`);
  return element;
}

/** Size step for the result line, so long values shrink before they scroll. */
export function resultSize(text: string): 'lg' | 'md' | 'sm' {
  if (text.length <= 9) return 'lg';
  if (text.length <= 14) return 'md';
  return 'sm';
}

/** A number for other programs: a plain minus, so spreadsheets accept it. */
const plainNumber = (text: string): string => text.replace('−', '-');

/**
 * Connects the calculator markup inside `root` to the engine. Keyboard input
 * is read from `keyboardTarget` (the whole document by default).
 */
export function mountCalculator(root: HTMLElement, keyboardTarget: Document | HTMLElement = document): Calculator {
  const expressionEl = requireElement<HTMLElement>(root, '[data-expression]');
  const resultEl = requireElement<HTMLElement>(root, '[data-result]');
  const announcerEl = requireElement<HTMLElement>(root, '[data-announcer]');
  const messageEl = requireElement<HTMLElement>(root, '[data-message]');
  const keypadEl = requireElement<HTMLElement>(root, '[data-keypad]');
  const historyEl = requireElement<HTMLElement>(root, '[data-history]');
  const historyListEl = requireElement<HTMLElement>(root, '[data-history-list]');
  const historyEmptyEl = requireElement<HTMLElement>(root, '[data-history-empty]');
  const historyButton = requireElement<HTMLButtonElement>(root, '[data-tool="history"]');
  const clearHistoryButton = requireElement<HTMLButtonElement>(root, '[data-tool="clear-history"]');
  const history = new History();
  let state: CalcState = createState();
  let messageTimer = 0;

  function render(): void {
    const display = getDisplay(state);
    expressionEl.textContent = display.expression;
    resultEl.textContent = display.result;
    resultEl.dataset.size = resultSize(display.result);
    resultEl.classList.toggle('is-error', display.isError);
    // Keep the latest digits in view when a line is wider than the display.
    expressionEl.scrollLeft = expressionEl.scrollWidth;
    resultEl.scrollLeft = resultEl.scrollWidth;
  }

  /**
   * Announces outcomes to screen readers, not every keystroke. Every applied
   * key rewrites the status, so an earlier outcome is never left behind.
   */
  function announce(key: Key, previous: CalcState): void {
    const display = getDisplay(state);
    if (display.isError) {
      announcerEl.textContent = display.result;
    } else if (key === '=') {
      announcerEl.textContent = `equals ${display.result}`;
    } else if (key === 'clear') {
      announcerEl.textContent = 'cleared';
    } else if (previous.error !== null) {
      // Input restarted after an error: say the new number in its place.
      announcerEl.textContent = display.result;
    } else {
      announcerEl.textContent = '';
    }
  }

  /** Shows a short confirmation next to the tools, and says it. */
  function say(message: string): void {
    messageEl.textContent = message;
    announcerEl.textContent = message;
    window.clearTimeout(messageTimer);
    messageTimer = window.setTimeout(() => (messageEl.textContent = ''), MESSAGE_MS);
  }

  function showHistory(open: boolean): void {
    if (historyEl.hidden !== open) return;
    const hadFocus = historyEl.contains(document.activeElement);
    historyEl.hidden = !open;
    keypadEl.inert = open;
    historyButton.setAttribute('aria-expanded', String(open));
    historyButton.textContent = open ? 'Keypad' : 'History';
    if (open) {
      renderHistory();
      (historyListEl.querySelector('button') ?? historyButton).focus();
    } else if (hadFocus) {
      historyButton.focus();
    }
  }

  function renderHistory(): void {
    historyListEl.replaceChildren(...history.entries.map(historyRow));
    historyEmptyEl.hidden = history.entries.length > 0;
    clearHistoryButton.hidden = history.entries.length === 0;
    clearHistoryButton.textContent = 'Clear history';
  }

  function historyRow({ expression, value }: Calculation): HTMLLIElement {
    const text = resultText(value);
    const use = document.createElement('button');
    use.type = 'button';
    use.className = 'history__use';
    use.setAttribute('aria-label', `Use ${text}, from ${expression}`);
    const expressionLine = document.createElement('span');
    expressionLine.className = 'history__expression';
    expressionLine.textContent = `${expression} =`;
    const resultLine = document.createElement('span');
    resultLine.className = 'history__result';
    resultLine.textContent = text;
    use.append(expressionLine, resultLine);
    use.addEventListener('click', () => {
      state = recall(state, value);
      render();
      showHistory(false);
      announcerEl.textContent = text;
    });

    const copy = document.createElement('button');
    copy.type = 'button';
    copy.className = 'tool';
    copy.textContent = 'Copy';
    copy.setAttribute('aria-label', `Copy ${text}`);
    copy.addEventListener('click', () => void copyText(text));

    const row = document.createElement('li');
    row.append(use, copy);
    return row;
  }

  /** The number on the result line, or null when there is none to copy. */
  function shownNumber(): string | null {
    const { result, isError } = getDisplay(state);
    return isError || result === '' ? null : result;
  }

  async function copyText(text: string | null): Promise<void> {
    if (text === null) return say('Nothing to copy');
    try {
      await navigator.clipboard.writeText(plainNumber(text));
      say('Copied');
    } catch {
      say('Could not copy');
    }
  }

  function applyPaste(text: string): void {
    const next = paste(state, text);
    if (next === state) return say('No number to paste');
    state = next;
    showHistory(false);
    render();
    say('Pasted');
  }

  async function pasteFromClipboard(): Promise<void> {
    let text: string;
    try {
      text = await navigator.clipboard.readText();
    } catch {
      // The browser or the user refused. Ctrl+V needs no permission.
      return say('Paste was blocked');
    }
    applyPaste(text);
  }

  function useTool(tool: string | undefined): void {
    if (tool === 'history') showHistory(historyEl.hidden);
    else if (tool === 'copy') void copyText(shownNumber());
    else if (tool === 'paste') void pasteFromClipboard();
    else if (tool === 'clear-history') {
      // A second press confirms, because clearing cannot be undone.
      if (clearHistoryButton.textContent !== 'Press again to clear') {
        clearHistoryButton.textContent = 'Press again to clear';
        return;
      }
      history.clear();
      renderHistory();
      historyButton.focus();
      say('History cleared');
    }
  }

  function apply(key: Key): void {
    showHistory(false);
    const previous = state;
    const next = press(state, key);
    if (next === previous) return;
    state = next;
    const finished = key === '=' ? finishedCalculation(state) : null;
    if (finished) history.add(finished);
    render();
    announce(key, previous);
  }

  function flash(key: Key): void {
    const button = [...root.querySelectorAll<HTMLElement>('[data-key]')].find((el) => el.dataset.key === key);
    if (!button) return;
    button.classList.add(PRESSED_CLASS);
    window.setTimeout(() => button.classList.remove(PRESSED_CLASS), PRESSED_MS);
  }

  function onClick(event: MouseEvent): void {
    const tool = (event.target as Element | null)?.closest<HTMLElement>('[data-tool]');
    if (tool) return useTool(tool.dataset.tool);
    const button = (event.target as Element | null)?.closest<HTMLElement>('[data-key]');
    if (!button || !root.contains(button)) return;
    apply(button.dataset.key as Key);
  }

  function onKeyDown(event: Event): void {
    const key = keyFromEvent(event as KeyboardEvent);
    if (key === null) return;
    if (!historyEl.hidden) {
      // Enter chooses from the open history, and Escape only closes it.
      if (key === '=' && (event as KeyboardEvent).key === 'Enter') return;
      if (key === 'clear') {
        event.preventDefault();
        return showHistory(false);
      }
    }
    // Stops Enter from also clicking a focused button, "/" from opening
    // Firefox quick find, and Backspace from navigating back.
    event.preventDefault();
    apply(key);
    flash(key);
  }

  /** Ctrl+C copies the result, unless the user selected some text. */
  function onCopy(event: Event): void {
    const number = shownNumber();
    const { clipboardData } = event as ClipboardEvent;
    if (number === null || !clipboardData || window.getSelection()?.toString()) return;
    event.preventDefault();
    clipboardData.setData('text/plain', plainNumber(number));
    say('Copied');
  }

  function onPaste(event: Event): void {
    event.preventDefault();
    applyPaste((event as ClipboardEvent).clipboardData?.getData('text/plain') ?? '');
  }

  root.addEventListener('click', onClick);
  keyboardTarget.addEventListener('copy', onCopy);
  keyboardTarget.addEventListener('paste', onPaste);
  keyboardTarget.addEventListener('keydown', onKeyDown);
  render();

  return {
    press: apply,
    destroy() {
      window.clearTimeout(messageTimer);
      root.removeEventListener('click', onClick);
      keyboardTarget.removeEventListener('copy', onCopy);
      keyboardTarget.removeEventListener('paste', onPaste);
      keyboardTarget.removeEventListener('keydown', onKeyDown);
    },
  };
}
