import { Component, inject, signal } from '@angular/core';
import { PlansStore } from './plans-store';

// The generate button: makes the plans' draft claims that are due and shows how many were made.
@Component({
  selector: 'app-plan-generate',
  template: `
    <section aria-labelledby="plans-heading" class="inline">
      <h2 id="plans-heading">Plans</h2>
      <button type="button" data-testid="plan-generate" (click)="generate()" [disabled]="busy()">Generate plan claims</button>
      <span role="status">@if (made() !== null) {Made }<strong data-testid="plan-generated-count">{{ made() ?? '' }}</strong></span>
      @if (error(); as err) {
        <p role="alert" class="error" data-testid="plan-generate-error">{{ err }}</p>
      }
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; margin: 0; }
  `,
})
export class PlanGenerate {
  private readonly store = inject(PlansStore);
  protected readonly made = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async generate(): Promise<void> {
    if (this.busy()) return;
    this.error.set(null);
    this.made.set(null);
    this.busy.set(true);
    try {
      this.made.set(await this.store.generate());
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The claims could not be made.');
    } finally {
      this.busy.set(false);
    }
  }
}
