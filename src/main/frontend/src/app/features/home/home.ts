import { SettingsService } from '../../core/settings.service';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, afterNextRender, inject, signal } from '@angular/core';
import { LOCALES, Locale, LocaleService } from '../../core/locale.service';
import { AsOf } from '../../core/as-of';
import { Preview } from '../../core/preview';
import { ColumnsService } from '../../core/columns.service';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { People } from '../people/people';
import { Rates } from '../rates/rates';
import { Grades } from '../grades/grades';
import { Settings } from '../settings/settings';
import { AuditViewer } from '../audit/audit-viewer';
import { PolicyViewer } from '../policy/policy-viewer';
import { ActivityViewer } from '../activity/activity-viewer';
import { Templates } from '../templates/templates';
import { Notes } from '../notes/notes';
import { TreeSearch } from '../people/tree-search';

// The one screen: sign in by name, then load a sheet by id.
@Component({
  selector: 'app-home',
  imports: [People, Rates, Grades, Settings, Templates, Notes, AuditViewer, PolicyViewer, ActivityViewer, TreeSearch],
  template: `
    @if (session.user(); as user) {
      <section aria-label="Session">
        <p>Signed in as <strong data-testid="current-user">{{ user }}</strong></p>
        <form (submit)="saveLocale($event)" aria-label="Locale">
          <label for="user-locale">Locale</label>
          <select
            id="user-locale"
            data-testid="user-locale"
            [value]="localeInput()"
            (change)="localeInput.set(asLocale(value($event))); localeError.set(null)"
          >
            @for (l of locales; track l) {
              <option [value]="l" [selected]="l === localeInput()">{{ l }}</option>
            }
          </select>
          <button type="submit" data-testid="user-locale-save">Save locale</button>
          <span>Locale: <strong data-testid="user-locale-current">{{ localeService.locale() }}</strong></span>
        </form>
        @if (localeError(); as err) {
          <p role="alert" data-testid="user-locale-error">{{ err }}</p>
        }
      </section>
      <section aria-label="Sheet">
        <form (submit)="load($event)">
          <label for="sheet-id-input">Sheet id</label>
          <input
            id="sheet-id-input"
            data-testid="sheet-id-input"
            [value]="sheetIdInput()"
            (input)="sheetIdInput.set(value($event)); sheetError.set(null)"
          />
          <button type="submit" data-testid="sheet-load">Load</button>
        </form>
        @if (sheetError(); as err) {
          <p role="alert" data-testid="sheet-load-error">{{ err }}</p>
        }
        <p>
          Sheet: <strong data-testid="sheet-current-id">{{ sheets.current()?.id ?? '' }}</strong>
        </p>
        @if (sheets.current(); as sheet) {
          <p>Today: <strong data-testid="sheet-today">{{ sheet.realToday }}</strong></p>
          <p>Policy version: <strong data-testid="policy-version">{{ settings.policyVersion() }}</strong></p>
          <p>
            Archived: <strong data-testid="sheet-archived">{{ sheet.archived ? 'yes' : 'no' }}</strong>
            <button type="button" data-testid="sheet-archive" (click)="archive()">Archive sheet</button>
          </p>
          <form (submit)="cloneSheet($event)" aria-label="Clone sheet">
            <label for="sheet-clone-to">Clone to sheet id</label>
            <input
              id="sheet-clone-to"
              data-testid="sheet-clone-to"
              [value]="cloneInput()"
              (input)="cloneInput.set(value($event)); todayError.set(null)"
            />
            <button type="submit" data-testid="sheet-clone">Clone sheet</button>
          </form>
          <p>Last clone made: <strong data-testid="sheet-cloned-to">{{ clonedTo() ?? '' }}</strong></p>
          <form (submit)="saveToday($event)" aria-label="Sheet today">
            <label for="sheet-today-input">Change today</label>
            <input
              id="sheet-today-input"
              type="date"
              data-testid="sheet-today-input"
              [value]="todayInput()"
              (input)="todayInput.set(value($event)); todayError.set(null)"
            />
            <button type="submit" data-testid="sheet-today-save">Set today</button>
          </form>
          @if (todayError(); as err) {
            <p role="alert" data-testid="sheet-error">{{ err }}</p>
          }
          <form (submit)="setAsOf($event)" aria-label="As of">
            <label for="asof-date">Show as of</label>
            <input
              id="asof-date"
              type="date"
              data-testid="asof-date"
              [value]="asOfInput()"
              (input)="asOfInput.set(value($event)); asOfError.set(null)"
            />
            <button type="submit" data-testid="asof-set">Show as of</button>
            <button type="button" data-testid="asof-clear" (click)="clearAsOf()">Show now</button>
          </form>
          <p>As of: <strong data-testid="sheet-asof">{{ asOfShown() ?? '' }}</strong></p>
          <p>Parent sheet: <strong data-testid="sheet-parent">{{ settings.settings()?.parent ?? '' }}</strong></p>
          @if (asOfError(); as err) {
            <p role="alert" data-testid="asof-error">{{ err }}</p>
          }
          <form (submit)="setPreview($event)" aria-label="Preview date">
            <label for="preview-date">Preview figures as if today were</label>
            <input
              id="preview-date"
              type="date"
              data-testid="preview-date"
              [value]="previewInput()"
              (input)="previewInput.set(value($event)); previewError.set(null)"
            />
            <button type="submit" data-testid="preview-set">Set preview</button>
            <button type="button" data-testid="preview-clear" (click)="clearPreview()">Clear preview</button>
          </form>
          <p>Preview: <strong data-testid="sheet-preview">{{ previewShown() ?? '' }}</strong></p>
          @if (previewError(); as err) {
            <p role="alert" data-testid="preview-error">{{ err }}</p>
          }
        }
      </section>
      @if (sheets.current()) {
        <app-rates />
        <app-grades />
        <app-settings />
        <app-templates />
        <app-notes />
        <app-people />
        <app-tree-search />
        <app-policy-viewer />
        <app-audit-viewer />
        <app-activity-viewer />
      }

    } @else {
      <form (submit)="signIn($event)" aria-label="Sign in">
        <label for="signin-name">Your name</label>
        <input
          id="signin-name"
          data-testid="signin-name"
          [value]="nameInput()"
          (input)="nameInput.set(value($event)); signInError.set(null)"
        />
        <button type="submit" data-testid="signin-submit">Sign in</button>
        @if (signInError(); as err) {
          <p role="alert" data-testid="signin-error">{{ err }}</p>
        }
      </form>
    }
  `,
})
export class Home {
  protected readonly session = inject(Session);
  protected readonly sheets = inject(SheetService);
  protected readonly asOf = inject(AsOf);
  private readonly preview = inject(Preview);
  protected readonly settings = inject(SettingsService);
  protected readonly localeService = inject(LocaleService);
  private readonly columns = inject(ColumnsService);
  protected readonly locales = LOCALES;
  /** The locale picked in the select, not yet saved. */
  protected readonly localeInput = signal<Locale>('en');
  protected readonly localeError = signal<string | null>(null);

