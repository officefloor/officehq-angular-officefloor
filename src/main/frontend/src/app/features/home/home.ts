import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { ClaimsStore } from '../claims/claims-store';
import { People } from '../people/people';
import { PeopleStore } from '../people/people-store';
import { Periods } from '../periods/periods';
import { PeriodsStore } from '../periods/periods-store';
import { Rates } from '../rates/rates';
import { RatesStore } from '../rates/rates-store';
import { Settings } from '../settings/settings';
import { SettingsStore } from '../settings/settings-store';
import { Summary } from '../summary/summary';
import { HeaderCounters } from '../header/header-counters';

/** The server's reason for a refusal when it gave one, else the fallback. */
function errorText(e: unknown, fallback: string): string {
  if (e instanceof HttpErrorResponse) {
    const body: unknown = e.error;
    if (body && typeof body === 'object' && 'error' in body && typeof body.error === 'string') return body.error;
    return fallback;
  }
  return e instanceof Error ? e.message : fallback;
}

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  imports: [HeaderCounters, People, Periods, Rates, Settings, Summary],
  template: `
    <app-header-counters />
    @if (session.user(); as user) {
      <section aria-label="Session" class="bar">
        <span>Signed in as <strong data-testid="current-user">{{ user }}</strong></span>
        <form (submit)="load($event)" class="inline">
          <label for="sheet-id-input">Sheet id</label>
          <input
            id="sheet-id-input"
            data-testid="sheet-id-input"
            [value]="sheetInput()"
            (input)="sheetInput.set($any($event.target).value); sheetError.set(null)"
          />
          <button type="submit" data-testid="sheet-load" [disabled]="loading()">Load</button>
        </form>
        @if (sheetError(); as err) {
          <p role="alert" class="error" data-testid="sheet-error">{{ err }}</p>
        }
      </section>
      @if (session.sheetId(); as sheet) {
        <section aria-label="Sheet">
          <h1>Sheet <span data-testid="sheet-current-id">{{ sheet }}</span></h1>
          <form (submit)="saveToday($event)" class="inline" aria-label="Sheet today">
            <span>Today <strong data-testid="sheet-today">{{ session.today() }}</strong></span>
            <label for="sheet-today-input">Change today</label>
            <input
              id="sheet-today-input"
              type="date"
              data-testid="sheet-today-input"
              [value]="todayInput()"
              (input)="todayInput.set($any($event.target).value); sheetError.set(null)"
            />
            <button type="submit" data-testid="sheet-today-save" [disabled]="loading()">Set today</button>
          </form>
          <div class="inline" aria-label="Sheet archive">
            <span>Archived <strong data-testid="sheet-archived">{{ session.archived() ? 'yes' : 'no' }}</strong></span>
            <button type="button" data-testid="sheet-archive" [disabled]="loading()" (click)="archive()">Archive sheet</button>
          </div>
        </section>
        <app-settings />
        <app-rates />
        <app-periods />
        <app-people />
        <app-summary />
      } @else {
        <p data-testid="sheet-none">Load a sheet to begin.</p>
      }
    } @else {
      <form (submit)="signIn($event)" class="inline" aria-label="Sign in">
        <label for="signin-name">Your name</label>
        <input
          id="signin-name"
          data-testid="signin-name"
          [value]="nameInput()"
          (input)="nameInput.set($any($event.target).value); signinError.set(null)"
        />
        <button type="submit" data-testid="signin-submit">Sign in</button>
      </form>
      @if (signinError(); as err) {
        <p role="alert" class="error" data-testid="signin-error">{{ err }}</p>
      }
    }
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .bar { display: flex; gap: 1.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; }
  `,
})
export class Home {
  protected readonly session = inject(Session);
  private readonly people = inject(PeopleStore);
  private readonly claims = inject(ClaimsStore);
  private readonly rates = inject(RatesStore);
  private readonly periods = inject(PeriodsStore);
  private readonly settings = inject(SettingsStore);
  protected readonly nameInput = signal('');
  protected readonly sheetInput = signal('');
  protected readonly signinError = signal<string | null>(null);
  protected readonly sheetError = signal<string | null>(null);
  protected readonly loading = signal(false);
  protected readonly todayInput = signal('');

  protected signIn(event: Event): void {
    event.preventDefault();
    this.signinError.set(null);
    if (!this.session.signIn(this.nameInput())) this.signinError.set('Enter your name.');
  }

  protected async load(event: Event): Promise<void> {
    event.preventDefault();
    if (this.loading()) return;
    this.sheetError.set(null);
    this.loading.set(true);
    try {
      await this.session.loadSheet(this.sheetInput());
      const sheetId = this.session.sheetId()!;
      await Promise.all([this.people.load(sheetId), this.claims.load(sheetId), this.rates.load(sheetId), this.periods.load(sheetId), this.settings.load(sheetId)]);
    } catch (e) {
      this.sheetError.set(e instanceof Error && !('status' in e) ? e.message : 'The sheet could not be loaded.');
    } finally {
      this.loading.set(false);
    }
  }

  protected async archive(): Promise<void> {
    if (this.loading()) return;
    this.sheetError.set(null);
    this.loading.set(true);
    try {
      await this.session.archive();
    } catch (e) {
      this.sheetError.set(errorText(e, 'The sheet could not be archived.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected async saveToday(event: Event): Promise<void> {
    event.preventDefault();
    if (this.loading()) return;
    this.sheetError.set(null);
    this.loading.set(true);
    try {
      await this.session.setToday(this.todayInput());
      // A change of today may close periods past their grace days.
      const sheetId = this.session.sheetId();
      if (sheetId) await this.periods.load(sheetId);
    } catch (e) {
      this.sheetError.set(e instanceof Error && !('status' in e) ? e.message : "The sheet's today could not be changed.");
    } finally {
      this.loading.set(false);
    }
  }
}
