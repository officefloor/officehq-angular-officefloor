import { Component, inject, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { Plans } from './plans';

/** The generate button: makes every plan's due DRAFT claims and shows how many were made. */
@Component({
  selector: 'app-generate-plans',
  template: `
    <div>
      <button type="button" data-testid="plan-generate" [disabled]="busy()" (click)="generate()">Generate plan claims</button>
      @if (made() !== null) {
        <p aria-live="polite">Made: <span data-testid="plan-generated-count">{{ made() }}</span></p>
      }
      @if (error()) {
        <p role="alert" data-testid="plan-generate-error">{{ error() }}</p>
      }
    </div>
  `,
})
export class GeneratePlans {
  private readonly plans = inject(Plans);
  protected readonly made = signal<number | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected async generate(): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    this.made.set(null);
    this.busy.set(true);
    try {
      this.made.set(await this.plans.generate());
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not generate the plans’ claims.'));
    } finally {
      this.busy.set(false);
    }
  }
}
