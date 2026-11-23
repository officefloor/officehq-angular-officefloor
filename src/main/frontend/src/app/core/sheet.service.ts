import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { AsOf } from './as-of';
import { Preview } from './preview';

export interface Sheet {
  id: string;
  /**
   * The date every figure on this screen is shown for (yyyy-mm-dd): the sheet's own date, or the screen's preview date
   * while one is set. Every figure uses it, never the clock.
   */
  today: string;
  /** The sheet's own date (yyyy-mm-dd), whatever the preview: every change and default uses it. */
  realToday: string;
  /** An archived sheet stays visible, but nothing on it can be changed. */
  archived: boolean;
  /** The number of the sheet's last bulk settle batch; '' when there has been none. */
  lastBatch?: string;
}

/** The active sheet. Every load re-reads the sheet from the store. */
@Injectable({ providedIn: 'root' })
export class SheetService {
  private readonly http = inject(HttpClient);
  private readonly asOf = inject(AsOf);
  private readonly preview = inject(Preview);
  private loadSeq = 0;

  readonly current = signal<Sheet | null>(null);

  /** Load (or start) the sheet with this id as `user`. Only the latest load wins. */
  async load(id: string, user: string): Promise<void> {
    const seq = ++this.loadSeq;
    const sheet = await firstValueFrom(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(id)}`, { user }),
    );
    if (seq === this.loadSeq) this.current.set(this.shown(sheet));
  }

  /** Change the active sheet's today, then re-read the sheet so everything uses the new date. */
  async setToday(today: string, user: string): Promise<void> {
    const sheet = this.current();
    if (!sheet) throw new Error('No sheet is loaded');
    await firstValueFrom(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/today`, { user, today }),
    );
    await this.load(sheet.id, user);
  }

  /** The sheet as this screen shows it: its figures for the preview date while one is set (not while shown as of a date). */
  private shown(sheet: Sheet): Sheet {
    const preview = this.asOf.date() ? null : this.preview.date();
    return { ...sheet, realToday: sheet.today, today: preview ?? sheet.today };
  }

  /** Show the number of the sheet's last bulk settle batch, as a bulk settle reported it. */
  setLastBatch(id: string, lastBatch: string): void {
    const sheet = this.current();
    if (sheet?.id === id) this.current.set({ ...sheet, lastBatch });
  }

  /** Archive the active sheet (a steward only), then show it as stored. */
  async archive(user: string): Promise<void> {
    const sheet = this.current();
    if (!sheet) throw new Error('No sheet is loaded');
    const archived = await firstValueFrom(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/archive`, { user }),
    );
    if (this.current()?.id === archived.id) this.current.set(this.shown(archived));
  }

  /** Clone the active sheet to another, never used, id (a steward only). Resolves to the id cloned to. */
  async cloneTo(to: string, user: string): Promise<string> {
    const sheet = this.current();
    if (!sheet) throw new Error('No sheet is loaded');
    const made = await firstValueFrom(
      this.http.post<{ from: string; to: string }>(`/api/sheets/${encodeURIComponent(sheet.id)}/clone`, { user, to }),
    );
    return made.to;
  }
}
