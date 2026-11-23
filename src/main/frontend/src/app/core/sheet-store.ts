import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface SheetDto {
  id: string;
  /** The sheet's today (yyyy-MM-dd): every date-dependent rule and default date uses it. */
  today: string;
}

// The active sheet. A sheet is chosen by id and re-read from the server each time it is loaded;
// a sheet never loaded before starts empty.
@Injectable({ providedIn: 'root' })
export class SheetStore {
  private readonly http = inject(HttpClient);
  readonly current = signal<SheetDto | null>(null);
  /** The active sheet's today, never the real clock; '' when no sheet is loaded. */
  readonly today = computed(() => this.current()?.today ?? '');
  private seq = 0;

  async load(id: string): Promise<void> {
    const mine = ++this.seq;
    const sheet = await firstValueFrom(
      this.http.put<SheetDto>(`/api/sheets/${encodeURIComponent(id)}`, {}),
    );
    if (mine === this.seq) this.current.set(sheet);
  }

  /** Change the active sheet's today. Rejects (HTTP 400) when the date is not a real date. */
  async setToday(today: string): Promise<void> {
    const sheet = this.current();
    if (!sheet) throw new Error('No sheet loaded.');
    const mine = ++this.seq;
    const updated = await firstValueFrom(
      this.http.put<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/today`, { today }),
    );
    if (mine === this.seq) this.current.set(updated);
  }
}
