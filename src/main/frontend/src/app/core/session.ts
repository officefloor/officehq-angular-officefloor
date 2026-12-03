import { HttpClient, HttpInterceptorFn } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Sheet {
  id: string;
  /** The sheet's today (yyyy-mm-dd): every date-dependent decision and default date uses it. */
  today: string;
  /** An archived sheet: everything stays visible and every change is refused. */
  archived: boolean;
  /** The number of the sheet's last bulk settle batch, as the store keeps it; null when there has been none. */
  lastBatch?: number | null;
}

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<Sheet | null>(null);
  /** Counts sheet loads, so what is kept per sheet is re-read each time a sheet is (re-)loaded. */
  readonly loads = signal(0);
  /** The date this screen shows the sheet as of (yyyy-mm-dd), or null for the sheet as it stands. While
   *  set, every read is of the sheet as it stood at the end of that date (it stands in for the sheet's
   *  today), and the store refuses every change. It belongs to this screen only. */
  readonly asOf = signal<string | null>(null);
  /** The preview date this screen shows the figures on (yyyy-mm-dd), or null. While set, every figure is worked
   *  out as if the sheet's today were that date, over the sheet's current records; every change still uses the
   *  sheet's real today. It belongs to this screen only. */
  readonly preview = signal<string | null>(null);
  /** The day the screen's figures are worked out on: the preview date while one is set, else the sheet's today. */
  readonly figureToday = computed(() => this.preview() ?? this.sheet()?.today ?? null);
  /** How many sheet loads and re-reads of the sheet's data are in flight. */
  private reading = 0;

  /** Count a sheet load or re-read as in flight until it is done. */
  track<T>(read: Promise<T>): Promise<T> {
    this.reading++;
    return read.finally(() => this.reading--);
  }

  /**
   * Resolve once no sheet load or re-read is in flight — those a load starts included — so what is built from
   * the loaded data (an export, say) uses the sheet as this screen now shows it (as of its as-of date, if set).
   */
  async settled(): Promise<void> {
    const tick = () => new Promise<void>((resolve) => setTimeout(resolve, 10));
    const deadline = Date.now() + 15_000;
    let quiet = 0;
    while (quiet < 2 && Date.now() < deadline) {
      await tick();
      quiet = this.reading === 0 ? quiet + 1 : 0;
    }
  }

  signIn(name: string): void {
    this.user.set(name);
    this.sheet.set(null);
    this.loads.update((n) => n + 1);
  }

  /** Load a sheet by id, re-read from the store. A never-used id starts an empty sheet. */
  async loadSheet(id: string): Promise<void> {
    const user = this.user();
    if (!user) throw new Error('Sign in first.');
    const sheet = await this.track(
      firstValueFrom(this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(id)}/load`, { user })),
    );
    this.sheet.set(sheet);
    this.loads.update((n) => n + 1);
  }

  /** Show the active sheet as of a date (yyyy-mm-dd), re-read from the store. */
  async setAsOf(date: string): Promise<void> {
    const current = this.sheet();
    if (!current) throw new Error('Load a sheet first.');
    this.asOf.set(date);
    await this.loadSheet(current.id);
  }

  /** Show the active sheet as it stands again, re-read from the store. */
  async clearAsOf(): Promise<void> {
    this.asOf.set(null);
    const current = this.sheet();
    if (current) await this.loadSheet(current.id);
  }

  /** Show the figures as if the sheet's today were the date (yyyy-mm-dd), re-read from the store. */
  async setPreview(date: string): Promise<void> {
    const current = this.sheet();
    if (!current) throw new Error('Load a sheet first.');
    this.preview.set(date);
    await this.loadSheet(current.id);
  }

  /** Show the figures on the sheet's real today again, re-read from the store. */
  async clearPreview(): Promise<void> {
    this.preview.set(null);
    const current = this.sheet();
    if (current) await this.loadSheet(current.id);
  }

  /** Change the active sheet's today. Rejects when the store refuses the date. */
  async setToday(today: string): Promise<void> {
    const user = this.user();
    const current = this.sheet();
    if (!user || !current) throw new Error('Load a sheet first.');
    const sheet = await firstValueFrom(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(current.id)}/today`, { user, today }),
    );
    if (this.sheet()?.id === sheet.id) this.sheet.set(sheet);
  }

  /** Clone the active sheet to another (never used) id; resolves to that id. Rejects when the store refuses. */
  async cloneSheet(to: string): Promise<string> {
    const user = this.user();
    const current = this.sheet();
    if (!user || !current) throw new Error('Load a sheet first.');
    const made = await firstValueFrom(
      this.http.post<{ from: string; to: string }>(`/api/sheets/${encodeURIComponent(current.id)}/clone`, {
        user,
        toSheet: to,
      }),
    );
    return made.to;
  }

  /** Archive the active sheet. Rejects when the store refuses (not a steward, already archived). */
  async archive(): Promise<void> {
    const user = this.user();
    const current = this.sheet();
    if (!user || !current) throw new Error('Load a sheet first.');
    const sheet = await firstValueFrom(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(current.id)}/archive`, { user }),
    );
    if (this.sheet()?.id === sheet.id) this.sheet.set(sheet);
  }
}

/** Every request to the store from a screen showing an as-of date carries that date: reads are of the sheet
 *  as it stood then, and every change is refused. */
export const asOfInterceptor: HttpInterceptorFn = (req, next) => {
  const session = inject(Session);
  const asOf = session.asOf();
  const preview = session.preview();
  if (!req.url.startsWith('/api/')) return next(req);
  let params = req.params;
  if (asOf !== null) params = params.set('asOf', asOf);
  // a preview date only shapes what is read: a change is sent without it and uses the sheet's real today
  if (preview !== null && req.method === 'GET') params = params.set('preview', preview);
  return params === req.params ? next(req) : next(req.clone({ params }));
};
