import { HttpClient } from '@angular/common/http';
import { Injectable, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export type Role = 'clerk' | 'steward';
export const ROLES: readonly Role[] = ['clerk', 'steward'];

export interface RoleAssignment {
  user: string;
  role: Role;
}

export interface SheetSettings {
  roles: RoleAssignment[];
  /** The clerk limit with two decimals; null when there is no limit. */
  clerkLimit: string | null;
  /** The floor with two decimals: a claim's live due is at least this. */
  floor: string;
  /** The terms in days: a claim's due-by is its date plus these. */
  terms: number;
  /** The late percent with two decimals: an overdue claim gains it for every full 30 days past its due-by. */
  latePct: string;
  /** The rounding policy date (yyyy-mm-dd); null when blank: the sheet's today stands in. */
  policyDate: string | null;
  /** The date period numbering runs from (yyyy-mm-dd); null when it is off. */
  periodNumberingFrom: string | null;
  /** The terms (days) of each grade that has its own; a grade left out uses the sheet's terms. */
  gradeTerms: Record<string, number>;
  /** The cap with two decimals: a person's due-total is at most this; null when there is none. */
  cap: string | null;
}

/** The changes a settings save asks for; a setting left out is left as it is. Blank clerk limit: no limit. */
export interface SettingsChange {
  clerkLimit?: string;
  floor?: string;
  terms?: string;
  latePct?: string;
  /** Blank: the sheet's today. */
  policyDate?: string;
  /** Blank: period numbering off. */
  periodNumberingFrom?: string;
  /** Terms per grade being changed; blank: the grade uses the sheet's terms. */
  gradeTerms?: Record<string, string>;
  /** Blank: no cap. */
  cap?: string;
}

/** The floor a sheet starts with. */
export const DEFAULT_FLOOR = '1.00';

/** The terms a sheet starts with, in days. */
export const DEFAULT_TERMS = 14;

/** The late percent a sheet starts with. */
export const DEFAULT_LATE_PCT = '0.00';

/** The active sheet's settings: the role of each user name, the clerk limit and the floor. Re-read on each sheet load. */
@Injectable({ providedIn: 'root' })
export class Settings {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private request = 0;

  readonly roles = signal<RoleAssignment[]>([]);
  readonly clerkLimit = signal<string | null>(null);
  /** The floor in force; null while the sheet's settings are being read. */
  readonly floor = signal<string | null>(null);
  /** The terms in force (days); null while the sheet's settings are being read. */
  readonly terms = signal<number | null>(null);
  /** The late percent in force; null while the sheet's settings are being read. */
  readonly latePct = signal<string | null>(null);
  /** The policy date as set; null when blank (the sheet's today stands in) or while being read. */
  readonly policyDate = signal<string | null>(null);
  /** The date period numbering runs from; null when off or while being read. */
  readonly periodNumberingFrom = signal<string | null>(null);
  /** The terms of each grade that has its own (days), by grade. */
  readonly gradeTerms = signal<Record<string, number>>({});
  /** The cap in force; null when there is none or while being read. */
  readonly cap = signal<string | null>(null);

  constructor() {
    effect(() => {
      this.session.loads();
      untracked(() => void this.reload());
    });
  }

  private async reload(): Promise<void> {
    const token = ++this.request;
    this.apply(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      const res = await firstValueFrom(this.http.get<SheetSettings>(this.base(sheet.id)));
      if (token === this.request && this.session.sheet()?.id === sheet.id) this.apply(res);
    } catch {
      // left empty; the next load reads them again
    }
  }

  private apply(s: SheetSettings | null): void {
    this.roles.set(s?.roles ?? []);
    this.clerkLimit.set(s?.clerkLimit ?? null);
    this.floor.set(s?.floor ?? null);
    this.terms.set(s?.terms ?? null);
    this.latePct.set(s?.latePct ?? null);
    this.policyDate.set(s?.policyDate ?? null);
    this.periodNumberingFrom.set(s?.periodNumberingFrom ?? null);
    this.gradeTerms.set(s?.gradeTerms ?? {});
    this.cap.set(s?.cap ?? null);
  }

  /** Assign a role to a user name. Rejects when the store refuses it. */
  async setRole(name: string, role: string): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(this.http.post<SheetSettings>(`${this.base(sheetId)}/roles`, { user, name, role }));
    if (this.session.sheet()?.id === sheetId) this.apply(res);
  }

  /** Save the settings that changed. Rejects when the store refuses it. */
  async save(change: SettingsChange): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(this.http.put<SheetSettings>(this.base(sheetId), { user, ...change }));
    if (this.session.sheet()?.id === sheetId) this.apply(res);
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/settings`;
  }

  private context(): { user: string; sheetId: string } {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return { user, sheetId: sheet.id };
  }
}
