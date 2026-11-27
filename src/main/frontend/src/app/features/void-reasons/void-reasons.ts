import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session, VoidReason } from '../../core/session';

// The sheet's void reasons: while the list is not empty, voiding a claim needs one of them. A blank reason or
// one already on the list is refused.
@Component({
  imports: [FigurePipe],
  selector: 'app-void-reasons',
  template: `
    <section aria-labelledby="void-reasons-heading">
      <h2 id="void-reasons-heading">Void reasons</h2>
      <form aria-label="Add a void reason" (submit)="add($event)">
        <label for="void-reason-text">Reason</label>
        <input id="void-reason-text" data-testid="void-reason-text" [value]="text()"
          (input)="text.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="void-reason-add" [disabled]="saving()">Add void reason</button>
        @if (error(); as err) {
          <p role="alert" data-testid="void-reason-error">{{ err | figure }}</p>
        }
      </form>
      <ul aria-label="Void reasons">
        @for (r of reasons(); track r.reason) {
          <li [attr.data-testid]="'void-reason-row-' + r.reason">{{ r.reason | figure }}</li>
        } @empty {
          <li>No void reasons.</li>
        }
      </ul>
    </section>
  `,
})
export class VoidReasons {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly reasons = input.required<VoidReason[]>();

  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);

  constructor() {
    // a different sheet clears the form
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.text.set('');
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
      this.error.set(await this.session.addVoidReason(this.text()));
    } finally {
      this.saving.set(false);
    }
  }
}
