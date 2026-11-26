import { FigurePipe } from '../../shared/figure.pipe';
import { Component, inject, signal } from '@angular/core';
import { CLAIM_STATUSES, LOCALES, Session } from '../../core/session';
import { Header } from '../header/header';
import { People } from '../people/people';
import { Holidays } from '../holidays/holidays';
import { Grades } from '../grades/grades';
import { Notes } from '../notes/notes';
import { VoidReasons } from '../void-reasons/void-reasons';
import { Templates } from '../templates/templates';
import { Pools } from '../pools/pools';
import { Crews } from '../crews/crews';
import { Periods } from '../periods/periods';
import { Rates } from '../rates/rates';
import { Settings } from '../settings/settings';
import { Summary } from '../summary/summary';
import { Dashboard } from '../dashboard/dashboard';
import { AuditViewer } from '../audit-viewer/audit-viewer';
import { Activity } from '../activity/activity';
import { TreeSearch } from '../tree-search/tree-search';
import { Duplicates } from '../duplicates/duplicates';
import { SnapshotCompare } from '../snapshot-compare/snapshot-compare';
import { SheetCompare } from '../sheet-compare/sheet-compare';

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  imports: [FigurePipe, Activity, AuditViewer, Dashboard, Header, Holidays,
    Grades, Notes, Crews, People, Periods, Pools, Rates, Settings, Summary, Templates, TreeSearch, Duplicates, SnapshotCompare, SheetCompare, VoidReasons],
  template: `
    <app-header />
    @if (session.user(); as user) {
      <section aria-label="Session">
        <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
        <form (submit)="saveLocale($event)" aria-label="Locale">
          <label for="user-locale">Locale</label>
          <select
            id="user-locale"
            data-testid="user-locale"
            (change)="localeInput.set($any($event.target).value); localeError.set(null)"
          >
            @for (l of locales; track l) {
              <option [value]="l" [selected]="l === (localeInput() ?? session.locale())">{{ l }}</option>
            }
          </select>
          <button type="submit" data-testid="user-locale-save">Save locale</button>
          <p>Locale: <strong data-testid="user-locale-current">{{ session.locale() }}</strong></p>
          @if (localeError(); as err) {
            <p role="alert" data-testid="user-locale-error">{{ err }}</p>
          }
        </form>
        <form (submit)="load($event)">
          <label for="sheet-id">Sheet id</label>
          <input
            id="sheet-id"
            data-testid="sheet-id-input"
            [value]="sheetInput()"
            (input)="sheetInput.set($any($event.target).value); sheetError.set(null)"
          />
          <button type="submit" data-testid="sheet-load">Load</button>
          @if (sheetError(); as err) {
            <p role="alert" data-testid="sheet-load-error">{{ err }}</p>
          }
        </form>
        @if (session.sheet(); as sheet) {
          <p>Sheet: <strong data-testid="sheet-current-id">{{ sheet.id }}</strong></p>
          <p>Today: <strong data-testid="sheet-today">{{ sheet.today }}</strong></p>
          <p>Parent sheet: <strong data-testid="sheet-parent">{{ sheet.parent ?? '' }}</strong></p>
          <section aria-label="Consolidated figures">
            <h2>Consolidated (this sheet and all its descendants)</h2>
            <p>People: <strong data-testid="consolidated-people-count">{{ sheet.consolidatedPeopleCount ?? sheet.people.length }}</strong></p>
            <p>Due total: <strong data-testid="consolidated-due-total">{{ sheet.consolidatedDueTotal ?? sheet.dueTotal | figure }}</strong></p>
            <p>Overdue total: <strong data-testid="consolidated-overdue-total">{{ sheet.consolidatedOverdueTotal ?? sheet.overdueTotal | figure }}</strong></p>
            <table>
              <caption>Consolidated due-total by grade</caption>
              <thead><tr><th scope="col">Grade</th><th scope="col">Due-total</th></tr></thead>
              <tbody>
                @for (g of grades(); track g) {
                  <tr>
                    <th scope="row">{{ g }}</th>
                    <td [attr.data-testid]="'consolidated-grade-' + g + '-due-total'">{{ sheet.consolidatedGradeDueTotals?.[g] ?? '0.00' | figure }}</td>
                  </tr>
                }
              </tbody>
            </table>
            <table>
              <caption>Consolidated claims by status</caption>
              <thead><tr><th scope="col">Status</th><th scope="col">Claims</th></tr></thead>
              <tbody>
                @for (s of claimStatuses; track s) {
                  <tr>
                    <th scope="row">{{ s }}</th>
                    <td [attr.data-testid]="'consolidated-status-' + s + '-count'">{{ sheet.consolidatedStatusCounts?.[s] ?? 0 }}</td>
                  </tr>
                }
              </tbody>
            </table>
            <p>Settled total: <strong data-testid="consolidated-settled-total">{{ sheet.consolidatedSettledTotal ?? sheet.settledTotal | figure }}</strong></p>
            <p>Open total: <strong data-testid="consolidated-open-total">{{ sheet.consolidatedOpenTotal ?? sheet.openTotal | figure }}</strong></p>
            <p>Cut total: <strong data-testid="consolidated-cut-total">{{ sheet.consolidatedCutTotal ?? sheet.cutTotal ?? '0.00' | figure }}</strong></p>
          </section>
          <p>Archived: <strong data-testid="sheet-archived">{{ sheet.archived ? 'yes' : 'no' }}</strong></p>
          <button type="button" data-testid="sheet-archive" (click)="archive()">Archive sheet</button>
          <form (submit)="cloneSheet($event)" aria-label="Clone sheet">
            <label for="sheet-clone-to">Clone to sheet id</label>
            <input
              id="sheet-clone-to"
              data-testid="sheet-clone-to"
              [value]="cloneInput()"
              (input)="cloneInput.set($any($event.target).value); sheetActionError.set(null)"
            />
            <button type="submit" data-testid="sheet-clone">Clone sheet</button>
            <p>Last clone made: <strong data-testid="sheet-cloned-to">{{ clonedTo() }}</strong></p>
          </form>
          <form (submit)="saveToday($event)" aria-label="Sheet today">
            <label for="sheet-today-input">Change today</label>
            <input
              id="sheet-today-input"
              type="date"
              data-testid="sheet-today-input"
              [value]="todayInput()"
              (input)="todayInput.set($any($event.target).value); sheetActionError.set(null)"
            />
            <button type="submit" data-testid="sheet-today-save">Set today</button>
          </form>
          @if (sheetActionError(); as err) {
            <p role="alert" data-testid="sheet-error">{{ err }}</p>
          }
          <form (submit)="setAsOf($event)" aria-label="As of">
            <label for="asof-date">Show as of</label>
            <input
              id="asof-date"
              type="date"
              data-testid="asof-date"
              [value]="asOfInput()"
              (input)="asOfInput.set($any($event.target).value); asOfError.set(null)"
            />
            <button type="submit" data-testid="asof-set">Set as-of</button>
            <button type="button" data-testid="asof-clear" (click)="clearAsOf()">Clear as-of</button>
            <p>As of: <strong data-testid="sheet-asof">{{ session.asOf() ?? '' }}</strong></p>
          </form>
          @if (asOfError(); as err) {
            <p role="alert" data-testid="asof-error">{{ err }}</p>
          }
          <form (submit)="setPreview($event)" aria-label="Preview date">
            <label for="preview-date">Preview as if today were</label>
            <input
              id="preview-date"
              type="date"
              data-testid="preview-date"
              [value]="previewInput()"
              (input)="previewInput.set($any($event.target).value); previewError.set(null)"
            />
            <button type="submit" data-testid="preview-set">Set preview</button>
            <button type="button" data-testid="preview-clear" (click)="clearPreview()">Clear preview</button>
            <p>Preview: <strong data-testid="sheet-preview">{{ session.shownPreview() ?? '' }}</strong></p>
          </form>
          @if (previewError(); as err) {
            <p role="alert" data-testid="preview-error">{{ err }}</p>
          }
          <app-settings />
          <app-rates />
          <app-periods />
          <app-grades />
          <app-holidays />
          <app-notes />
          <app-void-reasons />
          <app-templates />
          <app-people />
          <app-pools />
          <app-crews />
          <app-dashboard />
          <app-summary />
          <app-duplicates />
          <app-snapshot-compare />
          <app-sheet-compare />
          <app-tree-search />
          <app-audit-viewer />
          <app-activity />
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
          (input)="nameInput.set($any($event.target).value); signinError.set(null)"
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
  protected readonly grades = this.session.grades;
  protected readonly claimStatuses = CLAIM_STATUSES;
  protected readonly nameInput = signal('');
  protected readonly signinError = signal<string | null>(null);
  protected readonly sheetInput = signal('');
  protected readonly sheetError = signal<string | null>(null);
  protected readonly todayInput = signal('');
  protected readonly sheetActionError = signal<string | null>(null);
  protected readonly asOfInput = signal('');
  protected readonly cloneInput = signal('');
  protected readonly clonedTo = signal('');
  protected readonly asOfError = signal<string | null>(null);
  protected readonly previewInput = signal('');
  protected readonly previewError = signal<string | null>(null);
  protected readonly locales = LOCALES;
  /** The locale chosen in the select and not yet saved; null shows the saved one. */
  protected readonly localeInput = signal<string | null>(null);
  protected readonly localeError = signal<string | null>(null);

  protected async saveLocale(event: Event): Promise<void> {
    event.preventDefault();
    this.localeError.set(null);
    try {
      await this.session.setLocale(this.localeInput() ?? this.session.locale());
      this.localeInput.set(null);
    } catch (e) {
      this.localeError.set(e instanceof Error ? e.message : String(e));
    }
  }

  protected async setAsOf(event: Event): Promise<void> {
    event.preventDefault();
    this.asOfError.set(null);
    try {
      await this.session.setAsOf(this.asOfInput());
    } catch (e) {
      this.asOfError.set(e instanceof Error ? e.message : String(e));
    }
  }

  protected async setPreview(event: Event): Promise<void> {
    event.preventDefault();
    this.previewError.set(null);
    try {
      await this.session.setPreview(this.previewInput());
    } catch (e) {
      this.previewError.set(e instanceof Error ? e.message : String(e));
    }
  }

  protected async clearPreview(): Promise<void> {
    this.previewError.set(null);
    try {
      await this.session.clearPreview();
    } catch (e) {
      this.previewError.set(e instanceof Error ? e.message : String(e));
    }
  }

  protected async clearAsOf(): Promise<void> {
    this.asOfError.set(null);
    try {
      await this.session.clearAsOf();
    } catch (e) {
      this.asOfError.set(e instanceof Error ? e.message : String(e));
    }
  }

  protected signIn(event: Event): void {
    event.preventDefault();
    this.signinError.set(null);
    if (!this.session.signIn(this.nameInput())) this.signinError.set('Enter your name.');
  }

  protected async load(event: Event): Promise<void> {
    event.preventDefault();
    this.sheetError.set(null);
    this.sheetActionError.set(null);
    try {
      await this.session.loadSheet(this.sheetInput());
    } catch (e) {
      this.sheetError.set(e instanceof Error ? e.message : String(e));
    }
  }

  /** An archive is waiting for its answer; a second press meanwhile is ignored. */
  private archiving = false;

  protected async archive(): Promise<void> {
    if (this.archiving) return;
    this.archiving = true;
    this.sheetActionError.set(null);
    try {
      await this.session.archive();
    } catch (e) {
      this.sheetActionError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.archiving = false;
    }
  }

  /** A clone is waiting for its answer; a second press meanwhile is ignored. */
  private cloning = false;

  protected async cloneSheet(event: Event): Promise<void> {
    event.preventDefault();
    if (this.cloning) return;
    this.cloning = true;
    this.sheetActionError.set(null);
    this.clonedTo.set('');
    const to = this.cloneInput().trim();
    try {
      await this.session.cloneSheet(to);
      this.clonedTo.set(to);
    } catch (e) {
      this.sheetActionError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.cloning = false;
    }
  }

  /** A today change is waiting for its answer; a second submit meanwhile is ignored. */
  private savingToday = false;

  protected async saveToday(event: Event): Promise<void> {
    event.preventDefault();
    if (this.savingToday) return;
    this.savingToday = true;
    this.sheetActionError.set(null);
    try {
      await this.session.setToday(this.todayInput());
    } catch (e) {
      this.sheetActionError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.savingToday = false;
    }
  }
}
