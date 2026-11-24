import { Component, effect, inject, linkedSignal, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetStore } from '../../core/sheet-store';
import { LOCALES, UserLocale } from '../../core/user-locale';
import { BulkOpen } from '../claims/bulk-open';
import { BulkSettle } from '../claims/bulk-settle';
import { BulkVoid } from '../claims/bulk-void';
import { BulkReassign } from '../claims/bulk-reassign';
import { BulkRedate } from '../claims/bulk-redate';
import { PasteClaims } from '../claims/paste-claims';
import { GeneratePlans } from '../plans/generate-plans';
import { Delegations } from '../delegations/delegations';
import { Holidays } from '../holidays/holidays';
import { VoidReasons } from '../void-reasons/void-reasons';
import { Grades } from '../grades/grades';
import { Notes } from '../notes/notes';
import { Templates } from '../templates/templates';
import { Pools } from '../pools/pools';
import { Crews } from '../crews/crews';
import { AuditViewer } from '../audit/audit-viewer';
import { ActivityViewer } from '../activity/activity-viewer';
import { Header } from '../header/header';
import { Dashboard } from '../dashboard/dashboard';
import { Consolidated } from '../consolidated/consolidated';
import { TreeSearch } from '../consolidated/tree-search';
import { DuplicateClaims } from '../dups/duplicate-claims';
import { People } from '../people/people';
import { Periods } from '../periods/periods';
import { Rates } from '../rates/rates';
import { ImportRates } from '../rates/import-rates';
import { ImportOpenings } from '../periods/import-openings';
import { Settings } from '../settings/settings';
import { Summary } from '../summary/summary';
import { SnapshotCompare } from '../snapshots/snapshot-compare';
import { SheetCompare } from '../summary/sheet-compare';

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  imports: [Dashboard, DuplicateClaims, AuditViewer, ActivityViewer, ImportRates, ImportOpenings, Consolidated, TreeSearch, BulkOpen, BulkSettle, BulkVoid, BulkReassign, BulkRedate, PasteClaims, GeneratePlans, Delegations, Holidays, VoidReasons, Grades, Notes, Templates, Pools, Crews, Header, People, Periods, Rates, Settings, Summary, SnapshotCompare, SheetCompare],
  template: `
    @if (session.user(); as user) {
      <app-header />
      <section aria-label="Session">
        <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
        <form (submit)="saveLocale($event)" aria-label="Locale">
          <label for="user-locale">Locale</label>
          <select id="user-locale" data-testid="user-locale" (change)="onLocaleChoice($event)">
            @for (l of locales; track l) {
              <option [value]="l" [selected]="l === localeChoice()">{{ l }}</option>
            }
          </select>
          <button type="submit" data-testid="user-locale-save">Save locale</button>
          <span>Locale: <strong data-testid="user-locale-current">{{ userLocale.locale() }}</strong></span>
        </form>
        @if (localeError()) {
          <p role="alert" data-testid="user-locale-error">{{ localeError() }}</p>
        }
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
          <p>Parent sheet: <strong data-testid="sheet-parent">{{ sheet.parent }}</strong></p>
          <app-dashboard />
          <app-consolidated />
          <app-tree-search />
          <app-duplicate-claims />
          <button type="button" data-testid="sheet-archive" (click)="archive()">Archive sheet</button>
          <form (submit)="cloneSheet($event)" aria-label="Clone sheet">
            <label for="sheet-clone-to">Clone to sheet id</label>
            <input
              id="sheet-clone-to"
              data-testid="sheet-clone-to"
              [value]="cloneTo()"
              (input)="onCloneInput($event)"
            />
            <button type="submit" data-testid="sheet-clone">Clone sheet</button>
          </form>
          <p>Cloned to: <strong data-testid="sheet-cloned-to">{{ clonedTo() }}</strong></p>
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
          <form (submit)="setAsOf($event)" aria-label="As of">
            <label for="asof-date">Show as of</label>
            <input
              id="asof-date"
              type="date"
              data-testid="asof-date"
              [value]="asOfInput()"
              (input)="onAsOfInput($event)"
            />
            <button type="submit" data-testid="asof-set">Set as of</button>
            <button type="button" data-testid="asof-clear" (click)="clearAsOf()">Clear as of</button>
          </form>
          <p>As of: <strong data-testid="sheet-asof">{{ sheets.shownAsOf() }}</strong></p>
          @if (asOfError()) {
            <p role="alert" data-testid="asof-error">{{ asOfError() }}</p>
          }
          <form (submit)="setPreview($event)" aria-label="Preview date">
            <label for="preview-date">Preview as if today were</label>
            <input
              id="preview-date"
              type="date"
              data-testid="preview-date"
              [value]="previewInput()"
              (input)="onPreviewInput($event)"
            />
            <button type="submit" data-testid="preview-set">Set preview</button>
            <button type="button" data-testid="preview-clear" (click)="clearPreview()">Clear preview</button>
          </form>
          <p>Preview: <strong data-testid="sheet-preview">{{ sheets.shownPreview() }}</strong></p>
          @if (previewError()) {
            <p role="alert" data-testid="preview-error">{{ previewError() }}</p>
          }
          <app-summary />
          <app-sheet-compare />
          <app-snapshot-compare />
          <app-settings />
          <app-delegations />
          <app-holidays />
          <app-void-reasons />
          <app-notes />
          <app-templates />
          <app-pools />
          <app-crews />
          <app-grades />
          <app-rates />
          <app-import-rates />
          <app-periods />
          <app-import-openings />
          <app-bulk-open />
          <app-bulk-settle />
          <app-bulk-void />
          <app-bulk-reassign />
          <app-bulk-redate />
          <app-paste-claims />
          <app-generate-plans />
          <app-people />
          <app-audit-viewer />
          <app-activity-viewer />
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
  protected readonly userLocale = inject(UserLocale);
  protected readonly locales = LOCALES;
  /** The locale chosen in the select, starting at (and following) the user's stored locale. */
  protected readonly localeChoice = linkedSignal<string>(() => this.userLocale.locale());
  protected readonly localeError = signal('');
  protected readonly name = signal('');
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  protected readonly signinError = signal('');
  protected readonly sheetId = signal('');
  protected readonly sheetError = signal('');
  protected readonly todayInput = signal('');
  protected readonly asOfInput = signal('');
  protected readonly asOfError = signal('');
  protected readonly previewInput = signal('');
  protected readonly previewError = signal('');
  protected readonly cloneTo = signal('');
  /** The id the sheet was last cloned to ('' while a clone runs or after a refused one). */
  protected readonly clonedTo = signal('');

  constructor() {
    // The today field starts at the loaded sheet's today each time the sheet (or its today) changes.
    effect(() => this.todayInput.set(this.sheets.today()));
  }

  protected onTodayInput(e: Event): void {
    this.todayInput.set((e.target as HTMLInputElement).value);
    this.sheetError.set('');
  }

  protected onAsOfInput(e: Event): void {
    this.asOfInput.set((e.target as HTMLInputElement).value);
    this.asOfError.set('');
  }

  /** Show the sheet as it stood at the end of the date typed (this user's screen only). */
  protected async setAsOf(e: Event): Promise<void> {
    e.preventDefault();
    this.asOfError.set('');
    const date = this.asOfInput().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.asOfError.set('Type a date (yyyy-mm-dd) to show the sheet as of.');
      return;
    }
    try {
      await this.sheets.setAsOf(date);
    } catch {
      this.asOfError.set('The sheet could not be shown as of that date: it must be a real date.');
    }
  }

  protected onPreviewInput(e: Event): void {
    this.previewInput.set((e.target as HTMLInputElement).value);
    this.previewError.set('');
  }

  /** Preview every figure as if the sheet's today were the date typed (this user's screen only). */
  protected async setPreview(e: Event): Promise<void> {
    e.preventDefault();
    this.previewError.set('');
    const date = this.previewInput().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.previewError.set('Type a date (yyyy-mm-dd) to preview the sheet on.');
      return;
    }
    try {
      await this.sheets.setPreview(date);
    } catch {
      this.previewError.set('The sheet could not be previewed on that date: it must be a real date.');
    }
  }

  /** Stop previewing: show the figures on the sheet's real today again. */
  protected async clearPreview(): Promise<void> {
    this.previewError.set('');
    this.previewInput.set('');
    try {
      await this.sheets.setPreview('');
    } catch {
      this.previewError.set('The sheet could not be re-read.');
    }
  }

  /** Show the sheet as it is now again. */
  protected async clearAsOf(): Promise<void> {
    this.asOfError.set('');
    this.asOfInput.set('');
    try {
      await this.sheets.setAsOf('');
    } catch {
      this.asOfError.set('The sheet could not be re-read.');
    }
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
        this.sheets.asOf()
          ? 'Today cannot be changed while the sheet is shown as of a date.'
          : this.sheets.current()?.archived === 'yes'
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
      this.sheetError.set(
        this.sheets.asOf()
          ? 'The sheet cannot be archived while it is shown as of a date.'
          : 'The sheet could not be archived: only a steward may, and only once.',
      );
    } finally {
      this.busy = false;
    }
  }

  protected onCloneInput(e: Event): void {
    this.cloneTo.set((e.target as HTMLInputElement).value);
    this.sheetError.set('');
  }

  protected async cloneSheet(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.sheetError.set('');
    this.clonedTo.set('');
    const to = this.cloneTo().trim();
    try {
      if (to === '') {
        this.sheetError.set('Type the id of a sheet to clone to.');
        return;
      }
      await this.sheets.cloneSheet(to);
      this.clonedTo.set(to);
    } catch {
      this.sheetError.set(
        this.sheets.asOf()
          ? 'The sheet cannot be cloned while it is shown as of a date.'
          : 'The sheet could not be cloned: only a steward may, and only to a sheet never used.',
      );
    } finally {
      this.busy = false;
    }
  }

  protected onLocaleChoice(e: Event): void {
    this.localeChoice.set((e.target as HTMLSelectElement).value);
    this.localeError.set('');
  }

  /** Keep the chosen locale for the signed-in user (no audit line). */
  protected async saveLocale(e: Event): Promise<void> {
    e.preventDefault();
    this.localeError.set('');
    try {
      await this.userLocale.save(this.localeChoice());
    } catch {
      this.localeError.set('The locale could not be saved: choose en or de.');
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
