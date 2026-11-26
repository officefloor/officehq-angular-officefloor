import { Pipe, PipeTransform, inject } from '@angular/core';
import { Session, formatFigure } from '../core/session';

/** Shows a figure in the signed-in user's locale (1.234,56 under de); text that is not a two-decimal number is left as it is. */
@Pipe({ name: 'figure', pure: false })
export class FigurePipe implements PipeTransform {
  private readonly session = inject(Session);

  transform(value: string | number | null | undefined): string {
    return formatFigure(value, this.session.locale());
  }
}
