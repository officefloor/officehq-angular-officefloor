import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  template: `
    @if (session.user(); as user) {
      <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
      <form (submit)="load($event)">
        <label for="sheet-id">Sheet id</label>
        <input
          id="sheet-id"
          data-testid="sheet-id-input"
          [value]="sheetId()"
          (input)="sheetId.set(value($event)); error.set('')"
        />
        <button type="submit" data-testid="sheet-load" [disabled]="!sheetId().trim()">Load</button>
      </form>
      @if (error()) {
        <p role="alert" data-testid="sheet-error">{{ error() }}</p>
      }
      @if (session.sheet(); as sheet) {
        <p>Sheet <strong data-testid="sheet-current-id">{{ sheet.id }}</strong></p>
      } @else {
        <p data-testid="sheet-none">No sheet loaded.</p>
      }
    } @else {
      <form (submit)="signIn($event)">
        <label for="signin-name">Your name</label>
        <input
          id="signin-name"
          data-testid="signin-name"
          [value]="name()"
          (input)="name.set(value($event))"
        />
        <button type="submit" data-testid="signin-submit" [disabled]="!name().trim()">
          Sign in
        </button>
      </form>
    }
  `,
})
export class Home {
  protected readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly sheetId = signal('');
  protected readonly error = signal('');

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected signIn(e: Event): void {
    e.preventDefault();
    if (this.name().trim()) this.session.signIn(this.name());
  }

  protected async load(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set('');
    if (!this.sheetId().trim()) return;
    try {
      await this.session.loadSheet(this.sheetId());
    } catch {
      this.error.set('The sheet could not be loaded.');
    }
  }
}
