import { Injectable, effect, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { Session } from '../../core/session';

/** A claim template: its name, and the amount (two decimals) and note a claim made from it is given. */
export interface ClaimTemplate {
  name: string;
  amount: string;
  note: string;
}

/** The sheet's claim templates (in the order first saved), re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class ClaimTemplates {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly state = signal<readonly ClaimTemplate[]>([]);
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
    return `/api/sheets/${encodeURIComponent(sheetId)}/templates`;
  }

  /** Re-read the list from the store. */
  reload(): void {
    const sheet = this.session.sheetId();
    const seq = ++this.seq;
    if (!sheet) return;
    this.http.get<ClaimTemplate[]>(this.base(sheet)).subscribe({
      next: (list) => {
        if (seq === this.seq && this.session.sheetId() === sheet) this.state.set(list);
      },
      error: () => undefined,
    });
  }

  /** Save a template: a name saved again has its amount and note replaced. */
  save(sheetId: string, template: ClaimTemplate): Observable<ClaimTemplate> {
    return this.http.post<ClaimTemplate>(this.base(sheetId), template).pipe(
      tap((saved) => {
        if (this.session.sheetId() !== sheetId) return;
        this.seq++;
        this.state.update((l) =>
          l.some((t) => t.name === saved.name) ? l.map((t) => (t.name === saved.name ? saved : t)) : [...l, saved],
        );
      }),
    );
  }
}
