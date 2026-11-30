import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

interface SheetResponse {
  id: string;
  /** The sheet's today (yyyy-mm-dd): every date decision and default date uses it, never the clock. */
  today: string;
  /** An archived sheet stays visible and changes no more. */
  archived: boolean;
  /** The sheet's today on which it was archived (yyyy-mm-dd); null while not archived. */
  archivedOn: string | null;
  /** The number of the sheet's last bulk-settle batch; 0 when there has been none. */
  lastBatch: number;
}

/** The refusal every change gets while the screen shows the sheet as of a date. */
export const AS_OF_REFUSAL = 'The sheet is shown as of a date: clear the as-of date to make changes.';

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheetId = signal<string | null>(null);
  /** The active sheet's today (yyyy-mm-dd) as the store holds it. */
  readonly sheetToday = signal<string | null>(null);
  /**
   * The as-of date this screen shows the sheet at (yyyy-mm-dd), or null for the sheet as it is now.
   * It belongs to this screen only: the sheet's figures are read as they stood at the end of that day,
   * and every change is refused while it is set.
   */
  readonly asOf = signal<string | null>(null);
  /**
   * The date every figure goes by (yyyy-mm-dd): the as-of date while one is set, else the sheet's
   * today. Use this — never the real clock — for dates.
   */
  readonly today = computed(() => this.asOf() ?? this.preview() ?? this.sheetToday());
  /**
   * The preview date this screen shows the figures at (yyyy-mm-dd), or null for none. It belongs to this
   * screen only: every figure is worked out over the sheet's current records as if the sheet's today were
   * that date, while every change still goes by the sheet's real today (the store's own).
   */
  readonly preview = signal<string | null>(null);
  /** The sheet's today as the screen's changes see it: the as-of date while one is set, never the preview date. */
  readonly realToday = computed(() => this.asOf() ?? this.sheetToday());
  /** The number of the active sheet's last bulk-settle batch; null when there has been none. */
  readonly lastBatch = signal<number | null>(null);
  /** The signed-in user's locale on the active sheet: how figures are shown to them (en unless chosen). */
  readonly locale = signal<string>('en');
  /** The people-list columns the signed-in user switched off on the active sheet (none unless chosen). */
  readonly hiddenColumns = signal<ReadonlySet<string>>(new Set());
  /** The column saves still on their way, in order: a later save never overtakes an earlier one. */
  private columnSaves: Promise<unknown> = Promise.resolve();
  private readonly archivedNow = signal(false);
  private readonly archivedOn = signal<string | null>(null);
  /** Whether the active sheet is archived (as of the as-of date, while one is set). */
  readonly archived = computed(() => {
    const asOf = this.asOf();
    if (asOf === null) return this.archivedNow();
    const on = this.archivedOn();
    return this.archivedNow() && on !== null && on <= asOf;
  });

  signIn(name: string): boolean {
    const n = name.trim();
    if (!n) return false;
    this.user.set(n);
    return true;
  }

  /** Loads a sheet by id; a sheet never loaded before starts empty. */
  async loadSheet(id: string): Promise<void> {
    const sheetId = id.trim();
    if (!sheetId) throw new Error('Enter a sheet id.');
    const user = this.user();
    if (!user) throw new Error('Sign in first.');
    const sheet = await firstValueFrom(
      this.http.put<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}`, { user }),
    );
    const chosen = await firstValueFrom(
      this.http.get<{ locale: string }>(`/api/sheets/${encodeURIComponent(sheet.id)}/locales/${encodeURIComponent(user)}`),
    );
    await this.columnSaves.catch(() => undefined);
    const columns = await firstValueFrom(
      this.http.get<{ hidden: string[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/columns/${encodeURIComponent(user)}`),
    );
    this.sheetId.set(sheet.id);
    this.apply(sheet);
    this.locale.set(chosen.locale || 'en');
    this.hiddenColumns.set(new Set(columns.hidden ?? []));
  }

  /**
   * Switches a people-list column on or off on the signed-in user's screen, and keeps the choice for
   * them on the active sheet; no audit line.
   */
  async setColumnShown(column: string, shown: boolean): Promise<void> {
    const sheetId = this.sheetId();
    const user = this.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    const next = new Set(this.hiddenColumns());
    if (shown) next.delete(column);
    else next.add(column);
    this.hiddenColumns.set(next);
    const hidden = [...next];
    const save = this.columnSaves.catch(() => undefined).then(() =>
      firstValueFrom(
        this.http.put<{ hidden: string[] }>(
          `/api/sheets/${encodeURIComponent(sheetId)}/columns/${encodeURIComponent(user)}`,
          { hidden },
        ),
      ),
    );
    this.columnSaves = save;
    await save;
  }

  /** Saves the signed-in user's locale (en or de); no audit line. */
  async saveLocale(locale: string): Promise<void> {
    const sheetId = this.sheetId();
    const user = this.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    if (locale !== 'en' && locale !== 'de') throw new Error('Choose en or de.');
    const saved = await firstValueFrom(
      this.http.put<{ locale: string }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/locales/${encodeURIComponent(user)}`,
        { locale },
      ),
    );
    if (this.sheetId() === sheetId && this.user() === user) this.locale.set(saved.locale);
  }

  /** Shows the sheet as of the date (yyyy-mm-dd), or as it is now for null. */
  setAsOf(date: string | null): void {
    if (date === null) {
      this.asOf.set(null);
      return;
    }
    const d = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d) || Number.isNaN(Date.parse(d))) throw new Error('Enter the as-of date as yyyy-mm-dd.');
    this.asOf.set(d);
  }

  /** Shows the figures as if the sheet's today were the date (yyyy-mm-dd), or as they are for null. */
  setPreview(date: string | null): void {
    if (date === null) {
      this.preview.set(null);
      return;
    }
    const d = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d) || Number.isNaN(Date.parse(d))) throw new Error('Enter the preview date as yyyy-mm-dd.');
    this.preview.set(d);
  }

  /** Changes the active sheet's today. */
  async setToday(date: string): Promise<void> {
    const today = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(today)) throw new Error('Enter a date as yyyy-mm-dd.');
    const sheetId = this.sheetId();
    const user = this.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    const sheet = await firstValueFrom(
      this.http.put<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/today`, { user, today }),
    );
    if (this.sheetId() === sheet.id) this.apply(sheet);
  }

  /** Archives the active sheet (a steward only); every change to it is refused after. */
  async archive(): Promise<void> {
    const sheetId = this.sheetId();
    const user = this.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    const sheet = await firstValueFrom(
      this.http.put<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/archive`, { user }),
    );
    if (this.sheetId() === sheet.id) this.apply(sheet);
  }

  /** Clones the active sheet (a steward only) to a sheet id never used; the id it was cloned to. */
  async cloneTo(toSheet: string): Promise<string> {
    const sheetId = this.sheetId();
    const user = this.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    const to = toSheet.trim();
    if (!to) throw new Error('Enter the id of the sheet to clone to.');
    const cloned = await firstValueFrom(
      this.http.post<{ clonedTo: string }>(`/api/sheets/${encodeURIComponent(sheetId)}/clone`, { user, toSheet: to }),
    );
    return cloned.clonedTo;
  }

  private apply(sheet: SheetResponse): void {
    this.sheetToday.set(sheet.today);
    this.archivedNow.set(sheet.archived);
    this.archivedOn.set(sheet.archivedOn ?? null);
    this.lastBatch.set(sheet.lastBatch || null);
  }
}
