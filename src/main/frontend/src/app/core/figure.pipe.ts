import { Pipe, PipeTransform, inject } from '@angular/core';
import { Locale, Session } from './session';

const FIGURE = /^(-?)(\d+)\.(\d{2})$/;

/** Show a figure (a whole number with two decimals, as the server gives it) in a locale: de = 1.234,56. Anything else as it is. */
export function formatFigure(value: unknown, locale: Locale): unknown {
  if (locale !== 'de' || (typeof value !== 'string' && typeof value !== 'number')) return value;
  const m = FIGURE.exec(String(value).trim());
  if (!m) return value;
  return m[1] + m[2].replace(/\B(?=(\d{3})+(?!\d))/g, '.') + ',' + m[3];
}

/** A cell's value in the signed-in user's locale; see {@link formatFigure}. Impure so a change of locale shows at once. */
@Pipe({ name: 'figure', pure: false })
export class FigurePipe implements PipeTransform {
  private readonly session = inject(Session);

  transform(value: unknown): unknown {
    return formatFigure(value, this.session.locale());
  }
}
