import { Component, inject, input, signal } from '@angular/core';
import { formatFigure } from '../../core/figure.pipe';
import { Session } from '../../core/session';

// Compare this sheet with another by id: one line per grade, "<grade> <this due-total> <the other's>", each the
// summary's due-total for the grade (0.00 where no one is on it). A sheet that does not exist gives no lines.
@Component({
  selector: 'app-sheet-compare',
  template: `
    <section aria-labelledby="sheet-compare-heading">
      <h2 id="sheet-compare-heading">Compare with another sheet</h2>
      <form aria-label="Compare with another sheet" (submit)="compare($event)">
        <label for="compare-sheet">Other sheet id</label>
        <input id="compare-sheet" type="text" data-testid="compare-sheet" [value]="other()"
          (input)="changed($event)" />
        <button type="submit" data-testid="compare">Compare</button>
      </form>
      @if (error(); as e) {
        <p role="alert" data-testid="compare-error">{{ e }}</p>
      }
      @if (lines(); as ls) {
        <ul aria-label="Sheet comparison">
          @for (l of ls; track $index) {
            <li data-testid="compare-line">{{ l }}</li>
          }
        </ul>
      }
    </section>
  `,
})
export class SheetCompare {
  readonly sheetId = input.required<string>();
  protected readonly other = signal('');
  protected readonly lines = signal<string[] | null>(null);
  protected readonly error = signal('');
  private readonly session = inject(Session);

  protected changed(event: Event): void {
    this.other.set((event.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async compare(event: Event): Promise<void> {
    event.preventDefault();
    this.lines.set(null);
    this.error.set('');
    const res = await this.session.compareSheet(this.other());
    if (typeof res === 'string') {
      this.error.set(res);
      return;
    }
    const fig = (v: string) => String(formatFigure(v, this.session.locale()));
    this.lines.set(
      res.map((line) => {
        const [grade, mine, theirs] = line.split(' ');
        return [grade, fig(mine), fig(theirs)].join(' ');
      }),
    );
  }
}
