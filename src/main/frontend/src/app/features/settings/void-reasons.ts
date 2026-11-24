import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A void reason on the sheet's list, with the count of VOID claims voided with it. */
export interface VoidReason {
  reason: string;
  count: number;
}

/** The sheet's void reasons, in the order added. While the list is not empty, voiding a claim needs
 *  one of them. Re-read on every sheet load and after a claim is voided. */
@Injectable({ providedIn: 'root' })
export class VoidReasons {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  readonly list = signal<VoidReason[]>([]);
  readonly reasons = computed(() => this.list().map((r) => r.reason));

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.list.set([]);
      void this.reload(id);
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/void-reasons`;
  }

  /** Re-read the list and its counts from the store. */
  async reload(sheet: string | null = this.session.sheetId()): Promise<void> {
    const seq = ++this.seq;
    if (!sheet) return;
    try {
      const list = await firstValueFrom(this.http.get<VoidReason[]>(this.url(sheet)));
      if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
    } catch {
      /* stays as it was; the next load tries again */
    }
  }

  /** Add a reason to the sheet's list; throws with the refusal. */
  async add(reason: string): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) return;
    const seq = ++this.seq;
    const list = await firstValueFrom(
      this.http.post<VoidReason[]>(this.url(sheet), { reason, user: this.session.user() ?? '' }),
    );
    if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
  }
}
