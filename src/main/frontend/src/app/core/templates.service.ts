import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Claim } from './claims.service';

/** A claim template: a name, an amount (two decimals) and a note. */
export interface ClaimTemplate {
  name: string;
  amount: string;
  note: string;
}

@Injectable({ providedIn: 'root' })
export class TemplatesService {
  private readonly http = inject(HttpClient);
  private loadSeq = 0;

  /** The loaded sheet's claim templates, in the order first saved. */
  readonly templates = signal<ClaimTemplate[]>([]);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Re-read the sheet's templates from the store. Only the latest load wins. */
  async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    this.templates.set([]);
    const list = await firstValueFrom(this.http.get<ClaimTemplate[]>(`${this.base(sheetId)}/templates`));
    if (seq === this.loadSeq) this.templates.set(list);
  }

  /** Save a template; a name already saved is replaced. */
  async save(sheetId: string, user: string, t: ClaimTemplate): Promise<ClaimTemplate[]> {
    const list = await firstValueFrom(this.http.post<ClaimTemplate[]>(`${this.base(sheetId)}/templates`, { user, ...t }));
    this.loadSeq++;
    this.templates.set(list);
    return list;
  }

  /** Add a DRAFT claim to a person with the template's amount and note as they are now. */
  addClaim(sheetId: string, personId: string, user: string, template: string): Promise<Claim> {
    return firstValueFrom(
      this.http.post<Claim>(`${this.base(sheetId)}/people/${encodeURIComponent(personId)}/template-claims`, { user, template }),
    );
  }
}
