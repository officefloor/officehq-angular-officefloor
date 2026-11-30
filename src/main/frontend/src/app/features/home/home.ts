import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, linkedSignal, signal } from '@angular/core';
import { Session } from '../../core/session';
import { ClaimsStore } from '../claims/claims-store';
import { People } from '../people/people';
import { PeopleStore } from '../people/people-store';
import { Periods } from '../periods/periods';
import { PeriodsStore } from '../periods/periods-store';
import { Rates } from '../rates/rates';
import { RatesStore } from '../rates/rates-store';
import { Settings } from '../settings/settings';
import { PolicyVersions } from '../settings/policy-versions';
import { SettingsStore } from '../settings/settings-store';
import { Summary } from '../summary/summary';
import { HeaderCounters } from '../header/header-counters';
import { Consolidated } from '../consolidated/consolidated';
import { TreeSearch } from '../search/tree-search';
import { Holidays } from '../holidays/holidays';
import { HolidaysStore } from '../holidays/holidays-store';
import { PlanGenerate } from '../plans/plan-generate';
import { PlansStore } from '../plans/plans-store';
import { VoidReasons } from '../void-reasons/void-reasons';
import { Grades } from '../grades/grades';
import { GradesStore } from '../grades/grades-store';
import { Notes } from '../notes/notes';
import { NotesStore } from '../notes/notes-store';
import { AuditViewer } from '../audit/audit-viewer';
import { Activity } from '../audit/activity';
import { VoidReasonsStore } from '../void-reasons/void-reasons-store';
import { Templates } from '../templates/templates';
import { Pools } from '../pools/pools';
import { PoolsStore } from '../pools/pools-store';
import { Crews } from '../crews/crews';
import { CrewsStore } from '../crews/crews-store';
import { TemplatesStore } from '../templates/templates-store';
import { Dups } from '../dups/dups';
import { SnapshotCompare } from '../snapshots/snapshot-compare';
import { SheetCompare } from '../snapshots/sheet-compare';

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
  imports: [Dups, SnapshotCompare, SheetCompare, TreeSearch, PlanGenerate, AuditViewer, Activity, Consolidated, HeaderCounters, Crews, Holidays, People, Periods, Pools, Rates, Settings, PolicyVersions, Summary, Templates, VoidReasons, Grades, Notes],
  template: `
    <app-header-counters />
    <app-consolidated />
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
            <span>Today <strong data-testid="sheet-today">{{ session.sheetToday() }}</strong></span>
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
          <form (submit)="setAsOf($event)" class="inline" aria-label="As-of view">
            <span>As of <strong data-testid="sheet-asof">{{ session.asOf() ?? '' }}</strong></span>
            <label for="asof-date">Show the sheet as of</label>
            <input
              id="asof-date"
              type="date"
              data-testid="asof-date"
              [value]="asOfInput()"
              (input)="asOfInput.set($any($event.target).value); asOfError.set(null)"
            />
            <button type="submit" data-testid="asof-set" [disabled]="loading()">Set as-of</button>
            <button type="button" data-testid="asof-clear" [disabled]="loading()" (click)="clearAsOf()">Clear as-of</button>
          </form>
          @if (asOfError(); as err) {
            <p role="alert" class="error" data-testid="asof-error">{{ err }}</p>
          }
          <form (submit)="setPreview($event)" class="inline" aria-label="Preview date">
            <span>Preview <strong data-testid="sheet-preview">{{ session.preview() ?? '' }}</strong></span>
            <label for="preview-date">Show the figures as if today were</label>
            <input
              id="preview-date"
              type="date"
              data-testid="preview-date"
              [value]="previewInput()"
              (input)="previewInput.set($any($event.target).value); previewError.set(null)"
            />
            <button type="submit" data-testid="preview-set">Set preview</button>
            <button type="button" data-testid="preview-clear" (click)="clearPreview()">Clear preview</button>
          </form>
          @if (previewError(); as err) {
            <p role="alert" class="error" data-testid="preview-error">{{ err }}</p>
          }
          <form (submit)="saveLocale($event)" class="inline" aria-label="Your locale">
            <span>Locale <strong data-testid="user-locale-current">{{ session.locale() }}</strong></span>
            <label for="user-locale">Show figures as</label>
            <select
              id="user-locale"
              data-testid="user-locale"
              (change)="localeInput.set($any($event.target).value); localeError.set(null)"
            >
              <option value="en" [selected]="localeInput() === 'en'">en (1234.56)</option>
              <option value="de" [selected]="localeInput() === 'de'">de (1.234,56)</option>
            </select>
            <button type="submit" data-testid="user-locale-save" [disabled]="loading()">Save locale</button>
          </form>
          @if (localeError(); as err) {
            <p role="alert" class="error" data-testid="user-locale-error">{{ err }}</p>
          }
          <div class="inline" aria-label="Sheet archive">
            <span>Parent <strong data-testid="sheet-parent">{{ settings.parent() }}</strong></span>
            <span>Archived <strong data-testid="sheet-archived">{{ session.archived() ? 'yes' : 'no' }}</strong></span>
            <button type="button" data-testid="sheet-archive" [disabled]="loading()" (click)="archive()">Archive sheet</button>
          </div>
          <form (submit)="cloneSheet($event)" class="inline" aria-label="Clone sheet">
            <label for="sheet-clone-to">Clone to sheet id</label>
            <input
              id="sheet-clone-to"
              data-testid="sheet-clone-to"
              [value]="cloneInput()"
              (input)="cloneInput.set($any($event.target).value); sheetError.set(null)"
            />
            <button type="submit" data-testid="sheet-clone" [disabled]="loading()">Clone sheet</button>
            <span>Last clone made <strong data-testid="sheet-cloned-to">{{ clonedTo() ?? '' }}</strong></span>
          </form>
        </section>
        <app-settings />
        <app-policy-versions />
        <app-rates />
        <app-grades />
        <app-holidays />
        <app-void-reasons />
        <app-notes />
        <app-templates />
        <app-periods />
        <app-plan-generate />
        <app-tree-search />
        <app-people />
        <app-dups />
        <app-snapshot-compare />
        <app-sheet-compare />
        <app-pools />
        <app-crews />
        <app-summary />
        <app-audit-viewer />
        <app-activity />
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
  protected readonly settings = inject(SettingsStore);
  private readonly holidays = inject(HolidaysStore);
  private readonly voidReasons = inject(VoidReasonsStore);
  private readonly grades = inject(GradesStore);
  private readonly notes = inject(NotesStore);
  private readonly templates = inject(TemplatesStore);
  private readonly pools = inject(PoolsStore);
  private readonly crews = inject(CrewsStore);
  private readonly plans = inject(PlansStore);
  protected readonly nameInput = signal('');
  protected readonly sheetInput = signal('');
  protected readonly signinError = signal<string | null>(null);
  protected readonly sheetError = signal<string | null>(null);
  protected readonly loading = signal(false);
  protected readonly todayInput = signal('');
  protected readonly asOfInput = signal('');
  protected readonly asOfError = signal<string | null>(null);
  protected readonly previewInput = signal('');
  protected readonly previewError = signal<string | null>(null);
  protected readonly cloneInput = signal('');
  /** The locale chosen in the select; follows the saved locale until changed. */
  protected readonly localeInput = linkedSignal(() => this.session.locale());
  protected readonly localeError = signal<string | null>(null);
  /** The id the active sheet was last cloned to from this screen; null for none. */
  protected readonly clonedTo = signal<string | null>(null);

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
      const before = this.session.sheetId();
      await this.session.loadSheet(this.sheetInput());
      if (this.session.sheetId() !== before) this.clonedTo.set(null);
      await this.reloadAll();
    } catch (e) {
      this.sheetError.set(e instanceof Error && !('status' in e) ? e.message : 'The sheet could not be loaded.');
    } finally {
      this.loading.set(false);
    }
  }

  /** Re-reads everything on the active sheet (as of the as-of date, while one is set). */
  private async reloadAll(): Promise<void> {
    const sheetId = this.session.sheetId();
    if (!sheetId) return;
    await Promise.all([this.people.load(sheetId), this.claims.load(sheetId), this.rates.load(sheetId), this.periods.load(sheetId), this.settings.load(sheetId), this.holidays.load(sheetId), this.voidReasons.load(sheetId), this.grades.load(sheetId), this.notes.load(sheetId), this.templates.load(sheetId), this.pools.load(sheetId), this.crews.load(sheetId), this.plans.load(sheetId)]);
  }

  /** Shows the sheet as of the typed date, on this screen only. */
  protected async setAsOf(event: Event): Promise<void> {
    event.preventDefault();
    if (this.loading()) return;
    this.asOfError.set(null);
    try {
      this.session.setAsOf(this.asOfInput());
    } catch (e) {
      this.asOfError.set(e instanceof Error ? e.message : 'Enter the as-of date as yyyy-mm-dd.');
      return;
    }
    await this.reload('The sheet could not be shown as of that date.');
  }

  /** Shows the sheet as it is now again. */
  protected async clearAsOf(): Promise<void> {
    if (this.loading()) return;
    this.asOfError.set(null);
    this.session.setAsOf(null);
    await this.reload('The sheet could not be loaded.');
  }

  /** Shows every figure as if the sheet's today were the typed date, on this screen only. */
  protected setPreview(event: Event): void {
    event.preventDefault();
    this.previewError.set(null);
    try {
      this.session.setPreview(this.previewInput());
    } catch (e) {
      this.previewError.set(e instanceof Error ? e.message : 'Enter the preview date as yyyy-mm-dd.');
    }
  }

  /** Shows the figures at the sheet's real today again. */
  protected clearPreview(): void {
    this.previewError.set(null);
    this.session.setPreview(null);
  }

  private async reload(failure: string): Promise<void> {
    this.loading.set(true);
    try {
      await this.reloadAll();
    } catch {
      this.asOfError.set(failure);
    } finally {
      this.loading.set(false);
    }
  }

  /** Saves the signed-in user's locale: how figures are shown to them. */
  protected async saveLocale(event: Event): Promise<void> {
    event.preventDefault();
    if (this.loading()) return;
    this.localeError.set(null);
    this.loading.set(true);
    try {
      await this.session.saveLocale(this.localeInput());
    } catch (e) {
      this.localeError.set(errorText(e, 'The locale could not be saved.'));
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

  protected async cloneSheet(event: Event): Promise<void> {
    event.preventDefault();
    if (this.loading()) return;
    this.sheetError.set(null);
    this.clonedTo.set(null);
    this.loading.set(true);
    try {
      this.clonedTo.set(await this.session.cloneTo(this.cloneInput()));
    } catch (e) {
      this.sheetError.set(errorText(e, 'The sheet could not be cloned.'));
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
