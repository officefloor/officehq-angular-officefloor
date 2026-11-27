import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';

// The button that generates every plan's claims due so far, and how many it made.
@Component({
  imports: [FigurePipe],
  selector: 'app-plan-generate',
  template: `
    <section aria-labelledby="plans-heading">
      <h2 id="plans-heading">Plans</h2>
      <button type="button" data-testid="plan-generate" [disabled]="generating()" (click)="generate()">
        Generate plan claims
      </button>
      <p role="status">Made: <span data-testid="plan-generated-count">{{ (generated() ?? '') | figure }}</span></p>
      @if (error(); as err) {
        <p role="alert" data-testid="plan-generate-error">{{ err | figure }}</p>
      }
    </section>
  `,
})
export class PlanGenerate {
  private readonly session = inject(Session);

  readonly sheetId = input.required<string>();

  protected readonly generated = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly generating = signal(false);

  constructor() {
    // a different sheet clears the result
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.generated.set(null);
        this.error.set(null);
      });
    });
  }

  protected async generate(): Promise<void> {
    if (this.generating()) return;
    this.error.set(null);
    this.generated.set(null);
    this.generating.set(true);
    try {
      const result = await this.session.generatePlans();
      if (typeof result === 'string') this.error.set(result);
      else this.generated.set(result);
    } finally {
      this.generating.set(false);
    }
  }
}
