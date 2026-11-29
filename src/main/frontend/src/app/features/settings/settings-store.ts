import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface RoleEntry {
  user: string;
  role: string;
}

interface SettingsResponse {
  /** Two decimals; null for no limit. */
  clerkLimit: string | null;
  /** Two decimals: the least a claim's live due may be. */
  floor: string;
  /** Whole days from a claim's date to its due-by. */
  terms: number;
  roles: RoleEntry[];
  /** Two decimals: charged on an overdue claim's figure per full 30 days. */
  latePct: string;
  /** yyyy-mm-dd: a claim dated before it rounds half up, else half to even; blank for the sheet's today. */
  policyDate: string;
  /** yyyy-mm-dd: from this date claims opened are numbered within their period; blank for off. */
  periodNumberingFrom: string;
  /** Each grade's own terms in whole days, by grade; blank for a grade that uses the sheet's terms. */
  gradeTerms?: Record<string, string>;
  /** Two decimals: the most a person's due-total may be; null for none. */
  cap?: string | null;
}

/** The grades that may have terms of their own. */
export const GRADES = ['A', 'B', 'C'] as const;

/** The roles a user name may have: clerk is the default for any name. */
export const ROLES = ['clerk', 'steward'] as const;

/** A clerk limit of 0.00 or more with at most two decimals. */
export const LIMIT = /^\d{1,9}(\.\d{1,2})?$/;

/** The floor a sheet starts with. */
export const DEFAULT_FLOOR = '1.00';

/** The terms a sheet starts with: a claim is due by its date plus these days. */
export const DEFAULT_TERMS = '14';

/** The late percent a sheet starts with. */
export const DEFAULT_LATE_PCT = '0.00';

/** Terms of 0 or more whole days. */
export const DAYS = /^\d{1,4}$/;

/** The settings a save may change, by key. */
export interface SettingsChange {
  clerkLimit?: string | null;
  floor?: string | null;
  terms?: string | null;
  latePct?: string | null;
  policyDate?: string | null;
  periodNumberingFrom?: string | null;
  cap?: string | null;
  /** Each grade's own terms to save, by grade; null or blank for the sheet's terms. */
  gradeTerms?: Record<string, string | null>;
}

/** A policy date: yyyy-mm-dd. */
export const DATE = /^\d{4}-\d{2}-\d{2}$/;

