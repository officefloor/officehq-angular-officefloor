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
          <form aria-label="As of" (submit)="setAsOf($event)">
            <label for="asof-date">Show as of</label>
            <input
              id="asof-date"
              type="date"
              data-testid="asof-date"
              [value]="asOfInput()"
              (input)="asOfInput.set(inputValue($event)); asOfError.set(null)"
            />
            <button type="submit" data-testid="asof-set" [disabled]="loading()">Set as-of</button>
            <button type="button" data-testid="asof-clear" [disabled]="loading()" (click)="clearAsOf()">Clear as-of</button>
            <p>As of: <strong data-testid="sheet-asof">{{ session.asOf() ?? '' }}</strong></p>
            @if (asOfError(); as err) {
              <p role="alert" data-testid="asof-error">{{ err }}</p>
            }
          </form>
          <p>Parent sheet: <strong data-testid="sheet-parent">{{ session.parent() ?? '' }}</strong></p>
          <p>Archived: <strong data-testid="sheet-archived">{{ session.archived() ? 'yes' : 'no' }}</strong></p>
          <button type="button" data-testid="sheet-archive" [disabled]="loading()" (click)="archive()">Archive sheet</button>
          <form aria-label="Clone sheet" (submit)="cloneSheet($event)">
            <label for="sheet-clone-to">Clone to sheet</label>
            <input
              id="sheet-clone-to"
              data-testid="sheet-clone-to"
              [value]="cloneInput()"
              (input)="cloneInput.set(inputValue($event)); sheetError.set(null)"
            />
            <button type="submit" data-testid="sheet-clone" [disabled]="loading()">Clone sheet</button>
            <p>Cloned to: <strong data-testid="sheet-cloned-to">{{ clonedTo() ?? '' }}</strong></p>
          </form>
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
  protected readonly asOfInput = signal('');
  protected readonly asOfError = signal<string | null>(null);
  protected readonly signinError = signal<string | null>(null);
  protected readonly sheetError = signal<string | null>(null);
  protected readonly loading = signal(false);
  protected readonly cloneInput = signal('');
  /** The id the last clone went to; cleared while a clone runs and when another sheet is loaded. */
  protected readonly clonedTo = signal<string | null>(null);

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
    this.clonedTo.set(null);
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

  protected async setAsOf(e: Event): Promise<void> {
    e.preventDefault();
    await this.changeAsOf(this.asOfInput());
  }

  protected async clearAsOf(): Promise<void> {
    await this.changeAsOf(null);
  }

  private async changeAsOf(date: string | null): Promise<void> {
    if (this.loading()) return;
    this.asOfError.set(null);
    this.loading.set(true);
    try {
      this.asOfError.set(await this.session.setAsOf(date));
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

  protected async cloneSheet(e: Event): Promise<void> {
    e.preventDefault();
    if (this.loading()) return;
    this.sheetError.set(null);
    this.clonedTo.set(null);
    this.loading.set(true);
    try {
      const to = this.cloneInput().trim();
      const err = await this.session.cloneTo(to);
      if (err === null) this.clonedTo.set(to);
      else this.sheetError.set(err);
    } finally {
      this.loading.set(false);
    }
  }
}
