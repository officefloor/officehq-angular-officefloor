import { SheetReads } from '../../core/sheet-reads';
import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { GRADES } from '../people/people';

/** A user name's role on the sheet. A name with no role set is a clerk. */
export interface Role {
  user: string;
  role: string;
}

/** A delegation of the steward role to a user for an inclusive range (yyyy-mm-dd), by a steward. */
export interface Delegation {
  user: string;
  from: string;
  to: string;
  by: string;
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
   *  plus the charges already added, for every full 30 days it is overdue (compounding). */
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
  /** Every value recorded for each dated key (floor, rounding (half-up or half-even), late-pct, terms, terms-<grade>, clerk-limit,
   *  clerk-limit-<grade>, cap, proof-threshold, proof-threshold-<grade>, note-threshold, review-threshold), in from-date order: two decimals, or days for terms; null for none. */
  dated: Record<string, DatedValue[]>;
  /** The permission matrix: per action, the comma separated roles that may take it; an action not
   *  listed keeps the standing rule. */
  permissions: Record<string, string>;
  /** The grace days (a whole number), blank when off: a today change closes every open period
   *  whose to-date plus these is before the new today. */
  graceDays: string;
  /** The entry date (yyyy-mm-dd), blank when off: while set, the default date of a new claim in
   *  place of the sheet's today. */
  entryDate: string;
  /** The pot with two decimals, blank when none (not dated): each balanced pool splits it among its
   *  members by share. */
  pot: string;
  /** The steward role's delegations, in the order made. */
  delegations: Delegation[];
  /** The parent sheet's id, blank when none (not dated): its rates serve a grade with none in force here. */
  parent: string;
  /** The month (1 to 12) a fiscal year starts; 1 unless set (not dated). */
  fiscalStartMonth: number;
  /** The alert threshold with two decimals, blank when off (not dated). */
  alertThreshold: string;
  /** The escalation gap in whole days, blank when off (not dated): reminding a claim whose previous
   *  reminder was at least this many days before the sheet's today escalates it. */
  escalateAfter: string;
  /** The review SLA in whole days, blank when none (not dated): a REVIEW claim whose review day
   *  plus this many days is before the sheet's today is review-late. */
  reviewSla: string;
  /** The pending SLA in whole days, blank when none (not dated): a PENDING claim whose pending day
   *  plus this many days is before the sheet's today is pending-late. */
  pendingSla: string;
  /** The proof kinds (comma separated: receipt, photo), blank when none (not dated): while set, a
   *  claim above the proof threshold needs a proof of each listed kind. */
  proofKinds: string;
  defaultGrade: string;
  /** The score thresholds, whole numbers, blank when unset (not dated): while both are set each
   *  person shows a band, HIGH at or above the high one, MID at or above the mid one, else LOW. */
  scoreMid: string;
  scoreHigh: string;
  /** The score log switch: 'on', or '' for off (not dated). While on, a today change writes each
   *  person's score on the day being left to the audit file. */
  scoreLog: string;
  /** The most OPEN or PENDING claims a person may hold when a claim of theirs is opened; blank when
   *  none (not dated). */
  maxOpen: string;
  /** The policy versions in the order made (version n at index n-1), each by the from-date it is in
   *  force from (yyyy-mm-dd); null for none, which counts on every date. */
  policyVersions: (string | null)[];
}

/** The actions the permission matrix covers. */
export const PERM_ACTIONS = ['open', 'settle', 'void', 'reassign', 'close', 'reopen', 'today'];

/** A dated setting's value recorded from a date (yyyy-mm-dd); null for none. */
export interface DatedValue {
  from: string;
  value: string | null;
}

/** The value of a dated key in force on a date: the one with the latest from-date on or before it;
 *  undefined when none is recorded on or before it (the key's starting value then serves). */
export function datedOn(values: readonly DatedValue[] | undefined, date: string | null): string | null | undefined {
  if (!values || date === null) return undefined;
  let best: DatedValue | undefined;
  for (const v of values) if (v.from <= date && (!best || best.from < v.from)) best = v;
  return best === undefined ? undefined : best.value;
}

/** The terms a sheet starts with, in days. */
export const DEFAULT_TERMS = 14;

