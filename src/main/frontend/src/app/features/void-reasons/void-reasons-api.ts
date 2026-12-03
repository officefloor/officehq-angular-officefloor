import { Injectable, effect, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { Session } from '../../core/session';

/** A void reason on a sheet's list, with the count of VOID claims voided with it. */
export interface VoidReason {
  reason: string;
  count: number;
}

/** The sheet's void reasons (in the order added), re-read on every sheet load and after every void. */
@Injectable({ providedIn: 'root' })
export class VoidReasons {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly state = signal<readonly VoidReason[]>([]);
  private seq = 0;

  readonly list = this.state.asReadonly();

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.state.set([]);
      this.reload();
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/void-reasons`;
  }

  /** Re-read the list (and its counts) from the store. */
  reload(): void {
    const sheet = this.session.sheetId();
    const seq = ++this.seq;
    if (!sheet) return;
    this.http.get<VoidReason[]>(this.base(sheet)).subscribe({
      next: (list) => {
        if (seq === this.seq && this.session.sheetId() === sheet) this.state.set(list);
      },
      error: () => undefined,
    });
  }

  /** Add a reason; refused when blank or already on the list. */
  add(sheetId: string, reason: string): Observable<VoidReason> {
    return this.http.post<VoidReason>(this.base(sheetId), { reason }).pipe(
      tap((added) => {
        if (this.session.sheetId() !== sheetId) return;
        this.seq++;
        this.state.update((l) => [...l.filter((r) => r.reason !== added.reason), added]);
      }),
    );
  }
}
