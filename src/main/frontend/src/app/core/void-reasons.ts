import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from './session';

interface VoidReasonsResponse {
  reasons: string[];
}

/**
 * The active sheet's void reasons, in the order added, re-read on every load. While the list is not
 * empty, voiding a claim needs one of them.
 */
@Injectable({ providedIn: 'root' })
export class VoidReasons {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly reasons = signal<string[]>([]);
  private fetches = 0;

  constructor() {
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.reasons.set([]);
        if (sheet !== null) void this.fetch(sheet);
      });
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/void-reasons`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const res = await firstValueFrom(this.http.get<VoidReasonsResponse>(this.url(sheet)));
      if (n === this.fetches && this.session.sheet() === sheet) this.reasons.set(res.reasons ?? []);
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  /** Add a reason to the list. Returns an error message, or null once added. */
  async add(reason: string): Promise<string | null> {
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) return 'Load a sheet first.';
    try {
      const res = await firstValueFrom(this.http.post<VoidReasonsResponse>(this.url(sheet), { by, reason }));
      this.fetches++;
      if (this.session.sheet() === sheet) this.reasons.set(res.reasons ?? []);
      return null;
    } catch (err) {
      return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
        ? err.error
        : 'The void reason could not be added.';
    }
  }
}
