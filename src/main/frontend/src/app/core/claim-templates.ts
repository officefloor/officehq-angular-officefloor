import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from './session';

export interface ClaimTemplate {
  name: string;
  /** Two decimals. */
  amount: string;
  note: string;
}

interface ClaimTemplatesResponse {
  templates: ClaimTemplate[];
}

/**
 * The active sheet's claim templates, by name, re-read on every load. A claim made from one copies its
 * amount and note at that moment.
 */
@Injectable({ providedIn: 'root' })
export class ClaimTemplates {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly templates = signal<ClaimTemplate[]>([]);
  private fetches = 0;

  constructor() {
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.templates.set([]);
        if (sheet !== null) void this.fetch(sheet);
      });
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/claim-templates`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const res = await firstValueFrom(this.http.get<ClaimTemplatesResponse>(this.url(sheet)));
      if (n === this.fetches && this.session.sheet() === sheet) this.templates.set(res.templates ?? []);
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  /** Save a template (replacing one of the same name). Returns an error message, or null once saved. */
  async save(name: string, amount: string, note: string): Promise<string | null> {
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) return 'Load a sheet first.';
    try {
      const res = await firstValueFrom(this.http.post<ClaimTemplatesResponse>(this.url(sheet), { by, name, amount, note }));
      this.fetches++;
      if (this.session.sheet() === sheet) this.templates.set(res.templates ?? []);
      return null;
    } catch (err) {
      return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
        ? err.error
        : 'The template could not be saved.';
    }
  }
}
