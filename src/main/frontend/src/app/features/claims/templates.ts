import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Claim, Claims } from './claims';

/** A claim template on the sheet: a name, an amount and a note. */
export interface ClaimTemplate {
  name: string;
  amount: string;
  note: string;
}

/** The sheet's claim templates, by name. Re-read on every sheet load. A claim made from a template
 *  copies its amount and note as the store holds them at that moment. */
@Injectable({ providedIn: 'root' })
export class Templates {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly claims = inject(Claims);
  private seq = 0;

  readonly list = signal<ClaimTemplate[]>([]);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      this.list.set([]);
      void this.reload(id);
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}`;
  }

  /** Re-read the templates from the store. */
  async reload(sheet: string | null = this.session.sheetId()): Promise<void> {
    const seq = ++this.seq;
    if (!sheet) return;
    try {
      const list = await firstValueFrom(this.http.get<ClaimTemplate[]>(`${this.url(sheet)}/templates`));
      if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
    } catch {
      /* stays as it was; the next load tries again */
    }
  }

  /** Save a template (a name saved again is replaced); throws with the refusal. */
  async save(t: ClaimTemplate): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) return;
    const seq = ++this.seq;
    const list = await firstValueFrom(
      this.http.post<ClaimTemplate[]>(`${this.url(sheet)}/templates`, { ...t, user: this.session.user() ?? '' }),
    );
    if (seq === this.seq && this.session.sheetId() === sheet) this.list.set(list);
  }

  /** Add a DRAFT claim to a person from the named template; throws with the refusal. */
  async addClaim(personId: number, template: string): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) return;
    const c = await firstValueFrom(
      this.http.post<Claim>(`${this.url(sheet)}/people/${personId}/template-claims`, {
        template,
        user: this.session.user() ?? '',
      }),
    );
    this.claims.added(sheet, c);
  }
}
