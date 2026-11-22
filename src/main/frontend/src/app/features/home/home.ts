import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  template: `
    @if (session.user(); as user) {
      <section aria-label="Session">
        <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
      </section>
      <section aria-label="Sheet">
        <form (submit)="load($event)">
          <label for="sheet-id-input">Sheet id</label>
          <input
            id="sheet-id-input"
            data-testid="sheet-id-input"
            [value]="sheetIdInput()"
            (input)="sheetIdInput.set(value($event)); sheetError.set(null)"
          />
          <button type="submit" data-testid="sheet-load">Load</button>
        </form>
        @if (sheetError(); as err) {
          <p role="alert" data-testid="sheet-load-error">{{ err }}</p>
        }
        <p>
          Sheet: <strong data-testid="sheet-current-id">{{ sheets.current()?.id ?? '' }}</strong>
        </p>
      </section>
    } @else {
      <form (submit)="signIn($event)" aria-label="Sign in">
        <label for="signin-name">Your name</label>
        <input
          id="signin-name"
          data-testid="signin-name"
          [value]="nameInput()"
          (input)="nameInput.set(value($event)); signInError.set(null)"
        />
        <button type="submit" data-testid="signin-submit">Sign in</button>
        @if (signInError(); as err) {
          <p role="alert" data-testid="signin-error">{{ err }}</p>
        }
      </form>
    }
  `,
})
export class Home {
  protected readonly session = inject(Session);
  protected readonly sheets = inject(SheetService);

  protected readonly nameInput = signal('');
  protected readonly signInError = signal<string | null>(null);
  protected readonly sheetIdInput = signal('');
  protected readonly sheetError = signal<string | null>(null);

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected signIn(event: Event): void {
    event.preventDefault();
    this.signInError.set(null);
    if (!this.session.signIn(this.nameInput())) this.signInError.set('Type your name to sign in.');
  }

  protected async load(event: Event): Promise<void> {
    event.preventDefault();
    this.sheetError.set(null);
    const id = this.sheetIdInput().trim();
    const user = this.session.user();
    if (!id || !user) {
      this.sheetError.set('Type a sheet id to load.');
      return;
    }
    try {
      await this.sheets.load(id, user);
    } catch {
      this.sheetError.set('The sheet could not be loaded.');
    }
  }
}
