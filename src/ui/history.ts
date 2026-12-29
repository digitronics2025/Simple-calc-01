import type { Calculation } from '../calc/engine';

const STORAGE_KEY = 'simple-calc.history';
const MAX_ENTRIES = 100;

type Stored = { expression: string; n: string; d: string };

/**
 * Finished calculations, newest first. They stay in this browser only. Where
 * storage is blocked, the history lasts until the page is closed.
 */
export class History {
  private list: Calculation[] = load();

  get entries(): readonly Calculation[] {
    return this.list;
  }

  /** A lone number followed by "=" is not worth keeping. */
  add(calculation: Calculation): void {
    if (!calculation.expression.includes(' ')) return;
    this.list = [calculation, ...this.list].slice(0, MAX_ENTRIES);
    this.save();
  }

  clear(): void {
    this.list = [];
    this.save();
  }

  private save(): void {
    const stored: Stored[] = this.list.map(({ expression, value }) => ({
      expression,
      n: value.n.toString(),
      d: value.d.toString(),
    }));
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(stored));
    } catch {
      // Storage is blocked or full: keep going without it.
    }
  }
}

function load(): Calculation[] {
  try {
    const stored = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? '[]') as Stored[];
    return stored.map(({ expression, n, d }) => ({ expression: String(expression), value: { n: BigInt(n), d: BigInt(d) } }));
  } catch {
    return [];
  }
}