/** The floor a sheet starts with, in cents. */
export const DEFAULT_FLOOR_CENTS = 100;

/** The floor, late percent and terms a sheet starts with, as shown. */
const START: Record<string, string> = { floor: '1.00', 'late-pct': '0.00', terms: String(DEFAULT_TERMS) };

/** "12.34" as 1234. */
function cents(two: string): number {
  const [whole, frac = ''] = two.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/** The active sheet's settings (the dated ones resolved on the sheet's today or a claim's date) and roles; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Settings {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly reads = inject(SheetReads);
  private seq = 0;

  /** Every value recorded per dated key; null until read. */
  readonly dated = signal<Record<string, DatedValue[]> | null>(null);
  readonly roles = signal<Role[]>([]);
  /** The steward role's delegations, in the order made. */
  readonly delegations = signal<Delegation[]>([]);
  /** The permission matrix entries set, by action; null until read. */
  readonly permissions = signal<Record<string, string> | null>(null);

  /** Whether the signed-in user is restricted on the sheet: their role set is restricted and no
   *  delegation of the steward role to them covers the sheet's today. Null until the settings are
   *  read, when it is not yet known. */
  readonly restricted = computed<boolean | null>(() => {
    if (this.dated() === null) return null;
    const user = this.session.user();
    if (!user) return false;
    if (this.roles().find((r) => r.user === user)?.role !== 'restricted') return false;
    const today = this.session.sheetToday() ?? '';
    return !this.delegations().some((d) => d.user === user && d.from <= today && today <= d.to);
  });

  /** The value of a dated key shown for the sheet's today: the one in force, else the key's
   *  starting value (none for a key without one); null until read or when none. */
  private current(key: string): string | null {
    const dated = this.dated();
    if (dated === null) return null;
    const v = datedOn(dated[key], this.session.today());
    return v === undefined ? (START[key] ?? null) : v;
  }

  /** The clerk limit in force on the sheet's today; null when there is none. */
  readonly clerkLimit = computed(() => this.current('clerk-limit'));
  /** The floor in force on the sheet's today (two decimals); null until read. */
  readonly floor = computed(() => this.current('floor'));
  /** The floor in cents in force on a date (the starting floor before any, or until read). */
  readonly floorOn = computed(() => {
    const values = this.dated()?.['floor'];
    return (date: string) => {
      const v = datedOn(values, date);
      return v === undefined || v === null ? DEFAULT_FLOOR_CENTS : cents(v);
    };
  });
  /** The terms in days in force on the sheet's today; null until read. */
  readonly terms = computed(() => {
    const t = this.current('terms');
    return t === null ? null : Number(t);
  });
  /** The terms in days, the starting terms until read. */
  readonly termsDays = computed(() => this.terms() ?? DEFAULT_TERMS);
  /** The terms in days in force per grade on the sheet's today; a grade not listed uses the sheet's terms. Null until read. */
  readonly gradeTerms = computed(() => {
    const dated = this.dated();
    if (dated === null) return null;
    const out: Record<string, number> = {};
    for (const key of Object.keys(dated)) {
      if (!key.startsWith('terms-')) continue;
      const v = this.current(key);
      if (v !== null) out[key.slice('terms-'.length)] = Number(v);
    }
    return out;
  });
  /** The grace in days in force per grade on the sheet's today; a grade not listed has none. Null until read. */
  readonly gradeGrace = computed(() => {
    const dated = this.dated();
    if (dated === null) return null;
    const out: Record<string, number> = {};
    for (const key of Object.keys(dated)) {
      if (!key.startsWith('grace-')) continue;
      const v = this.current(key);
      if (v !== null) out[key.slice('grace-'.length)] = Number(v);
    }
    return out;
  });
  /** The cap in force on the sheet's today (two decimals); null when there is none (or until read). */
  readonly cap = computed(() => this.current('cap'));
  /** The proof threshold in force on the sheet's today (two decimals); null when there is none (or until read). */
  readonly proofThreshold = computed(() => this.current('proof-threshold'));
  /** The clerk limit in force on the sheet's today set for grades, by grade (two decimals); a grade not
   *  listed uses the sheet's clerk limit. */
  readonly gradeClerkLimit = computed(() => {
    const out: Record<string, string> = {};
    for (const g of GRADES) {
      const v = this.current('clerk-limit-' + g);
      if (v !== null) out[g] = v;
    }
    return out;
  });
  /** The proof threshold in force on the sheet's today set for grades, by grade (two decimals); a
   *  grade not listed uses the sheet's proof threshold. */
  readonly gradeProofThreshold = computed(() => {
    const out: Record<string, string> = {};
    for (const g of GRADES) {
      const v = this.current('proof-threshold-' + g);
      if (v !== null) out[g] = v;
    }
    return out;
  });
  /** The note threshold in force on the sheet's today (two decimals); null when there is none (or until read). */
  readonly noteThreshold = computed(() => this.current('note-threshold'));
  /** The review threshold in force on the sheet's today (two decimals); null when there is none (or until read). */
  readonly reviewThreshold = computed(() => this.current('review-threshold'));
  /** The policy versions made, each by its from-date (null: none); empty until read. */
  readonly policyVersions = signal<(string | null)[]>([]);
  /** The current policy version: the number of versions made (0 with none). */
  readonly policyVersion = computed(() => this.policyVersions().length);
  /** The policy version in force on a date: the number of versions whose from-date is on or before
   *  it (a version with no from-date counts always). */
  readonly policyVersionOn = computed(() => {
    const versions = this.policyVersions();
    return (date: string | null) => versions.filter((f) => f === null || (date !== null && f <= date)).length;
  });
  /** The cap in cents in force on a date; null when there is none (or until read). */
  readonly capCentsOn = computed(() => {
    const values = this.dated()?.['cap'];
    return (date: string | null) => {
      const v = datedOn(values, date);
      return v === undefined || v === null ? null : cents(v);
    };
  });
  /** The cap in cents; null when there is none. */
  readonly capCents = computed(() => {
    const c = this.cap();
    return c === null ? null : cents(c);
  });
  /** The rounding mode (half-up or half-even) in force on the sheet's today; null when none (or until read). */
  readonly rounding = computed(() => this.current('rounding'));
  /** The late percent in force on the sheet's today (two decimals); null until read. */
  readonly latePct = computed(() => this.current('late-pct'));
  /** The policy date as set; '' when unset, null until read. */
  readonly policyDate = signal<string | null>(null);
  /** The period numbering from-date as set; '' when off, null until read. */
  readonly periodNumberingFrom = signal<string | null>(null);
  /** The grace days as set; '' when off, null until read. */
  readonly graceDays = signal<string | null>(null);
  /** The entry date as set; '' when off, null until read. */
  readonly entryDate = signal<string | null>(null);
  /** The pot as set; '' when none, null until read. */
  readonly pot = signal<string | null>(null);
  /** The alert threshold as set; '' when off, null until read. */
  readonly alertThreshold = signal<string | null>(null);
  /** The escalation gap in days as set; '' when off, null until read. */
  readonly escalateAfter = signal<string | null>(null);
  /** The review SLA in days as set; '' when none, null until read. */
  readonly reviewSla = signal<string | null>(null);
  /** The pending SLA in days as set; '' when none, null until read. */
  readonly pendingSla = signal<string | null>(null);
  /** The proof kinds as set; '' when none, null until read. */
  readonly proofKinds = signal<string | null>(null);
  readonly defaultGrade = signal<string | null>(null);
  /** The mid and high score thresholds as set; '' when unset, null until read. */
  readonly scoreMid = signal<string | null>(null);
  readonly scoreHigh = signal<string | null>(null);
  /** The score log switch as set: 'on', or '' when off; null until read. */
  readonly scoreLog = signal<string | null>(null);
  /** The maximum of open claims per person as set; '' when none, null until read. */
  readonly maxOpen = signal<string | null>(null);
  /** The parent sheet's id as set; '' when none, null until read. */
  readonly parent = signal<string | null>(null);
  /** The month (1 to 12) a fiscal year starts; null until read. */
  readonly fiscalStartMonth = signal<number | null>(null);
  /** What a late charge and rounding need: the sheet's today, the late percent in force on a
   *  claim's date (0.00 before any, or until read) and the policy date in force (the one set, else
   *  the sheet's today). */
  readonly late = computed(() => {
    const dated = this.dated();
    const values = dated?.['late-pct'];
    return {
      today: this.session.today(),
      bpOn: (date: string) => {
        const v = datedOn(values, date);
        return v === undefined || v === null ? 0 : cents(v);
      },
      policy: this.policyDate() || this.session.today(),
      roundingOn: (date: string) => {
        const v = datedOn(dated?.['rounding'], date);
        return v === undefined || v === null || v === '' ? null : v;
      },
      graceOn: (grade: string, date: string) => {
        const v = datedOn(dated?.['grace-' + grade], date);
        return v === undefined || v === null || v === '' ? 0 : Number(v);
      },
    };
  });
  /** True while the settings are being read. */
  readonly pending = signal(false);

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reads.track(this.reload(id));
    });
  }

  private url(sheet: string, path: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/${path}`;
  }

  private apply(s: SheetSettings): void {
    this.dated.set(s.dated ?? {});
    this.roles.set(s.roles);
    this.delegations.set(s.delegations ?? []);
    this.permissions.set(s.permissions ?? {});
    this.policyDate.set(s.policyDate ?? '');
    this.periodNumberingFrom.set(s.periodNumberingFrom ?? '');
    this.graceDays.set(s.graceDays ?? '');
    this.entryDate.set(s.entryDate ?? '');
    this.pot.set(s.pot ?? '');
    this.alertThreshold.set(s.alertThreshold ?? '');
    this.escalateAfter.set(s.escalateAfter ?? '');
    this.reviewSla.set(s.reviewSla ?? '');
    this.pendingSla.set(s.pendingSla ?? '');
    this.proofKinds.set(s.proofKinds ?? '');
    this.defaultGrade.set(s.defaultGrade ?? '');
    this.scoreMid.set(s.scoreMid ?? '');
    this.scoreHigh.set(s.scoreHigh ?? '');
    this.scoreLog.set(s.scoreLog ?? '');
    this.maxOpen.set(s.maxOpen ?? '');
    this.parent.set(s.parent ?? '');
    this.fiscalStartMonth.set(s.fiscalStartMonth || 1);
    this.policyVersions.set(s.policyVersions ?? []);
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.dated.set(null);
    this.roles.set([]);
    this.delegations.set([]);
    this.permissions.set(null);
    this.policyDate.set(null);
    this.periodNumberingFrom.set(null);
    this.graceDays.set(null);
    this.entryDate.set(null);
    this.pot.set(null);
    this.alertThreshold.set(null);
    this.escalateAfter.set(null);
    this.reviewSla.set(null);
    this.pendingSla.set(null);
    this.proofKinds.set(null);
    this.defaultGrade.set(null);
    this.scoreMid.set(null);
    this.scoreHigh.set(null);
    this.scoreLog.set(null);
    this.maxOpen.set(null);
    this.parent.set(null);
    this.fiscalStartMonth.set(null);
    this.policyVersions.set([]);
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

  /** Save a setting; a dated one is recorded from {@code from} (blank: the sheet's today). */
  async setSetting(key: string, value: string, from = ''): Promise<void> {
    await this.save('settings', { key, value, from, user: this.session.user() ?? '' });
  }

  async setRole(name: string, role: string): Promise<void> {
    await this.save('roles', { name, role, user: this.session.user() ?? '' });
  }

  /** Delegate the steward role to a user for an inclusive range (a blank from-date: the sheet's today). */
  async delegate(name: string, from: string, to: string): Promise<void> {
    await this.save('delegations', { name, from, to, user: this.session.user() ?? '' }, 'post');
  }

  private async save(path: string, body: object, method: 'put' | 'post' = 'put'): Promise<void> {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    // The values in force keep showing while a save runs: a refused save leaves them as they were.
    const seq = ++this.seq;
    const url = this.url(sheet, path);
    const s = await firstValueFrom(
      method === 'post' ? this.http.post<SheetSettings>(url, body) : this.http.put<SheetSettings>(url, body),
    );
    if (seq === this.seq && this.session.sheetId() === sheet) this.apply(s);
  }
}