  constructor() {
    const host = inject(ElementRef).nativeElement as HTMLElement;
    afterNextRender(() => this.localeService.watch(host));
    inject(DestroyRef).onDestroy(() => this.localeService.unwatch());
  }

  protected readonly nameInput = signal('');
  protected readonly signInError = signal<string | null>(null);
  protected readonly sheetIdInput = signal('');
  protected readonly sheetError = signal<string | null>(null);
  protected readonly todayInput = signal('');
  protected readonly todayError = signal<string | null>(null);
  protected readonly asOfInput = signal('');
  protected readonly asOfError = signal<string | null>(null);
  /** The as-of date the sheet on screen was read as of. */
  protected readonly asOfShown = signal<string | null>(null);
  protected readonly previewInput = signal('');
  protected readonly previewError = signal<string | null>(null);
  /** The preview date the figures on screen were read for. */
  protected readonly previewShown = signal<string | null>(null);
  protected readonly cloneInput = signal('');
  /** The id of the last clone made from the sheet on screen; null when none was made. */
  protected readonly clonedTo = signal<string | null>(null);
  /** A clone is waiting for the store: a second press is ignored. */
  private cloning = false;
  /** A today change is waiting for the store: a second submit is ignored. */
  private savingToday = false;
  /** An archive is waiting for the store: a second press is ignored. */
  private archiving = false;

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected signIn(event: Event): void {
    event.preventDefault();
    this.signInError.set(null);
    if (!this.session.signIn(this.nameInput())) {
      this.signInError.set('Type your name to sign in.');
      return;
    }
    void this.loadLocale();
  }

  protected asLocale(value: string): Locale {
    return value === 'de' ? 'de' : 'en';
  }

