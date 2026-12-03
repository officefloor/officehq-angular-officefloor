import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { Settings } from '../settings/settings.service';
import { HeaderCounters } from '../header/header';
import { PeopleSection } from '../people/people';
import { PeriodsSection } from '../periods/periods';
import { RatesSection } from '../rates/rates';
import { GradesSection } from '../grades/grades';
import { SettingsSection } from '../settings/settings';
import { DelegationSection } from '../settings/delegation';
import { VoidReasonsSection } from '../settings/void-reasons';
import { TemplatesSection } from '../settings/templates';
import { SummarySection } from '../summary/summary';
import { DuplicatesSection } from '../claims/duplicates';
import { AuditViewerSection } from '../audit/audit-viewer';
import { ActivitySection } from '../audit/activity';
import { SnapshotCompareSection } from '../snapshots/snapshot-compare';
import { PoolsSection } from '../pools/pools';
import { CrewsSection } from '../crews/crews';
import { NotesSection } from '../notes/notes';
import { TreeSearchSection } from '../search/tree-search';
import { UserLocaleSection } from '../locale/locale';
import { UserColumnsSection } from '../columns/columns';

/** The store's refusal message, or the fallback when it gave none. */
function errorText(err: unknown, fallback: string): string {
  const body = (err as { error?: unknown } | null)?.error;
  return typeof body === 'string' && body.trim() ? body : fallback;
}

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  imports: [HeaderCounters, PeopleSection, PeriodsSection, RatesSection, GradesSection, SettingsSection, DelegationSection, VoidReasonsSection, TemplatesSection, SummarySection, DuplicatesSection, PoolsSection, CrewsSection, NotesSection, TreeSearchSection, AuditViewerSection, ActivitySection, SnapshotCompareSection, UserLocaleSection, UserColumnsSection],
  template: `
    @if (session.user(); as user) {
      <section aria-label="Session">
        <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
        <app-user-locale />
        <app-user-columns />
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
          <form (submit)="cloneSheet($event)" aria-label="Clone sheet">
            <label for="sheet-clone-to">Clone this sheet to id</label>
            <input
              id="sheet-clone-to"
              data-testid="sheet-clone-to"
              [value]="cloneInput()"
              (input)="onCloneInput($event)"
            />
            <button type="submit" data-testid="sheet-clone" [disabled]="loading()">Clone sheet</button>
            <p>Cloned to <strong data-testid="sheet-cloned-to">{{ clonedTo() ?? '' }}</strong></p>
          </form>
          <p>Parent sheet <strong data-testid="sheet-parent">{{ settings.parent() ?? '' }}</strong></p>
          <form (submit)="setAsOf($event)" aria-label="As of">
            <p>As of <strong data-testid="sheet-asof">{{ session.asOf() ?? '' }}</strong></p>
            <label for="asof-date">Show the sheet as of</label>
            <input
              id="asof-date"
              type="date"
              data-testid="asof-date"
              [value]="asOfInput()"
              (input)="onAsOfInput($event)"
            />
            <button type="submit" data-testid="asof-set" [disabled]="loading()">Set as-of</button>
            <button type="button" data-testid="asof-clear" [disabled]="loading()" (click)="clearAsOf()">
              Clear as-of
            </button>
            @if (asOfError(); as err) {
              <p role="alert" data-testid="asof-error">{{ err }}</p>
            }
          </form>
          <form (submit)="setPreview($event)" aria-label="Preview date">
            <p>Preview <strong data-testid="sheet-preview">{{ session.preview() ?? '' }}</strong></p>
            <label for="preview-date">Preview the figures as if today were</label>
            <input
              id="preview-date"
              type="date"
              data-testid="preview-date"
              [value]="previewInput()"
              (input)="onPreviewInput($event)"
            />
            <button type="submit" data-testid="preview-set" [disabled]="loading()">Set preview</button>
            <button type="button" data-testid="preview-clear" [disabled]="loading()" (click)="clearPreview()">
              Clear preview
            </button>
            @if (previewError(); as err) {
              <p role="alert" data-testid="preview-error">{{ err }}</p>
            }
          </form>
          <app-settings />
          <app-delegation />
          <app-void-reasons />
          <app-templates />
          <app-rates />
          <app-grades />
          <app-periods />
          <app-summary />
          <app-duplicates />
          <app-people />
          <app-pools />
          <app-crews />
          <app-notes />
          <app-tree-search />
          <app-audit-viewer />
          <app-activity />
          <app-snapshot-compare />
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
  protected readonly settings = inject(Settings);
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
  protected readonly clonedTo = signal<string | null>(null);

  protected onCloneInput(e: Event): void {
    this.cloneInput.set((e.target as HTMLInputElement).value);
    this.sheetError.set(null);
  }

  protected async cloneSheet(e: Event): Promise<void> {
    e.preventDefault();
    if (this.loading()) return; // a second press before the first has answered
    this.sheetError.set(null);
    this.clonedTo.set(null);
    const to = this.cloneInput().trim();
    if (!to) {
      this.sheetError.set('Type the id of the sheet to clone to.');
      return;
    }
    this.loading.set(true);
    try {
      this.clonedTo.set(await this.session.cloneSheet(to));
    } catch (err) {
      this.sheetError.set(errorText(err, 'The sheet could not be cloned.'));
    } finally {
      this.loading.set(false);
    }
  }

  protected onAsOfInput(e: Event): void {
    this.asOfInput.set((e.target as HTMLInputElement).value);
    this.asOfError.set(null);
  }

  protected async setAsOf(e: Event): Promise<void> {
    e.preventDefault();
    if (this.loading()) return;
    this.asOfError.set(null);
    const date = this.asOfInput().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.asOfError.set('Pick a date (yyyy-mm-dd) to show the sheet as of.');
      return;
    }
    this.loading.set(true);
    try {
      await this.session.setAsOf(date);
    } catch {
      this.asOfError.set('The sheet could not be shown as of that date.');
    } finally {
      this.loading.set(false);
    }
  }

  protected async clearAsOf(): Promise<void> {
    if (this.loading()) return;
    this.asOfError.set(null);
    this.loading.set(true);
    try {
      await this.session.clearAsOf();
    } catch {
      this.asOfError.set('The sheet could not be shown as it stands.');
    } finally {
      this.loading.set(false);
    }
  }

  protected onPreviewInput(e: Event): void {
    this.previewInput.set((e.target as HTMLInputElement).value);
    this.previewError.set(null);
  }

  protected async setPreview(e: Event): Promise<void> {
    e.preventDefault();
    if (this.loading()) return;
    this.previewError.set(null);
    const date = this.previewInput().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.previewError.set('Pick a date (yyyy-mm-dd) to preview the figures on.');
      return;
    }
    this.loading.set(true);
    try {
      await this.session.setPreview(date);
    } catch {
      this.previewError.set('The figures could not be previewed on that date.');
    } finally {
      this.loading.set(false);
    }
  }

  protected async clearPreview(): Promise<void> {
    if (this.loading()) return;
    this.previewError.set(null);
    this.loading.set(true);
    try {
      await this.session.clearPreview();
    } catch {
      this.previewError.set('The figures could not be shown on the sheet\'s today.');
    } finally {
      this.loading.set(false);
    }
  }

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
