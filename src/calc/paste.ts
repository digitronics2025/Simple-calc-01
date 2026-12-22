/**
 * Reads a number copied from somewhere else: "1 234,56", "1,234.56", "−12",
 * "2 490 DH" or this calculator's own "1.5e+15".
 */

const CURRENCY = '(?:MAD|DHS?|EUR|USD|[€$£])?';
const NUMBER = new RegExp(
  `^([+-]?) *${CURRENCY} *([+-]?) *([0-9., ']*[0-9][0-9.,]*)(?:e([+-]?[0-9]{1,3}))? *${CURRENCY}$`,
  'i',
);

/** "2,500", but not "0,125", which nobody writes for 125. */
const THOUSANDS_COMMA = /^[1-9][0-9]{0,2},[0-9]{3}$/;

/** Longer text is not a number, and is not worth examining. */
const MAX_LENGTH = 100;

/** Digits of the whole part without separators, or null when badly grouped. */
function ungroup(whole: string): string | null {
  if (/^[0-9]*$/.test(whole)) return whole;
  // Every separator must be the same one, with three digits after each.
  return /^[0-9]{1,3}([., '])[0-9]{3}(?:\1[0-9]{3})*$/.test(whole) ? whole.replace(/[^0-9]/g, '') : null;
}

/**
 * The number as the calculator would type it, such as "-1234.56", or null when
 * the text is not one number. A comma before exactly three digits separates
 * thousands, so "2,500" is 2500. Any other single comma, and every single
 * point, is the decimal mark: "2,5", "0,125" and "2.500" have decimals. This
 * calculator writes a point itself, so its own results always paste unchanged.
 */
export function numberFromText(text: string): string | null {
  const plain = text
    .trim()
    .replace(/[\u200e\u200f\u061c]/g, '') // invisible text-direction marks
    .replace(/[ \u00a0\u2000-\u200a\u202f\u3000]+/g, ' ')
    .replace(/[\u2212\u2013]/g, '-')
    .replace(/\u2019/g, "'");
  const match = plain.length > MAX_LENGTH ? null : NUMBER.exec(plain);
  if (!match) return null;
  const [, signBefore = '', signAfter = '', body = '', power = '0'] = match;
  if (signBefore && signAfter) return null;

  let mark = Math.max(body.lastIndexOf('.'), body.lastIndexOf(','));
  // The same mark twice separates thousands: "1.234.567".
  if (mark >= 0 && body.indexOf(body.charAt(mark)) !== mark) mark = -1;
  if (THOUSANDS_COMMA.test(body)) mark = -1;
  const whole = ungroup(mark < 0 ? body : body.slice(0, mark));
  const fraction = mark < 0 ? '' : body.slice(mark + 1);
  if (whole === null || !/^[0-9]*$/.test(fraction)) return null;

  // Move the decimal mark by the power of ten.
  const point = whole.length + Number(power);
  const digits = (whole + fraction).padStart(whole.length + fraction.length - Math.min(point, 0), '0');
  const split = Math.max(point, 0);
  const wholeDigits = digits.slice(0, split).padEnd(split, '0').replace(/^0+/, '') || '0';
  const fractionDigits = digits.slice(split);
  const isZero = /^0*$/.test(wholeDigits + fractionDigits);
  const sign = !isZero && (signBefore || signAfter) === '-' ? '-' : '';
  return sign + wholeDigits + (fractionDigits ? `.${fractionDigits}` : '');
}
