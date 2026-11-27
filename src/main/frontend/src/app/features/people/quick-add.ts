import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';

// The quick-add bar: a name and an amount make a DRAFT claim dated the sheet's today for that person,
// adding the person (with the sheet's default grade) first when the name is not on the sheet.
@Component({
  imports: [FigurePipe],
  selector: 'app-quick-add',
  template: `
    <form aria-label="Quick add claim" (submit)="submit($event)">
      <label for="quick-name">Name</label>
      <input
        id="quick-name"
        data-testid="quick-name"
        [value]="name()"
        (input)="name.set(value($event)); error.set(null)"
      />
      <label for="quick-amount">Amount</label>
      <input
        id="quick-amount"
        data-testid="quick-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="amount.set(value($event)); error.set(null)"
      />
      <button type="submit" data-testid="quick-submit" [disabled]="saving()">Quick add</button>
      @if (error(); as err) {
        <p role="alert" data-testid="quick-error">{{ err | figure }}</p>
      }
    </form>
  `,
})
export class QuickAdd {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();

  protected readonly name = signal('');
  protected readonly amount = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the bar
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.name.set('');
        this.amount.set('');
        this.error.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const err = await this.session.quickAdd(this.name(), this.amount());
      if (err) this.error.set(err);
      else {
        this.name.set('');
        this.amount.set('');
      }
    } finally {
      this.saving.set(false);
    }
  }
}
