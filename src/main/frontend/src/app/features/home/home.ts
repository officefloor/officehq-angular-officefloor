import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { HeaderCounters } from '../header/header';
import { PeopleSection } from '../people/people';
import { PeriodsSection } from '../periods/periods';
import { RatesSection } from '../rates/rates';
import { SettingsSection } from '../settings/settings';
import { DelegationSection } from '../settings/delegation';
import { SummarySection } from '../summary/summary';

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  imports: [HeaderCounters, PeopleSection, PeriodsSection, RatesSection, SettingsSection, DelegationSection, SummarySection],
  template: `
    @if (session.user(); as user) {
      <section aria-label="Session">
        <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
        <form (submit)="load($event)">
          <label for="sheet-id">Sheet id</label>
          <input
            id="sheet-id"
            data-testid="sheet-id-input"
            [value]="sheetInput()"
            (input)="onSheetInput($event)"
          />
          <button type="submit" data-testid="sheet-load" [disabled]="loading()">Load</button>
          @if (sheetError(); as err) {
            <p role="alert" data-testid="sheet-error">{{ err }}</p>
          }
        </form>
        @if (session.sheet(); as sheet) {
          <app-header-counters />
          <p>Sheet <strong data-testid="sheet-current-id">{{ sheet.id }}</strong></p>
          <form (submit)="saveToday($event)" aria-label="Sheet today">
            <p>Today <strong data-testid="sheet-today">{{ sheet.today }}</strong></p>
            <label for="sheet-today-input">Change today</label>
            <input
              id="sheet-today-input"
              type="date"
              data-testid="sheet-today-input"
              [value]="todayInput()"
              (input)="onTodayInput($event)"
            />
            <button type="submit" data-testid="sheet-today-save" [disabled]="loading()">Set today</button>
          </form>
          <p>
            Archived <strong data-testid="sheet-archived">{{ sheet.archived ? 'yes' : 'no' }}</strong>
            <button type="button" data-testid="sheet-archive" [disabled]="loading()" (click)="archive()">
              Archive sheet
            </button>
          </p>
          <app-settings />
          <app-delegation />
          <app-rates />
          <app-periods />
          <app-summary />
          <app-people />
        } @else {
          <p data-testid="sheet-none">No sheet loaded.</p>
        }
      </section>
    } @else {
      <form (submit)="signIn($event)" aria-label="Sign in">
        <label for="signin-name">Your name</label>
        <input
          id="signin-name"
          data-testid="signin-name"
          [value]="nameInput()"
          (input)="onNameInput($event)"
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
  protected readonly signinError = signal<string | null>(null);
  protected readonly sheetError = signal<string | null>(null);
  protected readonly loading = signal(false);
  protected readonly todayInput = signal('');

  protected onNameInput(e: Event): void {
    this.nameInput.set((e.target as HTMLInputElement).value);
    this.signinError.set(null);
  }

  protected onSheetInput(e: Event): void {
    this.sheetInput.set((e.target as HTMLInputElement).value);
    this.sheetError.set(null);
  }

  protected onTodayInput(e: Event): void {
    this.todayInput.set((e.target as HTMLInputElement).value);
    this.sheetError.set(null);
  }

  protected async saveToday(e: Event): Promise<void> {
    e.preventDefault();
    if (this.loading()) return; // a second submit before the first has answered
    this.sheetError.set(null);
    const today = this.todayInput().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(today)) {
      this.sheetError.set('Pick a date (yyyy-mm-dd) for today.');
      return;
    }
    this.loading.set(true);
    try {
      await this.session.setToday(today);
    } catch {
      this.sheetError.set('Today could not be changed.');
    } finally {
      this.loading.set(false);
    }
  }

  protected async archive(): Promise<void> {
    if (this.loading()) return; // a second press before the first has answered
    this.sheetError.set(null);
    this.loading.set(true);
    try {
      await this.session.archive();
    } catch {
      this.sheetError.set('The sheet could not be archived.');
    } finally {
      this.loading.set(false);
    }
  }

  protected signIn(e: Event): void {
    e.preventDefault();
    this.signinError.set(null);
    const name = this.nameInput().trim();
    if (!name) {
      this.signinError.set('Type your name to sign in.');
      return;
    }
    this.session.signIn(name);
  }

  protected async load(e: Event): Promise<void> {
    e.preventDefault();
    if (this.loading()) return; // a second submit before the first has answered
    this.sheetError.set(null);
    const id = this.sheetInput().trim();
    if (!id) {
      this.sheetError.set('Type a sheet id to load.');
      return;
    }
    this.loading.set(true);
    try {
      await this.session.loadSheet(id);
    } catch {
      this.sheetError.set('The sheet could not be loaded.');
    } finally {
      this.loading.set(false);
    }
  }
}
