import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Sheet {
  id: string;
  /** The sheet's own date (yyyy-mm-dd). Every date decision and default uses it, never the clock. */
  today: string;
  /** An archived sheet stays visible, but nothing on it can be changed. */
  archived: boolean;
  /** The number of the sheet's last bulk settle batch; '' when there has been none. */
  lastBatch?: string;
}

/** The active sheet. Every load re-reads the sheet from the store. */
@Injectable({ providedIn: 'root' })
export class SheetService {
  private readonly http = inject(HttpClient);
  private loadSeq = 0;

  readonly current = signal<Sheet | null>(null);

  /** Load (or start) the sheet with this id as `user`. Only the latest load wins. */
  async load(id: string, user: string): Promise<void> {
    const seq = ++this.loadSeq;
    const sheet = await firstValueFrom(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(id)}`, { user }),
    );
    if (seq === this.loadSeq) this.current.set(sheet);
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
    if (this.current()?.id === archived.id) this.current.set(archived);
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
