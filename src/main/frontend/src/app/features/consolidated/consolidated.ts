import { Component, effect, inject, signal } from '@angular/core';
import { ConsolidatedDto, SheetStore } from '../../core/sheet-store';

// The active sheet's consolidated figures over itself and all its descendants (a sheet with no
// children shows its own figures). Re-read from the server each time the sheet is shown afresh; while an
// as-of date is set, every sheet of the tree is taken as it stood at the end of that day.
@Component({
  selector: 'app-consolidated',
  template: `
    <section aria-label="Consolidated figures">
      <h2>Consolidated (this sheet and its descendants)</h2>
      <ul>
        <li>People: <strong data-testid="consolidated-people-count">{{ figures()?.peopleCount ?? '' }}</strong></li>
        <li>Due total: <strong data-testid="consolidated-due-total">{{ figures()?.dueTotal ?? '' }}</strong></li>
        <li>Overdue total: <strong data-testid="consolidated-overdue-total">{{ figures()?.overdueTotal ?? '' }}</strong></li>
      </ul>
    </section>
  `,
})
export class Consolidated {
  private readonly sheets = inject(SheetStore);
  protected readonly figures = signal<ConsolidatedDto | null>(null);
  private seq = 0;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      const asOf = this.sheets.asOf();
      if (!sheet) return;
      void this.fetch(sheet.id, asOf);
    });
  }

  private async fetch(id: string, asOf: string): Promise<void> {
    const mine = ++this.seq;
    this.figures.set(null);
    try {
      const got = await this.sheets.consolidated(id, asOf);
      if (mine === this.seq) this.figures.set(got);
    } catch {
      // left blank: the figures are read again when the sheet next changes
    }
  }
}
