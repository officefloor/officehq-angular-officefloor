import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { Settings } from './settings.service';

/** The sheet's list of void reasons: while it is not empty, voiding a claim needs a reason chosen from it. */
@Component({
  selector: 'app-void-reasons',
  template: `
    <section aria-labelledby="void-reasons-heading">
      <h2 id="void-reasons-heading">Void reasons</h2>
      <form (submit)="submit($event)" aria-label="Add a void reason">
        <label for="void-reason-text">Void reason</label>
        <input id="void-reason-text" data-testid="void-reason-text" [value]="text()" (input)="onInput($event)" />
        <button type="submit" data-testid="void-reason-add" [disabled]="busy()">Add void reason</button>
        @if (error(); as err) {
          <p role="alert" data-testid="void-reason-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Void reasons (a void needs one while there are any)">
        @for (r of settings.voidReasons(); track r) {
          <li [attr.data-testid]="'void-reason-row-' + r"><span data-testid="void-reason-value">{{ r }}</span></li>
        }
      </ul>
    </section>
  `,
})
export class VoidReasonsSection {
  protected readonly settings = inject(Settings);
  private readonly session = inject(Session);
  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.text.set('');
        this.error.set(null);
      });
    });
  }

  protected onInput(e: Event): void {
    this.text.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const reason = this.text().trim();
    if (!reason) {
      this.error.set('Type the void reason.');
      return;
    }
    if (this.settings.voidReasons().includes(reason)) {
      this.error.set(`The void reason ${reason} is already on the list.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.addVoidReason(reason);
      this.text.set('');
    } catch (err: unknown) {
      this.error.set(
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : 'The void reason could not be added.',
      );
    } finally {
      this.busy.set(false);
    }
  }
}
