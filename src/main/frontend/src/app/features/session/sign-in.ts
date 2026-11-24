import { Component, inject, signal } from '@angular/core';
import { Session, errorMessage } from '../../core/session';

/** Sign in by typing a name; there is no password. */
@Component({
  selector: 'app-sign-in',
  template: `
    <form (submit)="submit($event)" aria-label="Sign in">
      <label for="signin-name">Your name</label>
      <input
        id="signin-name"
        data-testid="signin-name"
        autocomplete="name"
        [value]="name()"
        (input)="onInput($event)"
      />
      <button type="submit" data-testid="signin-submit" [disabled]="busy()">Sign in</button>
      @if (error()) {
        <p role="alert" data-testid="signin-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class SignIn {
  private readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onInput(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const name = this.name().trim();
    if (!name) {
      this.error.set('Enter your name.');
      return;
    }
    this.busy.set(true);
    try {
      await this.session.signIn(name);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not sign in.'));
    } finally {
      this.busy.set(false);
    }
  }
}
