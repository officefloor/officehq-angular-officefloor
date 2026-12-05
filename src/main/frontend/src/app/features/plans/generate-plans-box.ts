import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Plans } from '../../core/plans';
import { Session } from '../../core/session';

// The generate button: for every plan on the sheet, in the order they were added, makes a DRAFT claim for every
// plan date up to its end and the sheet's today that has none yet, and shows how many were made.
@Component({
  selector: 'app-generate-plans-box',
  template: `
    <p>
      <button type="button" data-testid="plan-generate" [attr.aria-busy]="busy()" (click)="generate()">
        Generate plan claims
      </button>
      <span aria-live="polite">
        @if (made() !== null) {
          made <strong data-testid="plan-generated-count">{{ made() }}</strong>
        }
      </span>
    </p>
    @if (error()) {
      <p role="alert" data-testid="plan-generate-error">{{ error() }}</p>
    }
  `,
})
export class GeneratePlansBox {
  private readonly plans = inject(Plans);
  private readonly session = inject(Session);
  /** How many the last generate made; null while one runs or before any. */
  protected readonly made = signal<number | null>(null);
  /** A generate is waiting for its answer; another press meanwhile is ignored. */
  protected readonly busy = signal(false);
  protected readonly error = signal('');

  protected async generate(): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    this.made.set(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.busy.set(true);
    try {
      this.made.set(await this.plans.generate(sheet.id, this.session.user() ?? ''));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The plan claims could not be made.');
    } finally {
      this.busy.set(false);
    }
  }
}
