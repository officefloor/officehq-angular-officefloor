import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { HeaderBar } from '../header/header-bar';
import { PeoplePanel } from '../people/people-panel';
import { PeriodsPanel } from '../periods/periods-panel';
import { RatesPanel } from '../rates/rates-panel';
import { SettingsPanel } from '../settings/settings-panel';
import { SummaryPanel } from '../summary/summary-panel';

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  imports: [HeaderBar, PeoplePanel, PeriodsPanel, RatesPanel, SettingsPanel, SummaryPanel],
  template: `
    <app-header-bar />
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
        <p>Today <strong data-testid="sheet-today">{{ sheet.today }}</strong></p>
        <form (submit)="saveToday($event)">
          <label for="sheet-today">Change today</label>
          <input
            id="sheet-today"
            type="date"
            data-testid="sheet-today-input"
            [value]="todayInput()"
            (input)="todayInput.set(value($event)); error.set('')"
          />
          <button type="submit" data-testid="sheet-today-save">Set today</button>
        </form>
        <app-settings-panel />
        <app-rates-panel />
        <app-periods-panel />
        <app-summary-panel />
        <app-people-panel />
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
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);
  protected readonly todayInput = signal('');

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

  protected async saveToday(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.busy.set(true);
    try {
      await this.session.setToday(this.todayInput());
    } catch {
      this.error.set('Today must be a date (yyyy-mm-dd).');
    } finally {
      this.busy.set(false);
    }
  }
}