/** The active sheet's settings (its clerk limit) and the roles set on it, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class SettingsStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  readonly clerkLimit = signal<string | null>(null);
  readonly floor = signal<string>(DEFAULT_FLOOR);
  /** The floor in cents. */
  readonly floorCents = computed(() => {
    const [whole, frac = ''] = this.floor().split('.');
    return BigInt(whole || '0') * 100n + BigInt((frac + '00').slice(0, 2));
  });
  /** The terms in force, in whole days. */
  readonly terms = signal<string>(DEFAULT_TERMS);
  /** The late percent in force, two decimals. */
  readonly latePct = signal<string>(DEFAULT_LATE_PCT);
  /** The late percent in hundredths of a percent. */
  readonly lateHundredths = computed(() => {
    const [whole, frac = ''] = this.latePct().split('.');
    return BigInt(whole || '0') * 100n + BigInt((frac + '00').slice(0, 2));
  });
  /** The policy date as set (yyyy-mm-dd); blank for the sheet's today. */
  readonly policyDate = signal<string>('');
  /** The period numbering date as set (yyyy-mm-dd); blank for off. */
  readonly periodNumberingFrom = signal<string>('');
  /** Each grade's own terms as set, by grade; blank for a grade that uses the sheet's terms. */
  readonly gradeTerms = signal<Record<string, string>>({});
  /** The cap in force (two decimals); null for none. */
  readonly cap = signal<string | null>(null);
  /** The cap in cents; null for none. */
  readonly capCents = computed(() => {
    const cap = this.cap();
    if (cap === null || cap === '') return null;
    const [whole, frac = ''] = cap.split('.');
    return BigInt(whole || '0') * 100n + BigInt((frac + '00').slice(0, 2));
  });
  readonly roles = signal<RoleEntry[]>([]);
  private loads = 0;

  /** Re-reads a sheet's settings from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.clerkLimit.set(null);
    this.floor.set(DEFAULT_FLOOR);
    this.terms.set(DEFAULT_TERMS);
    this.latePct.set(DEFAULT_LATE_PCT);
    this.policyDate.set('');
    this.periodNumberingFrom.set('');
    this.gradeTerms.set({});
    this.cap.set(null);
    this.roles.set([]);
    const s = await firstValueFrom(
      this.http.get<SettingsResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/settings`),
    );
    if (load === this.loads) this.apply(s);
  }

  /** Sets a user name's role on the sheet. */
  async setRole(name: string, role: string): Promise<void> {
    const { sheetId, user } = this.context();
    const entry = await this.send(
      this.http.put<RoleEntry>(
        `/api/sheets/${encodeURIComponent(sheetId)}/roles/${encodeURIComponent(name)}`,
        { user, role },
      ),
    );
    if (this.session.sheetId() === sheetId) {
      this.roles.update((list) =>
        [...list.filter((r) => r.user !== entry.user), entry].sort((a, b) => a.user.localeCompare(b.user)),
      );
    }
  }

  /** Saves the settings the change carries: the clerk limit (null for none), the floor (null for the default). */
  async save(change: SettingsChange): Promise<void> {
    const { sheetId, user } = this.context();
    const keys: string[] = [];
    if ('clerkLimit' in change) keys.push('clerk-limit');
    if ('floor' in change) keys.push('floor');
    if ('terms' in change) keys.push('terms');
    if ('latePct' in change) keys.push('late-pct');
    if ('policyDate' in change) keys.push('policy-date');
    if ('periodNumberingFrom' in change) keys.push('period-numbering-from');
    if ('cap' in change) keys.push('cap');
    const gradeTerms: Record<string, string | null> = {};
    for (const [grade, days] of Object.entries(change.gradeTerms ?? {})) {
      keys.push(`terms-${grade}`);
      gradeTerms[grade] = days ?? null;
    }
    const s = await this.send(
      this.http.put<SettingsResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/settings`, {
        user,
        clerkLimit: change.clerkLimit ?? null,
        floor: change.floor ?? null,
        terms: change.terms ?? null,
        latePct: change.latePct ?? null,
        policyDate: change.policyDate ?? null,
        periodNumberingFrom: change.periodNumberingFrom ?? null,
        cap: change.cap ?? null,
        gradeTerms,
        keys,
      }),
    );
    if (this.session.sheetId() === sheetId) this.apply(s);
  }

  private apply(s: SettingsResponse): void {
    this.clerkLimit.set(s.clerkLimit);
    this.floor.set(s.floor ?? DEFAULT_FLOOR);
    this.terms.set(s.terms === null || s.terms === undefined ? DEFAULT_TERMS : String(s.terms));
    this.latePct.set(s.latePct ?? DEFAULT_LATE_PCT);
    this.policyDate.set(s.policyDate ?? '');
    this.periodNumberingFrom.set(s.periodNumberingFrom ?? '');
    this.gradeTerms.set(s.gradeTerms ?? {});
    this.cap.set(s.cap ?? null);
    this.roles.set(s.roles);
  }

  private context(): { sheetId: string; user: string } {
    const sheetId = this.session.sheetId();
    const user = this.session.user();
    if (!sheetId || !user) throw new Error('Load a sheet first.');
    return { sheetId, user };
  }

  /** Sends a change; a refusal becomes an Error carrying the server's reason. */
  private async send<T>(request: Observable<T>): Promise<T> {
    try {
      return await firstValueFrom(request);
    } catch (e) {
      const reason = e instanceof HttpErrorResponse ? (e.error as { error?: unknown } | null)?.error : null;
      throw new Error(typeof reason === 'string' ? reason : 'The change could not be saved.');
    }
  }
}
