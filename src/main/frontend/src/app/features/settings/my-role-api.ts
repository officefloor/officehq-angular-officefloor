import { Injectable, effect, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Session } from '../../core/session';

/** The signed-in user's role on a sheet in every rule, as the server answers it. */
export interface MyRole {
  role: string;
}

/**
 * The signed-in user's role on the active sheet, re-read on every sheet load (and once a role is set).
 * Null until it has been read for the sheet now loaded.
 */
@Injectable({ providedIn: 'root' })
export class MyRoleApi {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly state = signal<string | null>(null);
  private seq = 0;

  readonly role = this.state.asReadonly();

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.session.user();
      this.state.set(null);
      this.reload();
    });
  }

  /** Re-read the signed-in user's role from the store. */
  reload(): void {
    const sheet = this.session.sheetId();
    const seq = ++this.seq;
    if (!sheet) return;
    this.http.get<MyRole>(`/api/sheets/${encodeURIComponent(sheet)}/my-role`).subscribe({
      next: (r) => {
        if (seq === this.seq && this.session.sheetId() === sheet) this.state.set(r.role);
      },
      // unreadable: taken as the default role, so the screen still shows the list
      error: () => {
        if (seq === this.seq && this.session.sheetId() === sheet) this.state.set('clerk');
      },
    });
  }
}
