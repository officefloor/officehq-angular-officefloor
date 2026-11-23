import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetStore } from '../../core/sheet-store';
import { BulkOpen } from '../claims/bulk-open';
import { BulkSettle } from '../claims/bulk-settle';
import { PasteClaims } from '../claims/paste-claims';
import { Delegations } from '../delegations/delegations';
import { Header } from '../header/header';
import { People } from '../people/people';
import { Periods } from '../periods/periods';
import { Rates } from '../rates/rates';
import { Settings } from '../settings/settings';
import { Summary } from '../summary/summary';

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  imports: [BulkOpen, BulkSettle, PasteClaims, Delegations, Header, People, Periods, Rates, Settings, Summary],
  template: `
    @if (session.user(); as user) {
      <app-header />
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
          <p>Today: <strong data-testid="sheet-today">{{ sheet.today }}</strong></p>
          <p>Archived: <strong data-testid="sheet-archived">{{ sheet.archived }}</strong></p>
          <button type="button" data-testid="sheet-archive" (click)="archive()">Archive sheet</button>
          <form (submit)="saveToday($event)" aria-label="Sheet today">
            <label for="sheet-today-input">Change today</label>
            <input
              id="sheet-today-input"
              type="date"
              data-testid="sheet-today-input"
              [value]="todayInput()"
              (input)="onTodayInput($event)"
            />
            <button type="submit" data-testid="sheet-today-save">Set today</button>
          </form>
          <app-summary />
          <app-settings />
          <app-delegations />
          <app-rates />
          <app-periods />
          <app-bulk-open />
          <app-bulk-settle />
          <app-paste-claims />
          <app-people />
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
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  protected readonly signinError = signal('');
  protected readonly sheetId = signal('');
  protected readonly sheetError = signal('');
  protected readonly todayInput = signal('');

  constructor() {
    // The today field starts at the loaded sheet's today each time the sheet (or its today) changes.
    effect(() => this.todayInput.set(this.sheets.today()));
  }

  protected onTodayInput(e: Event): void {
    this.todayInput.set((e.target as HTMLInputElement).value);
    this.sheetError.set('');
  }

  protected async saveToday(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      await this.storeToday();
    } finally {
      this.busy = false;
    }
  }

  private async storeToday(): Promise<void> {
    this.sheetError.set('');
    const today = this.todayInput().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(today)) {
      this.sheetError.set('Type a date (yyyy-mm-dd) for today.');
      return;
    }
    try {
      await this.sheets.setToday(today);
    } catch {
      this.sheetError.set(
        this.sheets.current()?.archived === 'yes'
          ? 'Today could not be changed: the sheet is archived.'
          : 'Today could not be changed: it must be a real date.',
      );
    }
  }

  protected async archive(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.sheetError.set('');
    try {
      await this.sheets.archive();
    } catch {
      this.sheetError.set('The sheet could not be archived: only a steward may, and only once.');
    } finally {
      this.busy = false;
    }
  }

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
