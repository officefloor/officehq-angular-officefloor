import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface RoleEntry {
  user: string;
  role: string;
}

/** A delegation of the steward role: the user, the inclusive range (yyyy-mm-dd) and the steward who delegated. */
export interface Delegation {
  id: number;
  user: string;
  from: string;
  to: string;
  by: string;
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
  /** yyyy-mm-dd: while set, the default date of a new claim in place of the sheet's today; blank for off. */
  entryDate?: string;
  /** Two decimals: the pot shared out among a balanced pool's members; blank for none. */
  pot?: string;
  /** Two decimals: a person whose due-total crosses above it writes an ALERT; blank for off. */
  alertThreshold?: string;
  /** The parent sheet id whose rates this sheet falls back on; blank for none. */
  parent?: string;
  /** The month (1 to 12) a fiscal year starts in; 1 unless set. */
  fiscalStartMonth?: number;
  /** yyyy-mm-dd: from this date claims opened are numbered within their period; blank for off. */
  periodNumberingFrom: string;
  /** Whole days after an open period's to-date before a change of today closes it; blank for off. */
  graceDays?: string;
  /** Whole days between reminders after which a reminder escalates its claim; blank for off. */
  escalateAfter?: string;
  /** Whole number: the score at or above which a person is in the MID band; blank for no bands. */
  scoreMid?: string;
  /** Whole number: the score at or above which a person is in the HIGH band; blank for no bands. */
  scoreHigh?: string;
  /** 'on' while each person's score is logged when today changes; blank for off. */
  scoreLog?: string;
  /** Whole number: the most OPEN or PENDING claims a person may have; blank for none. */
  maxOpen?: string;
  /** Whole days a claim may stay in REVIEW before it is late; blank for none. */
  reviewSla?: string;
  /** Whole days a claim may stay PENDING before it is late; blank for none. */
  pendingSla?: string;
  /** The kinds of proof (comma separated, of receipt and photo) a claim above the proof threshold needs one of each of; blank for none. */
  proofKinds?: string;
  /** The grade a new person gets from the quick-add or a blank import grade, as set; blank for A. */
  defaultGrade?: string;
  /** Each grade's own terms in whole days, by grade; blank for a grade that uses the sheet's terms. */
  gradeTerms?: Record<string, string>;
  /** Two decimals: the most a person's due-total may be; null for none. */
  cap?: string | null;
  /** Every value recorded for each dated key, oldest from-date first. */
  history?: Record<string, DatedValue[]>;
  /** Each action's permitted roles as set, by key perm-<action>; blank for the standing rule. */
  perms?: Record<string, string>;
  /** Every delegation of the steward role on the sheet, oldest first. */
  delegations?: Delegation[];
  /** Each policy version's from-date, version 1 first; null for one with no from-date (it counts always). */
  policyFroms?: (string | null)[];
  /** Each policy version, oldest first. */
  policyVersions?: PolicyVersion[];
}

/** A policy version: the policy setting it changed, its value, and its from-date (null: counts on every date). */
export interface PolicyVersion {
  version: number;
  key: string;
  value: string | null;
  from: string | null;
}

/** A dated setting's value from its from-date (yyyy-mm-dd); null or blank for none / the default. */
export interface DatedValue {
  from: string;
  value: string | null;
}

/** The keys whose values are dated: each is recorded from a from-date. */
export const DATED_KEYS = ['floor', 'late-pct', 'terms', 'terms-A', 'terms-B', 'terms-C', 'clerk-limit', 'cap', 'proof-threshold', 'note-threshold', 'grace-A', 'grace-B', 'grace-C', 'proof-threshold-A', 'proof-threshold-B', 'proof-threshold-C', 'rounding', 'review-threshold', 'clerk-limit-A', 'clerk-limit-B', 'clerk-limit-C'] as const;

/** The rounding modes a sheet may set (blank for none: the policy date decides). */
export const ROUNDING_MODES = ['half-up', 'half-even'] as const;

/** The grades that may have terms of their own. */
export const GRADES = ['A', 'B', 'C'] as const;

/**
 * The roles a user name may have: clerk is the default for any name; a viewer sees everything and
 * changes nothing; a restricted user lists only the people of their own crews and themselves.
 */
export const ROLES = ['clerk', 'steward', 'viewer', 'restricted'] as const;

/** The actions the permission matrix sets the roles of (setting perm-<action>; not dated). */
export const PERM_ACTIONS = ['open', 'settle', 'void', 'reassign', 'close', 'reopen', 'today'] as const;

