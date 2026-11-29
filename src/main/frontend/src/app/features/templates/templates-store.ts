import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface ClaimTemplate {
  name: string;
  /** Two decimals. */
  amount: string;
  note: string;
}

/** The claim templates on the active sheet, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class TemplatesStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  /** Every template on the sheet, by name. */
  readonly templates = signal<ClaimTemplate[]>([]);
  private loads = 0;

  /** Re-reads the templates of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.templates.set([]);
    const templates = await firstValueFrom(
      this.http.get<ClaimTemplate[]>(`/api/sheets/${encodeURIComponent(sheetId)}/templates`),
    );
    if (load === this.loads) this.templates.set(templates);
  }

  /** Saves a template, replacing one of the same name; a refusal becomes an Error carrying the server's reason. */
  async save(name: string, amount: string, note: string): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let saved: ClaimTemplate;
    try {
      saved = await firstValueFrom(
        this.http.post<ClaimTemplate>(`/api/sheets/${encodeURIComponent(sheetId)}/templates`, { user, name, amount, note }),
      );
    } catch (e) {
      const why = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof why === 'string' ? why : 'The template could not be saved.');
    }
    if (this.session.sheetId() === sheetId) {
      this.templates.update((list) =>
        [...list.filter((t) => t.name !== saved.name), saved].sort((a, b) => (a.name < b.name ? -1 : a.name > b.name ? 1 : 0)),
      );
    }
  }
}
