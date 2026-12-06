import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { Settings } from '../../core/settings';
import { LOCALES, UserLocale } from '../../core/user-locale';
import { AuditViewer } from '../audit/audit-viewer';
import { ActivityPanel } from '../audit/activity-panel';
import { PolicyPanel } from '../policy/policy-panel';
import { HeaderBar } from '../header/header-bar';
import { PeoplePanel } from '../people/people-panel';
import { HolidaysPanel } from '../holidays/holidays-panel';
import { VoidReasonsPanel } from '../void-reasons/void-reasons-panel';
import { GradesPanel } from '../grades/grades-panel';
import { PoolsPanel } from '../pools/pools-panel';
import { CrewsPanel } from '../crews/crews-panel';
import { TemplatesPanel } from '../templates/templates-panel';
import { NotesPanel } from '../notes/notes-panel';
import { PeriodsPanel } from '../periods/periods-panel';
import { RatesPanel } from '../rates/rates-panel';
import { SettingsPanel } from '../settings/settings-panel';
import { SummaryPanel } from '../summary/summary-panel';
import { SheetCompareBox } from '../sheet-compare/sheet-compare-box';
import { ClassicSummaryPanel } from '../classic-summary/classic-summary-panel';
import { DupClaimsBox } from '../dup-claims/dup-claims-box';
import { TreeSearchBox } from '../tree-search/tree-search-box';

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  imports: [ActivityPanel, PolicyPanel, AuditViewer, ClassicSummaryPanel, CrewsPanel, DupClaimsBox, GradesPanel, HeaderBar, HolidaysPanel, NotesPanel, PeoplePanel, PeriodsPanel, PoolsPanel, RatesPanel, SettingsPanel, SheetCompareBox, SummaryPanel, TemplatesPanel, TreeSearchBox, VoidReasonsPanel],
  template: `
    <app-header-bar />
    @if (session.user(); as user) {
      <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
      <form (submit)="saveLocale($event)">
        <p>Locale <strong data-testid="user-locale-current">{{ locale.current() }}</strong></p>
        <label for="user-locale">Show figures for locale</label>
        <select
          id="user-locale"
          data-testid="user-locale"
          [value]="localeInput() || locale.current()"
          (change)="localeInput.set(value($event)); localeError.set('')"
        >
          @for (l of locales; track l) {
            <option [value]="l" [selected]="l === (localeInput() || locale.current())">{{ l }}</option>
          }
        </select>
        <button type="submit" data-testid="user-locale-save">Save locale</button>
        @if (localeError()) {
          <p role="alert" data-testid="user-locale-error">{{ localeError() }}</p>
        }
      </form>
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
        <p>Today <strong data-testid="sheet-today">{{ session.storedToday() }}</strong></p>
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
        <p>
          Archived <strong data-testid="sheet-archived">{{ sheet.archived ? 'yes' : 'no' }}</strong>
          <button type="button" data-testid="sheet-archive" (click)="archive()">Archive sheet</button>
        </p>
        <form (submit)="cloneSheet($event)">
          <label for="sheet-clone-to">Clone this sheet to (an unused sheet id)</label>
          <input
            id="sheet-clone-to"
            data-testid="sheet-clone-to"
            [value]="cloneTo()"
            (input)="cloneTo.set(value($event)); error.set('')"
          />
          <button type="submit" data-testid="sheet-clone">Clone sheet</button>
          <p>Last clone made <strong data-testid="sheet-cloned-to">{{ clonedTo() }}</strong></p>
        </form>
        <p>
          Parent sheet <strong data-testid="sheet-parent">{{ settings.current().parent ?? '' }}</strong>
        </p>
        <form (submit)="setAsOf($event)">
          <p>
            As of <strong data-testid="sheet-asof">{{ session.asOfShown() }}</strong>
          </p>
          <label for="asof-date">Show the sheet as of (yyyy-mm-dd)</label>
          <input
            id="asof-date"
            type="date"
            data-testid="asof-date"
            [value]="asOfInput()"
            (input)="asOfInput.set(value($event)); asOfError.set('')"
          />
          <button type="submit" data-testid="asof-set">Set as-of date</button>
          <button type="button" data-testid="asof-clear" (click)="clearAsOf()">Clear as-of date</button>
          @if (asOfError()) {
            <p role="alert" data-testid="asof-error">{{ asOfError() }}</p>
          }
        </form>
        <form (submit)="setPreview($event)">
          <p>
            Preview <strong data-testid="sheet-preview">{{ session.previewShown() }}</strong>
          </p>
          <label for="preview-date">Preview the sheet as if today were (yyyy-mm-dd)</label>
          <input
            id="preview-date"
            type="date"
            data-testid="preview-date"
            [value]="previewInput()"
            (input)="previewInput.set(value($event)); previewError.set('')"
          />
          <button type="submit" data-testid="preview-set">Set preview date</button>
          <button type="button" data-testid="preview-clear" (click)="clearPreview()">Clear preview date</button>
          @if (previewError()) {
            <p role="alert" data-testid="preview-error">{{ previewError() }}</p>
          }
        </form>
        <app-settings-panel />
        <app-rates-panel />
        <app-periods-panel />
        <app-holidays-panel />
        <app-void-reasons-panel />
        <app-grades-panel />
        <app-templates-panel />
        <app-notes-panel />
        <app-summary-panel />
        <app-sheet-compare-box />
        <app-classic-summary-panel />
        <app-people-panel />
        <app-dup-claims-box />
        <app-tree-search-box />
        <app-pools-panel />
        <app-crews-panel />
        <app-audit-viewer />
        <app-activity-panel />
        <app-policy-panel />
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
  protected readonly settings = inject(Settings);
  protected readonly locale = inject(UserLocale);
  protected readonly locales = LOCALES;
  /** The locale chosen in the select ("" until one is chosen: the user's saved locale). */
  protected readonly localeInput = signal('');
  protected readonly localeError = signal('');
  protected readonly name = signal('');
  protected readonly sheetId = signal('');
  protected readonly error = signal('');
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);
  protected readonly todayInput = signal('');
  protected readonly asOfInput = signal('');
  protected readonly asOfError = signal('');
  protected readonly previewInput = signal('');
  protected readonly previewError = signal('');
  protected readonly cloneTo = signal('');
  /** The id of the last clone this screen made ("" while a clone is being made). */
  protected readonly clonedTo = signal('');

  /** The server's own refusal text, when it sent one. */
  private reason(err: unknown): string {
    return err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected signIn(e: Event): void {
    e.preventDefault();
    if (this.name().trim()) this.session.signIn(this.name());
  }

  /** Saves the signed-in user's locale (theirs on every sheet; no audit line). */
  protected async saveLocale(e: Event): Promise<void> {
    e.preventDefault();
    this.localeError.set('');
    try {
      await this.locale.save(this.session.user() ?? '', this.localeInput() || this.locale.current());
      this.localeInput.set('');
    } catch (err) {
      this.localeError.set(this.reason(err) || 'The locale could not be saved.');
    }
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
    } catch (err) {
      this.error.set(this.reason(err) || 'Today must be a date (yyyy-mm-dd).');
    } finally {
      this.busy.set(false);
    }
  }

  /** Shows the sheet as of the date typed (this user's screen only). */
  protected async setAsOf(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.asOfError.set('');
    if (!this.asOfInput().trim()) {
      this.asOfError.set('Enter the as-of date (yyyy-mm-dd).');
      return;
    }
    await this.changeAsOf(this.asOfInput());
  }

  /** Shows the sheet as it is now again. */
  protected async clearAsOf(): Promise<void> {
    if (this.busy()) return;
    this.asOfError.set('');
    await this.changeAsOf('');
  }

  private async changeAsOf(date: string): Promise<void> {
    this.busy.set(true);
    try {
      await this.session.setAsOf(date);
    } catch (err) {
      this.asOfError.set(this.reason(err) || (err instanceof Error ? err.message : 'The sheet could not be shown as of that date.'));
    } finally {
      this.busy.set(false);
    }
  }

  /** Shows the sheet as if its today were the date typed (this user's screen only; changes use the real today). */
  protected async setPreview(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.previewError.set('');
    if (!this.previewInput().trim()) {
      this.previewError.set('Enter the preview date (yyyy-mm-dd).');
      return;
    }
    await this.changePreview(this.previewInput());
  }

  /** Shows the sheet at its own today again. */
  protected async clearPreview(): Promise<void> {
    if (this.busy()) return;
    this.previewError.set('');
    await this.changePreview('');
  }

  private async changePreview(date: string): Promise<void> {
    this.busy.set(true);
    try {
      await this.session.setPreview(date);
    } catch (err) {
      this.previewError.set(
        this.reason(err) || (err instanceof Error ? err.message : 'The sheet could not be previewed at that date.'),
      );
    } finally {
      this.busy.set(false);
    }
  }

  protected async cloneSheet(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.clonedTo.set('');
    if (!this.cloneTo().trim()) {
      this.error.set('Enter the id of the sheet to clone to.');
      return;
    }
    this.busy.set(true);
    try {
      this.clonedTo.set(await this.session.cloneSheet(this.cloneTo()));
    } catch (err) {
      this.error.set(this.reason(err) || 'The sheet could not be cloned.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async archive(): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    this.busy.set(true);
    try {
      await this.session.archive();
    } catch (err) {
      this.error.set(this.reason(err) || 'The sheet could not be archived.');
    } finally {
      this.busy.set(false);
    }
  }
}