/** The roles an action is open to when its permission entry is blank. */
export const DEFAULT_PERMS: Record<string, string> = {
  open: 'clerk,steward', settle: 'clerk,steward', void: 'clerk,steward', close: 'clerk,steward',
  reassign: 'steward', reopen: 'steward', today: 'clerk,steward',
};

/** A comma separated list of roles, each clerk or steward. */
export const PERM_ROLES = /^\s*(clerk|steward)\s*(,\s*(clerk|steward)\s*)*$/i;

/** A clerk limit of 0.00 or more with at most two decimals. */
export const LIMIT = /^\d{1,9}(\.\d{1,2})?$/;

/** The floor a sheet starts with. */
export const DEFAULT_FLOOR = '1.00';

/** The terms a sheet starts with: a claim is due on the this-many-th business day after its date. */
export const DEFAULT_TERMS = '14';

/** The late percent a sheet starts with. */
export const DEFAULT_LATE_PCT = '0.00';

/** Terms of 0 or more whole days. */
export const DAYS = /^\d{1,4}$/;
/** A whole number, possibly negative (a score threshold). */
export const WHOLE = /^-?\d{1,9}$/;

/** The settings a save may change, by key. */
export interface SettingsChange {
  clerkLimit?: string | null;
  floor?: string | null;
  terms?: string | null;
  latePct?: string | null;
  policyDate?: string | null;
  /** yyyy-mm-dd; null or blank for off. */
  entryDate?: string | null;
  /** Two decimals; null or blank for none. */
  pot?: string | null;
  /** Two decimals; null or blank for off. */
  alertThreshold?: string | null;
  /** A sheet id; null or blank for none. */
  parent?: string | null;
  /** 1 to 12; null or blank for 1. */
  fiscalStartMonth?: string | null;
  periodNumberingFrom?: string | null;
  /** Whole days; null or blank for off. */
  graceDays?: string | null;
  /** Whole days; null or blank for off. */
  escalateAfter?: string | null;
  /** Whole number; null or blank for no bands. */
  scoreMid?: string | null;
  /** Whole number; null or blank for no bands. */
  scoreHigh?: string | null;
  /** 'on'; null or blank for off. */
  scoreLog?: string | null;
  /** Whole number; null or blank for none. */
  maxOpen?: string | null;
  /** Whole days; null or blank for none. */
  reviewSla?: string | null;
  /** Whole days; null or blank for none. */
  pendingSla?: string | null;
  proofKinds?: string | null;
  /** One of the grades; null or blank for A. */
  defaultGrade?: string | null;
  cap?: string | null;
  /** Two decimals: above it a claim needs a proof to be settled or approved; null or blank for none. */
  proofThreshold?: string | null;
  /** Two decimals: above it a claim needs a note to be opened; null or blank for none. */
  noteThreshold?: string | null;
  /** Two decimals: an opened claim due above it goes to REVIEW; null or blank for none. */
  reviewThreshold?: string | null;
  /** half-up or half-even; null or blank for none. */
  rounding?: string | null;
  /** Each action's permitted roles to save, by key perm-<action>; blank for the standing rule. */
  perms?: Record<string, string>;
  /** Each grade's own terms to save, by grade; null or blank for the sheet's terms. */
  gradeTerms?: Record<string, string | null>;
  /** Each grade's grace days to save, by grade; null or blank for none. */
  gradeGrace?: Record<string, string | null>;
  /** Each grade's proof threshold to save, by grade (two decimals); null or blank for none (the sheet's applies). */
  gradeProof?: Record<string, string | null>;
  /** Each grade's clerk limit to save, by grade (two decimals); null or blank for none (the sheet's applies). */
  gradeClerkLimit?: Record<string, string | null>;
  /** By dated key, the from-date its value is recorded from; absent or blank for the sheet's today. */
  froms?: Record<string, string>;
}

/** Two decimals as hundredths. */
function hundredthsOf(value: string): bigint {
  const [whole, frac = ''] = value.split('.');
  return BigInt(whole || '0') * 100n + BigInt((frac + '00').slice(0, 2));
}

/** A policy date: yyyy-mm-dd. */
export const DATE = /^\d{4}-\d{2}-\d{2}$/;

