import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A user name's role on the sheet. A name with no role set is a clerk. */
export interface Role {
  user: string;
  role: string;
}

export interface SheetSettings {
  /** The clerk limit with two decimals; null when there is no limit. */
  clerkLimit: string | null;
  roles: Role[];
  /** The floor with two decimals: the least a claim's live due can be. */
  floor: string;
  /** The terms in days: a claim's due-by is its date plus these. */
  terms: number;
  /** The late percent with two decimals: an overdue claim's due gains this share of its figure
   *  for every full 30 days it is overdue. */
  latePct: string;
  /** The policy date (yyyy-mm-dd), blank when unset (the sheet's today then serves): a claim
   *  dated before it rounds half up, one on or after it half to even. */
  policyDate: string;
  /** The period numbering from-date (yyyy-mm-dd), blank when off: while the sheet's today is on or
   *  after it, an opened claim is numbered within its period. */
  periodNumberingFrom: string;
  /** The terms in days set for grades, by grade; a grade not listed uses the sheet's terms. */
  gradeTerms: Record<string, number>;
  /** The cap with two decimals: the most a person's due-total can be; null when there is no cap. */
  cap: string | null;
}

/** The terms a sheet starts with, in days. */
export const DEFAULT_TERMS = 14;

/** The floor a sheet starts with, in cents. */
export const DEFAULT_FLOOR_CENTS = 100;

/** "12.34" as 1234. */
function cents(two: string): number {
  const [whole, frac = ''] = two.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/** The active sheet's settings (the clerk limit, the floor and the terms) and roles; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Settings {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private seq = 0;

  readonly clerkLimit = signal<string | null>(null);
  readonly roles = signal<Role[]>([]);
  /** The floor with two decimals; null until read. */
  readonly floor = signal<string | null>(null);
  /** The floor in cents, the starting floor until read. */
  readonly floorCents = computed(() => {
    const f = this.floor();
    return f === null ? DEFAULT_FLOOR_CENTS : cents(f);
  });
  /** The terms in days; null until read. */
  readonly terms = signal<number | null>(null);
  /** The terms in days, the starting terms until read. */
  readonly termsDays = computed(() => this.terms() ?? DEFAULT_TERMS);
  /** The terms in days set per grade; a grade not listed uses the sheet's terms. Null until read. */
  readonly gradeTerms = signal<Record<string, number> | null>(null);
  /** The cap with two decimals; null when there is none (or until read). */
  readonly cap = signal<string | null>(null);
  /** The cap in cents; null when there is none. */
  readonly capCents = computed(() => {
    const c = this.cap();
    return c === null ? null : cents(c);
  });
  /** The late percent with two decimals; null until read. */
  readonly latePct = signal<string | null>(null);
  /** The policy date as set; '' when unset, null until read. */
  readonly policyDate = signal<string | null>(null);
  /** The period numbering from-date as set; '' when off, null until read. */
  readonly periodNumberingFrom = signal<string | null>(null);
  /** What a late charge and rounding need: the sheet's today, the terms, the late percent (0.00
   *  until read) and the policy date in force (the one set, else the sheet's today). */
  readonly late = computed(() => ({
    today: this.session.today(),
    terms: this.termsDays(),
    bp: cents(this.latePct() ?? '0.00'),
    policy: this.policyDate() || this.session.today(),
  }));
  /** True while the settings are being read or saved. */
  readonly pending = signal(false);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reload(id);
    });
  }

  private url(sheet: string, path: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/${path}`;
  }

  private apply(s: SheetSettings): void {
    this.clerkLimit.set(s.clerkLimit);
    this.roles.set(s.roles);
    this.floor.set(s.floor);
    this.terms.set(s.terms);
    this.gradeTerms.set(s.gradeTerms ?? {});
    this.latePct.set(s.latePct);
    this.policyDate.set(s.policyDate ?? '');
    this.periodNumberingFrom.set(s.periodNumberingFrom ?? '');
    this.cap.set(s.cap ?? null);
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.clerkLimit.set(null);
    this.roles.set([]);
    this.floor.set(null);
    this.terms.set(null);
    this.gradeTerms.set(null);
    this.latePct.set(null);
    this.policyDate.set(null);
    this.periodNumberingFrom.set(null);
    this.cap.set(null);
    if (!sheet) return;
    this.pending.set(true);
    try {
      const s = await firstValueFrom(this.http.get<SheetSettings>(this.url(sheet, 'settings')));
      if (seq === this.seq) this.apply(s);
    } catch {
      /* stays empty; the next load tries again */
    } finally {
      if (seq === this.seq) this.pending.set(false);
    }
  }

  async setSetting(key: string, value: string): Promise<void> {
    await this.save('settings', { key, value, user: this.session.user() ?? '' });
  }

  async setRole(name: string, role: string): Promise<void> {
    await this.save('roles', { name, role, user: this.session.user() ?? '' });
  }

  private async save(path: string, body: object): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    const seq = ++this.seq;
    this.pending.set(true);
    try {
      const s = await firstValueFrom(this.http.put<SheetSettings>(this.url(sheet, path), body));
      if (seq === this.seq && this.session.sheetId() === sheet) this.apply(s);
    } finally {
      if (seq === this.seq) this.pending.set(false);
    }
  }
}
