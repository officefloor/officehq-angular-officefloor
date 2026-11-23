import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetStore } from '../../core/sheet-store';

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  template: `
    @if (session.user(); as user) {
      <section aria-label="Session">
        <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
      </section>
      <section aria-label="Sheet">
        <form (submit)="loadSheet($event)">
          <label for="sheet-id-input">Sheet id</label>
          <input
            id="sheet-id-input"
            data-testid="sheet-id-input"
            [value]="sheetId()"
            (input)="onSheetInput($event)"
          />
          <button type="submit" data-testid="sheet-load">Load</button>
        </form>
        @if (sheetError()) {
          <p role="alert" data-testid="sheet-error">{{ sheetError() }}</p>
        }
        @if (sheets.current(); as sheet) {
          <p>Sheet: <strong data-testid="sheet-current-id">{{ sheet.id }}</strong></p>
        } @else {
          <p data-testid="home-empty">No sheet loaded.</p>
        }
      </section>
    } @else {
      <form (submit)="signIn($event)" aria-label="Sign in">
        <label for="signin-name">Name</label>
        <input
          id="signin-name"
          data-testid="signin-name"
          [value]="name()"
          (input)="onNameInput($event)"
        />
        <button type="submit" data-testid="signin-submit">Sign in</button>
        @if (signinError()) {
          <p role="alert" data-testid="signin-error">{{ signinError() }}</p>
        }
      </form>
    }
  `,
})
export class Home {
  protected readonly session = inject(Session);
  protected readonly sheets = inject(SheetStore);
  protected readonly name = signal('');
  protected readonly signinError = signal('');
  protected readonly sheetId = signal('');
  protected readonly sheetError = signal('');

  protected onNameInput(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.signinError.set('');
  }

  protected onSheetInput(e: Event): void {
    this.sheetId.set((e.target as HTMLInputElement).value);
    this.sheetError.set('');
  }

  protected signIn(e: Event): void {
    e.preventDefault();
    this.signinError.set('');
    if (this.name().trim() === '') {
      this.signinError.set('Type a name to sign in.');
      return;
    }
    this.session.signIn(this.name());
  }

  protected async loadSheet(e: Event): Promise<void> {
    e.preventDefault();
    this.sheetError.set('');
    const id = this.sheetId().trim();
    if (id === '') {
      this.sheetError.set('Type a sheet id to load.');
      return;
    }
    try {
      await this.sheets.load(id);
    } catch {
      this.sheetError.set('The sheet could not be loaded.');
    }
  }
}
