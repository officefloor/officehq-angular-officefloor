import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AsOf } from './as-of';
import { Preview } from './preview';
import { Claims } from './claims';
import { People } from './people';
import { Holidays } from './holidays';
import { VoidReasons } from './void-reasons';
import { Grades } from './grades';
import { Pools } from './pools';
import { PoolHistory } from './pool-history';
import { Crews } from './crews';
import { Templates } from './templates';
import { Notes } from './notes';
import { Plans } from './plans';
import { Periods } from './periods';
import { Openings } from './openings';
import { Rates } from './rates';
import { Settings } from './settings';
import { UserLocale } from './user-locale';
import { UserColumns } from './user-columns';

export interface Sheet {
  id: string;
  /** The sheet's today (yyyy-mm-dd): every date decision and default date uses it. */
  today: string;
  /** An archived sheet shows everything and refuses every change. */
  archived: boolean;
  /** The number of the sheet's last bulk-settle batch, even once its claims left the sheet; "" when none. */
  lastBatch?: string;
}

/** The signed-in name and the active sheet: everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  private readonly rates = inject(Rates);
  private readonly periods = inject(Periods);
  private readonly openings = inject(Openings);
  private readonly holidays = inject(Holidays);
  private readonly voidReasons = inject(VoidReasons);
  private readonly grades = inject(Grades);
  private readonly pools = inject(Pools);
  private readonly poolHistory = inject(PoolHistory);
  private readonly crews = inject(Crews);
  private readonly templates = inject(Templates);
  private readonly notes = inject(Notes);
  private readonly plans = inject(Plans);
  private readonly settings = inject(Settings);
  private readonly asOf = inject(AsOf);
  private readonly preview = inject(Preview);
  private readonly locale = inject(UserLocale);
  private readonly columns = inject(UserColumns);

  readonly user = signal<string | null>(null);
  /** The active sheet as the store holds it, with its own today. */
  private readonly stored = signal<Sheet | null>(null);
  /**
   * The active sheet as the screen shows it: while an as-of date is set, that date stands in for the sheet's
   * today in every figure; else while a preview date is set, that one does.
   */
  readonly sheet = computed<Sheet | null>(() => {
    const sheet = this.stored();
    const shownToday = this.shownToday(sheet?.today ?? '');
    return sheet && shownToday !== sheet.today ? { ...sheet, today: shownToday } : sheet;
  });
  /** The sheet's own today, as the store holds it ("" with no sheet). */
  readonly storedToday = computed(() => this.stored()?.today ?? '');
  /** The as-of date the screen is shown at, once the sheet has been read as of it ("" for none). */
  readonly asOfShown = signal('');
  /** The preview date the screen is shown at, once the sheet has been read at it ("" for none). */
  readonly previewShown = signal('');

  /** The today every figure is worked out on: the as-of date, else the preview date, else the sheet's own. */
  private shownToday(today: string): string {
    return this.asOf.date() || this.preview.date() || today;
  }

  signIn(name: string): void {
    this.user.set(name.trim());
    this.stored.set(null);
    this.asOf.date.set('');
    this.asOfShown.set('');
    this.preview.date.set('');
    this.previewShown.set('');
    this.people.list.set([]);
    this.people.addedHere.set(new Set());
    this.people.selected.set(new Set());
    this.claims.list.set([]);
    this.claims.storedTags.set([]);
    this.claims.today.set('');
    this.claims.selected.set(new Set());
    this.rates.list.set([]);
    this.rates.inherited.set([]);
    this.periods.list.set([]);
    this.openings.list.set([]);
    this.holidays.list.set([]);
    this.voidReasons.list.set([]);
    this.grades.list.set([]);
    this.pools.list.set([]);
    this.poolHistory.list.set([]);
    this.crews.list.set([]);
    this.templates.list.set([]);
    this.notes.list.set([]);
    this.plans.list.set([]);
    this.settings.reset();
    this.locale.current.set('en');
    void this.locale.load(name).catch(() => undefined);
    this.columns.hidden.set([]);
    void this.columns.load(name).catch(() => undefined);
  }

  /** Re-reads the sheet from the store; a sheet never loaded before starts empty. */
  async loadSheet(id: string): Promise<void> {
    const headers = new HttpHeaders({ 'X-User': this.user() ?? '' });
    const sheet = await firstValueFrom(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(id.trim())}`, null, { headers }),
    );
    const [people, claims, rates, periods, settings, holidays, tags, voidReasons, templates, pools, inherited, plans, crews, openings, notes, , , poolHistory, grades] = await Promise.all([
      this.people.fetch(sheet.id, this.user() ?? ''),
      this.claims.fetch(sheet.id, this.user() ?? ''),
      this.rates.fetch(sheet.id, this.user() ?? ''),
      this.periods.fetch(sheet.id, this.user() ?? ''),
      this.settings.fetch(sheet.id, this.user() ?? ''),
      this.holidays.fetch(sheet.id, this.user() ?? ''),
      this.claims.fetchTags(sheet.id, this.user() ?? ''),
      this.voidReasons.fetch(sheet.id, this.user() ?? ''),
      this.templates.fetch(sheet.id, this.user() ?? ''),
      this.pools.fetch(sheet.id, this.user() ?? ''),
      this.rates.fetchInherited(sheet.id, this.user() ?? ''),
      this.plans.fetch(sheet.id, this.user() ?? ''),
      this.crews.fetch(sheet.id, this.user() ?? ''),
      this.openings.fetch(sheet.id, this.user() ?? ''),
      this.notes.fetch(sheet.id, this.user() ?? ''),
      this.locale.load(this.user() ?? ''),
      this.columns.load(this.user() ?? ''),
      this.poolHistory.fetch(sheet.id, this.user() ?? ''),
      this.grades.fetch(sheet.id, this.user() ?? ''),
    ]);
    this.stored.set(sheet);
    this.claims.today.set(this.shownToday(sheet.today));
    this.claims.sheetLastBatch.set(sheet.lastBatch ?? '');
    this.asOfShown.set(this.asOf.date());
    this.previewShown.set(this.preview.date());
    this.people.list.set(people);
    this.people.addedHere.set(new Set());
    this.people.selected.set(new Set());
    this.claims.list.set(claims);
    this.claims.storedTags.set(tags);
    this.claims.selected.set(new Set());
    this.rates.list.set(rates);
    this.rates.inherited.set(inherited);
    this.periods.list.set(periods);
    this.openings.list.set(openings);
    this.holidays.list.set(holidays);
    this.voidReasons.list.set(voidReasons);
    this.grades.list.set(grades);
    this.templates.list.set(templates);
    this.notes.list.set(notes);
    this.plans.list.set(plans);
    this.pools.list.set(pools);
    this.poolHistory.list.set(poolHistory);
    this.crews.list.set(crews);
    this.settings.current.set(settings);
  }

  /** Changes the active sheet's today; rejects (and changes nothing) when it is not a date. */
  async setToday(today: string): Promise<void> {
    const current = this.sheet();
    if (!current) return;
    const headers = new HttpHeaders({ 'X-User': this.user() ?? '' });
    const sheet = await firstValueFrom(
      this.http.put<Sheet>(
        `/api/sheets/${encodeURIComponent(current.id)}/today`,
        { today: today.trim() },
        { headers },
      ),
    );
    // the settings shown are the ones in force on the sheet's today: re-read them for the new today; the people
    // too, as leaving a day stores a snapshot on each of them
    const [settings, poolHistory, people] = await Promise.all([
      this.settings.fetch(sheet.id, this.user() ?? ''),
      this.poolHistory.fetch(sheet.id, this.user() ?? ''),
      this.people.fetch(sheet.id, this.user() ?? ''),
    ]);
    this.poolHistory.list.set(poolHistory);
    this.people.list.set(people);
    this.stored.set(sheet);
    this.claims.today.set(this.shownToday(sheet.today));
    this.claims.sheetLastBatch.set(sheet.lastBatch ?? '');
    this.settings.current.set(settings);
  }

  /** Archives the active sheet; rejects (and changes nothing) for anyone but a steward, or when already archived. */
  async archive(): Promise<void> {
    const current = this.sheet();
    if (!current) return;
    const headers = new HttpHeaders({ 'X-User': this.user() ?? '' });
    const sheet = await firstValueFrom(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(current.id)}/archive`, null, { headers }),
    );
    this.stored.set(sheet);
  }

  /**
   * Clones the active sheet to another id, which must never have been used; gives back the clone's id. Rejects
   * (and changes nothing) for anyone but a steward, or an id already used.
   */
  async cloneSheet(toSheetId: string): Promise<string> {
    const current = this.sheet();
    if (!current) return '';
    const headers = new HttpHeaders({ 'X-User': this.user() ?? '' });
    const made = await firstValueFrom(
      this.http.post<{ fromSheetId: string; toSheetId: string }>(
        `/api/sheets/${encodeURIComponent(current.id)}/clone`,
        { toSheetId: toSheetId.trim() },
        { headers },
      ),
    );
    return made.toSheetId;
  }

  /**
   * Shows the active sheet as of a date (yyyy-mm-dd; "" clears it, showing the sheet as it is now): re-reads
   * it as it stood at the end of that date. Rejects (and changes nothing) when the date is not a date.
   */
  async setAsOf(date: string): Promise<void> {
    const value = date.trim();
    if (value && !isDate(value)) throw new Error('The as-of date must be a date (yyyy-mm-dd).');
    const was = this.asOf.date();
    this.asOf.date.set(value);
    const current = this.stored();
    if (!current) {
      this.asOfShown.set(value);
      return;
    }
    try {
      await this.loadSheet(current.id);
    } catch (err) {
      this.asOf.date.set(was);
      throw err;
    }
  }

  /**
   * Shows the active sheet as if its today were a date (yyyy-mm-dd; "" clears it), over its current records: re-reads
   * it at that date. Nothing is stored and nothing a change of today does happens. Rejects (and changes nothing)
   * when the date is not a date.
   */
  async setPreview(date: string): Promise<void> {
    const value = date.trim();
    if (value && !isDate(value)) throw new Error('The preview date must be a date (yyyy-mm-dd).');
    const was = this.preview.date();
    this.preview.date.set(value);
    const current = this.stored();
    if (!current) {
      this.previewShown.set(value);
      return;
    }
    try {
      await this.loadSheet(current.id);
    } catch (err) {
      this.preview.date.set(was);
      throw err;
    }
  }
}

/** Whether the text is a real date written yyyy-mm-dd. */
function isDate(text: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(text)) return false;
  const d = new Date(text + 'T00:00:00Z');
  return !Number.isNaN(d.getTime()) && d.toISOString().slice(0, 10) === text;
}
