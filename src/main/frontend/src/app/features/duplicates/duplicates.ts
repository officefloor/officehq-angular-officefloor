import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { DuplicatesApi } from './duplicates-api';

// The duplicate claims: for each person, date and amount with two or more claims (VOID and DELETED left
// out), people in list order, then by date, then by amount. Read from the store when the button is pressed.
@Component({
  selector: 'app-duplicates',
  template: `
    <section aria-labelledby="dups-heading">
      <h2 id="dups-heading">Duplicate claims</h2>
      <button type="button" data-testid="dups-show" (click)="show()">Show duplicate claims</button>
      <ul>
        @for (line of lines(); track $index) {
          <li data-testid="dup-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class Duplicates {
  private readonly session = inject(Session);
  private readonly api = inject(DuplicatesApi);

  protected readonly lines = signal<string[]>([]);
  private seq = 0;

  constructor() {
    // A (re-)loaded sheet clears the lines shown for the one before.
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.seq++;
      this.lines.set([]);
    });
  }

  protected show(): void {
    const sheet = this.session.sheetId();
    this.lines.set([]);
    const seq = ++this.seq;
    if (!sheet) return;
    this.api.load(sheet).subscribe({
      next: (l) => {
        if (seq === this.seq && this.session.sheetId() === sheet) this.lines.set(l);
      },
      error: () => undefined,
    });
  }
}