  /** Re-read the signed-in user's locale from the store and show it in the select. */
  private async loadLocale(): Promise<void> {
    const user = this.session.user();
    if (!user) return;
    this.columns.load(user).catch(() => this.columns.error.set('The column choice could not be loaded.'));
    try {
      await this.localeService.load(user);
      this.localeInput.set(this.localeService.locale());
    } catch {
      this.localeError.set('The locale could not be loaded.');
    }
  }

  protected async saveLocale(event: Event): Promise<void> {
    event.preventDefault();
    this.localeError.set(null);
    const user = this.session.user();
    if (!user) return;
    try {
      await this.localeService.save(user, this.localeInput());
    } catch (e) {
      this.localeError.set(refusal(e, 'The locale could not be saved.'));
    }
  }

  protected async load(event: Event): Promise<void> {
    event.preventDefault();
    this.sheetError.set(null);
    this.todayError.set(null);
    this.clonedTo.set(null);
    const id = this.sheetIdInput().trim();
    const user = this.session.user();
    if (!id || !user) {
      this.sheetError.set('Type a sheet id to load.');
      return;
    }
    void this.loadLocale();
    try {
      await this.sheets.load(id, user);
    } catch {
      this.sheetError.set('The sheet could not be loaded.');
    }
  }

  protected async saveToday(event: Event): Promise<void> {
    event.preventDefault();
    if (this.savingToday) return;
    this.todayError.set(null);
    const today = this.todayInput().trim();
    const user = this.session.user();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(today) || !user) {
      this.todayError.set('Pick a date for today.');
      return;
    }
    this.savingToday = true;
    try {
      await this.sheets.setToday(today, user);
    } catch (e) {
      this.todayError.set(refusal(e, 'Today could not be changed.'));
    } finally {
      this.savingToday = false;
    }
  }

  /** Show the sheet as it stood at the end of the typed date (this screen only), re-read from the store. */
  protected async setAsOf(event: Event): Promise<void> {
    event.preventDefault();
    this.asOfError.set(null);
    const date = this.asOfInput().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.asOfError.set('Pick a date to show the sheet as of.');
      return;
    }
    await this.showAsOf(date);
  }

  /** Show the sheet as it is now again. */
  protected async clearAsOf(): Promise<void> {
    this.asOfError.set(null);
    await this.showAsOf(null);
  }

  private async showAsOf(date: string | null): Promise<void> {
    this.todayError.set(null);
    this.asOf.date.set(date);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) return;
    try {
      await this.sheets.load(sheet.id, user);
      if (this.asOf.date() === date) this.asOfShown.set(date);
    } catch {
      this.asOfError.set('The sheet could not be loaded.');
    }
  }

  /** Show every figure as if the sheet's today were the typed date (this screen only), re-read from the store. */
  protected async setPreview(event: Event): Promise<void> {
    event.preventDefault();
    this.previewError.set(null);
    const date = this.previewInput().trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.previewError.set('Pick a date to preview.');
      return;
    }
    await this.showPreview(date);
  }

  /** Show the figures for the sheet's real today again. */
  protected async clearPreview(): Promise<void> {
    this.previewError.set(null);
    await this.showPreview(null);
  }

  private async showPreview(date: string | null): Promise<void> {
    this.preview.date.set(date);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.previewShown.set(date);
      return;
    }
    try {
      await this.sheets.load(sheet.id, user);
      if (this.preview.date() === date) this.previewShown.set(date);
    } catch {
      this.previewError.set('The sheet could not be loaded.');
    }
  }

  protected async cloneSheet(event: Event): Promise<void> {
    event.preventDefault();
    if (this.cloning) return;
    this.todayError.set(null);
    this.clonedTo.set(null);
    const to = this.cloneInput().trim();
    const user = this.session.user();
    if (!to || !user) {
      this.todayError.set('Type the id of a new sheet to clone to.');
      return;
    }
    this.cloning = true;
    try {
      this.clonedTo.set(await this.sheets.cloneTo(to, user));
    } catch (e) {
      this.todayError.set(refusal(e, 'The sheet could not be cloned.'));
    } finally {
      this.cloning = false;
    }
  }

  protected async archive(): Promise<void> {
    if (this.archiving) return;
    this.todayError.set(null);
    const user = this.session.user();
    if (!user) return;
    this.archiving = true;
    try {
      await this.sheets.archive(user);
    } catch (e) {
      this.todayError.set(refusal(e, 'The sheet could not be archived.'));
    } finally {
      this.archiving = false;
    }
  }
}

/** The store's reason for refusing a request, when it gave one as text; otherwise the fallback. */
function refusal(e: unknown, fallback: string): string {
  if (e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error.trim()) return e.error;
  return fallback;
}
