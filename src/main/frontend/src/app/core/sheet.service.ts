import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Sheet {
  id: string;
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
}
