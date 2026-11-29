import { Pipe, PipeTransform } from '@angular/core';

/** A figure as stored and typed: a number with two decimals, a dot before the decimals, no grouping. */
const FIGURE = /^(-?)(\d+)\.(\d{2})$/;

/**
 * Shows a figure in the user's locale: under de as 1.234,56 (a dot every three digits, a comma
 * before the decimals); under en as it is. Anything that is not a figure is shown as it is.
 */
export function formatFigure(value: unknown, locale: string): string {
  if (value === null || value === undefined) return '';
  const text = String(value);
  if (locale !== 'de') return text;
  const m = FIGURE.exec(text.trim());
  if (!m) return text;
  const whole = m[2].replace(/\B(?=(\d{3})+(?!\d))/g, '.');
  return `${m[1]}${whole},${m[3]}`;
}

/** `{{ amount | figure: locale() }}` — a figure in the signed-in user's locale. */
@Pipe({ name: 'figure' })
export class FigurePipe implements PipeTransform {
  transform(value: unknown, locale: string): string {
    return formatFigure(value, locale);
  }
}
