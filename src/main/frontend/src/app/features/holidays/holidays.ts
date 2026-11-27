import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';

// The sheet's holidays: a claim's due-by fixed at creation that falls on one moves to the next day that is not
// a holiday. A date already on the list is refused.
@Component({
  imports: [FigurePipe],
  selector: 'app-holidays',
  template: `
    <section aria-labelledby="holidays-heading">
      <h2 id="holidays-heading">Holidays</h2>
      <form aria-label="Add a holiday" (submit)="add($event)">
        <label for="holiday-date">Date (yyyy-mm-dd)</label>
        <input id="holiday-date" data-testid="holiday-date" [value]="date()"
          (input)="date.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="holiday-add" [disabled]="saving()">Add holiday</button>
        @if (error(); as err) {
          <p role="alert" data-testid="holiday-error">{{ err | figure }}</p>
        }
      </form>
      <ul aria-label="Holidays">
        @for (h of holidays(); track h) {
          <li [attr.data-testid]="'holiday-row-' + h">{{ h | figure }}</li>
        } @empty {
          <li>No holidays.</li>
        }
      </ul>
    </section>
  `,
})
export class Holidays {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly holidays = input.required<string[]>();

  protected readonly date = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the form
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.date.set('');
        this.error.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      this.error.set(await this.session.addHoliday(this.date()));
    } finally {
      this.saving.set(false);
    }
  }
}
