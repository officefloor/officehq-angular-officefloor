import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { People } from '../people/people';

// The one screen at /: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  imports: [People],
  template: `
    @if (session.user(); as user) {
      <section aria-label="Session">
        <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
        <form (submit)="load($event)">
          <label for="sheet-id-input">Sheet id</label>
          <input
            id="sheet-id-input"
            data-testid="sheet-id-input"
            [value]="sheetInput()"
            (input)="sheetInput.set(inputValue($event)); sheetError.set(null)"
          />
          <button type="submit" data-testid="sheet-load" [disabled]="loading()">Load</button>
          @if (sheetError(); as err) {
            <p role="alert" data-testid="sheet-error">{{ err }}</p>
          }
        </form>
        @if (session.sheet(); as sheet) {
          <p>Sheet: <strong data-testid="sheet-current-id">{{ sheet }}</strong></p>
          <p>Today: <strong data-testid="sheet-today">{{ session.today() }}</strong></p>
          <form aria-label="Sheet today" (submit)="saveToday($event)">
            <label for="sheet-today-input">Change today</label>
            <input
              id="sheet-today-input"
              type="date"
              data-testid="sheet-today-input"
              [value]="todayInput()"
              (input)="todayInput.set(inputValue($event)); sheetError.set(null)"
            />
            <button type="submit" data-testid="sheet-today-save" [disabled]="loading()">Set today</button>
          </form>
          <p>Archived: <strong data-testid="sheet-archived">{{ session.archived() ? 'yes' : 'no' }}</strong></p>
          <button type="button" data-testid="sheet-archive" [disabled]="loading()" (click)="archive()">Archive sheet</button>
          <app-people />
        } @else {
          <p data-testid="sheet-none">No sheet loaded.</p>
        }
      </section>
    } @else {
      <form aria-label="Sign in" (submit)="signIn($event)">
        <label for="signin-name">Your name</label>
        <input
          id="signin-name"
          data-testid="signin-name"
          [value]="nameInput()"
          (input)="nameInput.set(inputValue($event)); signinError.set(null)"
        />
        <button type="submit" data-testid="signin-submit">Sign in</button>
        @if (signinError(); as err) {
          <p role="alert" data-testid="signin-error">{{ err }}</p>
        }
      </form>
    }
  `,
})
export class Home {
  protected readonly session = inject(Session);
  protected readonly nameInput = signal('');
  protected readonly sheetInput = signal('');
  protected readonly todayInput = signal('');
  protected readonly signinError = signal<string | null>(null);
  protected readonly sheetError = signal<string | null>(null);
  protected readonly loading = signal(false);

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected signIn(e: Event): void {
    e.preventDefault();
    this.signinError.set(this.session.signIn(this.nameInput()));
  }

  protected async load(e: Event): Promise<void> {
    e.preventDefault();
    if (this.loading()) return;
    this.sheetError.set(null);
    this.loading.set(true);
    try {
      this.sheetError.set(await this.session.loadSheet(this.sheetInput()));
    } finally {
      this.loading.set(false);
    }
  }

  protected async saveToday(e: Event): Promise<void> {
    e.preventDefault();
    if (this.loading()) return;
    this.sheetError.set(null);
    this.loading.set(true);
    try {
      this.sheetError.set(await this.session.setToday(this.todayInput() || (this.session.today() ?? '')));
    } finally {
      this.loading.set(false);
    }
  }

  protected async archive(): Promise<void> {
    if (this.loading()) return;
    this.sheetError.set(null);
    this.loading.set(true);
    try {
      this.sheetError.set(await this.session.archive());
    } finally {
      this.loading.set(false);
    }
  }
}
