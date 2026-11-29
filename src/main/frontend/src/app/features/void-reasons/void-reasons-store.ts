import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface VoidReason {
  reason: string;
  /** How many VOID claims were voided with it. */
  count: number;
}

/** The void reasons on the active sheet, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class VoidReasonsStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  /** Every void reason on the sheet, in the order added. */
  readonly reasons = signal<VoidReason[]>([]);
  /** Whether a void needs a reason chosen from the list. */
  readonly required = computed(() => this.reasons().length > 0);
  private loads = 0;

  /** Re-reads the void reasons of a sheet from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.reasons.set([]);
    const reasons = await this.fetch(sheetId);
    if (load === this.loads) this.reasons.set(reasons);
  }

  /** Re-reads the counts (after a claim was voided), keeping the list showing meanwhile. */
  async refresh(): Promise<void> {
    const sheetId = this.session.sheetId();
    if (!sheetId) return;
    const load = ++this.loads;
    try {
      const reasons = await this.fetch(sheetId);
      if (load === this.loads && this.session.sheetId() === sheetId) this.reasons.set(reasons);
    } catch {
      // The counts stay as they were; the next load re-reads them.
    }
  }

  /** Adds a void reason; a refusal becomes an Error carrying the server's reason. */
  async add(reason: string): Promise<void> {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    let added: VoidReason;
    try {
      added = await firstValueFrom(
        this.http.post<VoidReason>(`/api/sheets/${encodeURIComponent(sheetId)}/void-reasons`, { user, reason }),
      );
    } catch (e) {
      const why = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof why === 'string' ? why : 'The void reason could not be added.');
    }
    if (this.session.sheetId() === sheetId) {
      this.reasons.update((list) => [...list.filter((r) => r.reason !== added.reason), added]);
    }
  }

  private fetch(sheetId: string): Promise<VoidReason[]> {
    return firstValueFrom(this.http.get<VoidReason[]>(`/api/sheets/${encodeURIComponent(sheetId)}/void-reasons`));
  }
}