/** The active sheet's settings (its clerk limit) and the roles set on it, as the store holds them. */
@Injectable({ providedIn: 'root' })
export class SettingsStore {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);

  /** Every value recorded for each dated key, oldest from-date first. */
  readonly history = signal<Record<string, DatedValue[]>>({});

  /** The value of a dated key in force on the date: the latest from-date on or before it; undefined for none. */
  valueOn(key: string, date: string | null): string | null | undefined {
    if (date === null) return undefined;
    let found: string | null | undefined;
    for (const v of this.history()[key] ?? []) if (v.from <= date) found = v.value;
    return found;
  }

  private onToday(key: string): string | null | undefined {
    return this.valueOn(key, this.session.today());
  }

  /** Each policy version's from-date, version 1 first; null for one with no from-date (it counts always). */
  readonly policyFroms = signal<(string | null)[]>([]);
  /** Each policy version, oldest first. */
  readonly policyVersions = signal<PolicyVersion[]>([]);
  /** The current policy version: how many policy versions there are (0 for none). */
  readonly policyVersion = computed(() => this.policyFroms().length);
  /** The policy version in force on the date: how many versions have a from-date on or before it (or none). */
  policyVersionOn(date: string): number {
    return this.policyFroms().filter((from) => from === null || from <= date).length;
  }

  /** The clerk limit in force on the sheet's today; null for no limit. */
  readonly clerkLimit = computed(() => this.onToday('clerk-limit') || null);
  /** The floor in force on the sheet's today. */
  readonly floor = computed(() => this.onToday('floor') || DEFAULT_FLOOR);
  /** The floor in force on the date, in cents (1.00 before any from-date). */
  floorCentsOn(date: string): bigint {
    return hundredthsOf(this.valueOn('floor', date) || DEFAULT_FLOOR);
  }
  /** The terms in force on the sheet's today, in whole days. */
  readonly terms = computed(() => this.onToday('terms') || DEFAULT_TERMS);
  /** The late percent in force on the sheet's today, two decimals. */
  readonly latePct = computed(() => this.onToday('late-pct') || DEFAULT_LATE_PCT);
  /** The late percent in force on the date, in hundredths of a percent (0.00 before any from-date). */
  lateHundredthsOn(date: string): bigint {
    return hundredthsOf(this.valueOn('late-pct', date) || DEFAULT_LATE_PCT);
  }
  /** The policy date as set (yyyy-mm-dd); blank for the sheet's today. */
  readonly policyDate = signal<string>('');
  /** The entry date as set (yyyy-mm-dd): the default date of a new claim; blank for off (the sheet's today). */
  readonly entryDate = signal<string>('');
  /** The pot as set (two decimals): shared out among a balanced pool's members; blank for none. */
  readonly pot = signal<string>('');
  /** The alert threshold as set (two decimals); blank for off. */
  readonly alertThreshold = signal<string>('');
  /** The parent sheet id as set: a grade with no rate in force falls back on its rates; blank for none. */
  readonly parent = signal<string>('');
  /** The month (1 to 12) the sheet's fiscal year starts in; 1 unless set. */
  readonly fiscalStartMonth = signal<number>(1);
  /** The period numbering date as set (yyyy-mm-dd); blank for off. */
  readonly periodNumberingFrom = signal<string>('');
  /** The grace days as set (whole days); blank for off. */
  readonly graceDays = signal<string>('');
  /** The escalation gap as set (whole days); blank for off. */
  readonly escalateAfter = signal<string>('');
  /** The mid score threshold as set (a whole number); blank for no bands. */
  readonly scoreMid = signal<string>('');
  /** The high score threshold as set (a whole number); blank for no bands. */
  readonly scoreHigh = signal<string>('');
  /** The score log as set: 'on', or blank for off. */
  readonly scoreLog = signal<string>('');
  /** The maximum of open claims per person as set (a whole number); blank for none. */
  readonly maxOpen = signal<string>('');
  /** The review SLA as set (whole days); blank for none. */
  readonly reviewSla = signal<string>('');
  /** The pending SLA as set (whole days); blank for none. */
  readonly pendingSla = signal<string>('');
  readonly proofKinds = signal<string>('');
  /** The default grade as set (one of the grades); blank for A. */
  readonly defaultGrade = signal<string>('');
  /** Each grade's own terms in force on the sheet's today, by grade; blank for a grade that uses the sheet's terms. */
  readonly gradeTerms = computed(() => {
    const out: Record<string, string> = {};
    for (const g of GRADES) out[g] = this.onToday(`terms-${g}`) ?? '';
    return out;
  });
  /** Each grade's grace days in force on the sheet's today, by grade; blank for none. */
  readonly gradeGrace = computed(() => {
    const out: Record<string, string> = {};
    for (const g of GRADES) out[g] = this.onToday(`grace-${g}`) ?? '';
    return out;
  });
  /** Each grade's proof threshold in force on the sheet's today, by grade; blank for none (the sheet's applies). */
  readonly gradeProof = computed(() => {
    const out: Record<string, string> = {};
    for (const g of GRADES) out[g] = this.onToday(`proof-threshold-${g}`) ?? '';
    return out;
  });
  /** Each grade's clerk limit in force on the sheet's today, by grade; blank for none (the sheet's applies). */
  readonly gradeClerkLimit = computed(() => {
    const out: Record<string, string> = {};
    for (const g of GRADES) out[g] = this.onToday(`clerk-limit-${g}`) ?? '';
    return out;
  });
  /** The grace days of the grade in force on the date (0 when it has none then). */
  graceDaysOn(grade: string, date: string): number {
    const v = this.valueOn(`grace-${grade}`, date);
    return v ? Number(v) : 0;
  }
  /** The cap in force on the sheet's today (two decimals); null for none. */
  readonly cap = computed(() => this.onToday('cap') || null);
  /** The cap in force on the date, in cents; null for none. */
  capCentsOn(date: string): bigint | null {
    const cap = this.valueOn('cap', date);
    return cap ? hundredthsOf(cap) : null;
  }
  /** The cap in cents; null for none. */
  readonly capCents = computed(() => {
    const cap = this.cap();
    return cap === null ? null : hundredthsOf(cap);
  });
  /** The proof threshold in force on the sheet's today (two decimals); null for none. */
  readonly proofThreshold = computed(() => this.onToday('proof-threshold') || null);
  /** The note threshold in force on the sheet's today (two decimals); null for none. */
  readonly noteThreshold = computed(() => this.onToday('note-threshold') || null);
  /** The review threshold in force on the sheet's today (two decimals); null for none. */
  readonly reviewThreshold = computed(() => this.onToday('review-threshold') || null);
  /** The rounding mode in force on the sheet's today; blank for none. */
  readonly rounding = computed(() => this.onToday('rounding') || '');
  /** The rounding mode in force on the date; blank for none (the policy date decides). */
  roundingOn(date: string): string {
    return this.valueOn('rounding', date) || '';
  }
  /** Each action's permitted roles as set, by key perm-<action>; blank for the standing rule. */
  readonly perms = signal<Record<string, string>>({});
  readonly roles = signal<RoleEntry[]>([]);
  /** Whether the roles of the active sheet have been read from the store. */
  readonly rolesLoaded = signal(false);
  /** Every delegation of the steward role on the sheet, oldest first. */
  readonly delegations = signal<Delegation[]>([]);
  private loads = 0;

  /** Re-reads a sheet's settings from the store. */
  async load(sheetId: string): Promise<void> {
    const load = ++this.loads;
    this.history.set({});
    this.policyFroms.set([]);
    this.policyVersions.set([]);
    this.policyDate.set('');
    this.entryDate.set('');
    this.pot.set('');
    this.alertThreshold.set('');
    this.parent.set('');
    this.fiscalStartMonth.set(1);
    this.periodNumberingFrom.set('');
    this.graceDays.set('');
    this.escalateAfter.set('');
    this.scoreMid.set('');
    this.scoreHigh.set('');
    this.scoreLog.set('');
    this.maxOpen.set('');
    this.reviewSla.set('');
    this.pendingSla.set('');
    this.proofKinds.set('');
    this.defaultGrade.set('');
    this.roles.set([]);
    this.rolesLoaded.set(false);
    this.delegations.set([]);
    this.perms.set({});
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

  /** Delegates the steward role to a user for the inclusive range; a blank from-date is the sheet's today. */
  async delegate(name: string, from: string, to: string): Promise<void> {
    const { sheetId, user } = this.context();
    const list = await this.send(
      this.http.post<Delegation[]>(`/api/sheets/${encodeURIComponent(sheetId)}/delegations`, {
        user,
        delegate: name,
        from,
        to,
      }),
    );
    if (this.session.sheetId() === sheetId) this.delegations.set(list);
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
    if ('entryDate' in change) keys.push('entry-date');
    if ('pot' in change) keys.push('pot');
    if ('alertThreshold' in change) keys.push('alert-threshold');
    if ('parent' in change) keys.push('parent');
    if ('fiscalStartMonth' in change) keys.push('fiscal-start-month');
    if ('periodNumberingFrom' in change) keys.push('period-numbering-from');
    if ('graceDays' in change) keys.push('grace-days');
    if ('escalateAfter' in change) keys.push('escalate-after');
    if ('scoreMid' in change) keys.push('score-mid');
    if ('scoreHigh' in change) keys.push('score-high');
    if ('scoreLog' in change) keys.push('score-log');
    if ('maxOpen' in change) keys.push('max-open');
    if ('reviewSla' in change) keys.push('review-sla');
    if ('pendingSla' in change) keys.push('pending-sla');
    if ('proofKinds' in change) keys.push('proof-kinds');
    if ('defaultGrade' in change) keys.push('default-grade');
    if ('cap' in change) keys.push('cap');
    if ('proofThreshold' in change) keys.push('proof-threshold');
    if ('noteThreshold' in change) keys.push('note-threshold');
    if ('reviewThreshold' in change) keys.push('review-threshold');
    if ('rounding' in change) keys.push('rounding');
    const gradeTerms: Record<string, string | null> = {};
    for (const [grade, days] of Object.entries(change.gradeTerms ?? {})) {
      keys.push(`terms-${grade}`);
      gradeTerms[grade] = days ?? null;
    }
    const gradeGrace: Record<string, string | null> = {};
    for (const [grade, days] of Object.entries(change.gradeGrace ?? {})) {
      keys.push(`grace-${grade}`);
      gradeGrace[grade] = days ?? null;
    }
    const gradeProof: Record<string, string | null> = {};
    for (const [grade, amount] of Object.entries(change.gradeProof ?? {})) {
      keys.push(`proof-threshold-${grade}`);
      gradeProof[grade] = amount ?? null;
    }
    const gradeClerkLimit: Record<string, string | null> = {};
    for (const [grade, amount] of Object.entries(change.gradeClerkLimit ?? {})) {
      keys.push(`clerk-limit-${grade}`);
      gradeClerkLimit[grade] = amount ?? null;
    }
    for (const key of Object.keys(change.perms ?? {})) keys.push(key);
    const s = await this.send(
      this.http.put<SettingsResponse>(`/api/sheets/${encodeURIComponent(sheetId)}/settings`, {
        user,
        clerkLimit: change.clerkLimit ?? null,
        floor: change.floor ?? null,
        terms: change.terms ?? null,
        latePct: change.latePct ?? null,
        policyDate: change.policyDate ?? null,
        entryDate: change.entryDate ?? null,
        pot: change.pot ?? null,
        alertThreshold: change.alertThreshold ?? null,
        parent: change.parent ?? null,
        fiscalStartMonth: change.fiscalStartMonth ?? null,
        periodNumberingFrom: change.periodNumberingFrom ?? null,
        graceDays: change.graceDays ?? null,
        escalateAfter: change.escalateAfter ?? null,
        scoreMid: change.scoreMid ?? null,
        scoreHigh: change.scoreHigh ?? null,
        scoreLog: change.scoreLog ?? null,
        maxOpen: change.maxOpen ?? null,
        reviewSla: change.reviewSla ?? null,
        pendingSla: change.pendingSla ?? null,
        proofKinds: change.proofKinds ?? null,
        defaultGrade: change.defaultGrade ?? null,
        cap: change.cap ?? null,
        proofThreshold: change.proofThreshold ?? null,
        noteThreshold: change.noteThreshold ?? null,
        reviewThreshold: change.reviewThreshold ?? null,
        rounding: change.rounding ?? null,
        gradeTerms,
        gradeGrace,
        gradeProof,
        gradeClerkLimit,
        keys,
        froms: change.froms ?? {},
        perms: change.perms ?? {},
      }),
    );
    if (this.session.sheetId() === sheetId) this.apply(s);
  }

  private apply(s: SettingsResponse): void {
    this.history.set(s.history ?? {});
    this.policyFroms.set(s.policyFroms ?? []);
    this.policyVersions.set(s.policyVersions ?? []);
    this.policyDate.set(s.policyDate ?? '');
    this.entryDate.set(s.entryDate ?? '');
    this.pot.set(s.pot ?? '');
    this.alertThreshold.set(s.alertThreshold ?? '');
    this.parent.set(s.parent ?? '');
    this.fiscalStartMonth.set(s.fiscalStartMonth ?? 1);
    this.periodNumberingFrom.set(s.periodNumberingFrom ?? '');
    this.graceDays.set(s.graceDays ?? '');
    this.escalateAfter.set(s.escalateAfter ?? '');
    this.scoreMid.set(s.scoreMid ?? '');
    this.scoreHigh.set(s.scoreHigh ?? '');
    this.scoreLog.set(s.scoreLog ?? '');
    this.maxOpen.set(s.maxOpen ?? '');
    this.reviewSla.set(s.reviewSla ?? '');
    this.pendingSla.set(s.pendingSla ?? '');
    this.proofKinds.set(s.proofKinds ?? '');
    this.defaultGrade.set(s.defaultGrade ?? '');
    this.roles.set(s.roles);
    this.rolesLoaded.set(true);
    this.delegations.set(s.delegations ?? []);
    this.perms.set(s.perms ?? {});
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
