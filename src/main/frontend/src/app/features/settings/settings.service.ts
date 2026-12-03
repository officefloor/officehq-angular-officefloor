import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export type Role = 'clerk' | 'steward' | 'viewer' | 'restricted';
export const ROLES: readonly Role[] = ['clerk', 'steward', 'viewer', 'restricted'];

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
  /** The terms in business days: a claim's due-by is the terms-th business day after its date (weekends and holidays skipped). */
  terms: number;
  /** The late percent with two decimals: an overdue claim gains it for every full 30 days past its due-by. */
  latePct: string;
  /** The rounding policy date (yyyy-mm-dd); null when blank: the sheet's today stands in. */
  policyDate: string | null;
  /** The date period numbering runs from (yyyy-mm-dd); null when it is off. */
  periodNumberingFrom: string | null;
  /** The entry date (yyyy-mm-dd): the default date of a new claim while set; null when off (the sheet's today). */
  entryDate?: string | null;
  /** The terms (days) of each grade that has its own; a grade left out uses the sheet's terms. */
  gradeTerms: Record<string, number>;
  /** The cap with two decimals: a person's due-total is at most this; null when there is none. */
  cap: string | null;
  /** The proof threshold with two decimals; null when there is none. */
  proofThreshold: string | null;
  /** The note threshold with two decimals; null when there is none. */
  noteThreshold?: string | null;
  /** Every value recorded for each dated setting, by key (floor, late-pct, terms, terms-A/B/C, clerk-limit, cap), oldest first. */
  history: Record<string, DatedValue[]>;
  /** The from-date (yyyy-mm-dd; null: none, counts on every date) of each policy version, in the order made. */
  policyVersions?: (string | null)[];
  /** The permission entries set, by action (comma separated roles); an action left out keeps the standing rule. */
  permissions?: Record<string, string>;
  /** The grace days (whole days) before an open period closes itself; null when off. */
  graceDays?: number | null;
  /** The escalation gap (whole days) between reminders that escalates a claim; null when off. */
  escalateAfter?: number | null;
  /** The review SLA (whole days) a claim may stay in REVIEW past its review day; null when none. */
  reviewSla?: number | null;
  /** The pending SLA (whole days) a claim may stay in PENDING past its pending day; null when none. */
  pendingSla?: number | null;
  /** The most OPEN or PENDING claims a person may have at once; null when none. */
  maxOpen?: number | null;
  /** The score log switch: true while on. */
  scoreLog?: boolean;
  /** The score thresholds (whole numbers); null when unset. */
  scoreMid?: number | null;
  scoreHigh?: number | null;
  /** The proof kinds a claim above the proof threshold needs a proof of each of, in order; empty when none. */
  proofKinds?: string[];
  /** The grade a quick-added person or an import line with a blank grade takes; null when blank (A). */
  defaultGrade?: string | null;
  /** The pot (two decimals) shared out among the members of each balanced pool; null when there is none. */
  pot?: string | null;
  /** The alert threshold (two decimals), not dated; null when off. */
  alertThreshold?: string | null;
  /** The id of the sheet whose rates a grade with none in force falls back to; null when there is none. */
  parent?: string | null;
  /** The month (1 to 12) each fiscal year starts on. */
  fiscalStartMonth?: number;
  /** The delegations of the steward role, in the order made. */
  delegations?: Delegation[];
  /** The sheet's holidays (yyyy-mm-dd), earliest first. */
  holidays?: string[];
  /** The sheet's void reasons, in the order added. */
  voidReasons?: string[];
  /** The sheet's claim templates, by name. */
  templates?: ClaimTemplate[];
}

/** A claim template: a claim made from it takes its amount (two decimals) and note as they are then. */
export interface ClaimTemplate {
  name: string;
  amount: string;
  note: string;
}

/** A delegation of the steward role to a user, by a steward, for a from-date to a to-date (yyyy-mm-dd, inclusive). */
export interface Delegation {
  user: string;
  by: string;
  from: string;
  to: string;
}

/** The actions of the permission matrix. */
export type PermAction = 'open' | 'settle' | 'void' | 'reassign' | 'close' | 'reopen' | 'today';
export const PERM_ACTIONS: readonly PermAction[] = ['open', 'settle', 'void', 'reassign', 'close', 'reopen', 'today'];

/** The roles that may take an action when its permission entry is blank. */
export const STANDING_PERMS: Record<PermAction, string> = {
  open: 'clerk,steward',
  settle: 'clerk,steward',
  void: 'clerk,steward',
  reassign: 'steward',
  close: 'clerk,steward',
  reopen: 'steward',
  today: 'clerk,steward',
};

/** A dated setting's value recorded from a date (yyyy-mm-dd); null: blank from then. */
export interface DatedValue {
  from: string;
  value: string | null;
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
  /** Blank: entry date off. */
  entryDate?: string;
  /** Blank: grace days off. */
  graceDays?: string;
  /** Blank: escalation off. */
  escalateAfter?: string;
  /** Blank: no review SLA. */
  reviewSla?: string;
  /** Blank: no pending SLA. */
  pendingSla?: string;
  /** Blank: no maximum of open claims. */
  maxOpen?: string;
  /** The score log switch: on, or blank for off. */
  scoreLog?: string;
  /** Blank: score threshold unset. */
  scoreMid?: string;
  scoreHigh?: string;
  /** Comma separated proof kinds (receipt, photo); blank: none. */
  proofKinds?: string;
  /** One of the grades; blank: A. */
  defaultGrade?: string;
  /** Blank: no pot. */
  pot?: string;
  /** Blank: alert threshold off. */
  alertThreshold?: string;
  /** Blank: no parent sheet. */
  parent?: string;
  /** A whole month from 1 to 12. */
  fiscalStartMonth?: string;
  /** Terms per grade being changed; blank: the grade uses the sheet's terms. */
  gradeTerms?: Record<string, string>;
  /** Grace days per grade being changed; blank: none. */
  gradeGrace?: Record<string, string>;
  /** Clerk limit per grade being changed; blank: none (the sheet's limit applies). */
  gradeClerkLimit?: Record<string, string>;
  /** Proof threshold per grade being changed; blank: none (the sheet's threshold applies). */
  gradeProofThreshold?: Record<string, string>;
  /** Blank: no cap. */
  cap?: string;
  /** half-up or half-even; blank: none (the policy date decides). */
  rounding?: string;
  /** Blank: no proof threshold. */
  proofThreshold?: string;
  /** Blank: no note threshold. */
  noteThreshold?: string;
  /** Blank: no review threshold. */
  reviewThreshold?: string;
  /** The permission entries being changed, by action; blank: the standing rule. */
  permissions?: Record<string, string>;
  /** The from-date of each dated setting being changed, by key; left out or blank: the sheet's today. */
  from?: Record<string, string>;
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
  /** Every value recorded for each dated setting, by key; null while the sheet's settings are being read. */
  private readonly history = signal<Record<string, DatedValue[]> | null>(null);
  /** The from-date of each policy version (null: none), in the order made; empty while being read. */
  private readonly policyVersions = signal<(string | null)[]>([]);
  /** The current policy version: the number of versions made (0: none). */
  readonly policyVersion = computed(() => this.policyVersions().length);
  /** The policy date as set; null when blank (the sheet's today stands in) or while being read. */
  readonly policyDate = signal<string | null>(null);
  /** The date period numbering runs from; null when off or while being read. */
  readonly periodNumberingFrom = signal<string | null>(null);
  /** The entry date, the default date of a new claim; null when off or while being read. */
  readonly entryDate = signal<string | null>(null);
  /** The grace days as text; null when off or while being read. */
  readonly graceDays = signal<string | null>(null);
  /** The escalation gap as text; null when off or while being read. */
  readonly escalateAfter = signal<string | null>(null);
  /** The review SLA (whole days) as text; null when none or while being read. */
  readonly reviewSla = signal<string | null>(null);
  readonly pendingSla = signal<string | null>(null);
  /** The maximum of open claims per person as text; null when none or while being read. */
  readonly maxOpen = signal<string | null>(null);
  /** The score log switch: 'on' while on; null when off or while being read. */
  readonly scoreLog = signal<string | null>(null);
  /** The mid score threshold as text; null when unset or while being read. */
  readonly scoreMid = signal<string | null>(null);
  /** The high score threshold as text; null when unset or while being read. */
  readonly scoreHigh = signal<string | null>(null);
  /** The proof kinds, comma separated; null when none or while being read. */
  readonly proofKinds = signal<string | null>(null);
  /** The default grade; null when blank (A) or while being read. */
  readonly defaultGrade = signal<string | null>(null);
  /** The pot (two decimals); null when there is none or while being read. */
  readonly pot = signal<string | null>(null);
  /** The alert threshold (two decimals); null when off or while being read. */
  readonly alertThreshold = signal<string | null>(null);
  /** The parent sheet's id; null when there is none or while being read. */
  readonly parent = signal<string | null>(null);
  /** The month (1 to 12) each fiscal year starts on; 1 while being read. */
  readonly fiscalStartMonth = signal(1);
  /** The permission entries set, by action; an action left out keeps the standing rule. */
  readonly permissions = signal<Record<string, string>>({});
  /** The delegations of the steward role, in the order made. */
  readonly delegations = signal<Delegation[]>([]);
  /** The sheet's holidays (yyyy-mm-dd), earliest first. */
  readonly holidays = signal<string[]>([]);
  /** The sheet's void reasons, in the order added: while there are any, a void needs one chosen from them. */
  readonly voidReasons = signal<string[]>([]);
  /** The sheet's claim templates, by name. */
  readonly templates = signal<ClaimTemplate[]>([]);

  private readonly today = computed(() => this.session.figureToday() ?? null);

  /** The clerk limit in force on the sheet's today; null when there is none. */
  readonly clerkLimit = computed(() => this.valueOn('clerk-limit', this.today()));
  /** The floor in force on the sheet's today; null while the sheet's settings are being read. */
  readonly floor = computed(() => (this.history() === null ? null : this.floorOn(this.today())));
  /** The terms in force on the sheet's today (days); null while the sheet's settings are being read. */
  readonly terms = computed(() => {
    if (this.history() === null) return null;
    const v = this.valueOn('terms', this.today());
    return v === null || v === '' ? DEFAULT_TERMS : Number(v);
  });
  /** The late percent in force on the sheet's today; null while the sheet's settings are being read. */
  readonly latePct = computed(() => (this.history() === null ? null : this.latePctOn(this.today())));
  /** The terms of each grade that has its own in force on the sheet's today (days), by grade. */
  readonly gradeTerms = computed(() => {
    const out: Record<string, number> = {};
    for (const g of ['A', 'B', 'C']) {
      const v = this.valueOn(`terms-${g}`, this.today());
      if (v !== null && v !== '') out[g] = Number(v);
    }
    return out;
  });
  /** The grace days of each grade that has some in force on the sheet's today, by grade. */
  readonly gradeGrace = computed(() => {
    const out: Record<string, number> = {};
    for (const g of ['A', 'B', 'C']) {
      const v = this.valueOn(`grace-${g}`, this.today());
      if (v !== null && v !== '') out[g] = Number(v);
    }
    return out;
  });
  /** The cap in force on the sheet's today; null when there is none or while being read. */
  readonly cap = computed(() => this.valueOn('cap', this.today()));
  /** The proof threshold in force on the sheet's today; null when there is none or while being read. */
  readonly proofThreshold = computed(() => this.valueOn('proof-threshold', this.today()));
  /** The clerk limit of each grade that has its own in force on the sheet's today, by grade. */
  readonly gradeClerkLimit = computed(() => {
    const out: Record<string, string> = {};
    for (const g of ['A', 'B', 'C']) {
      const v = this.valueOn(`clerk-limit-${g}`, this.today());
      if (v !== null && v !== '') out[g] = v;
    }
    return out;
  });
  /** The proof threshold of each grade that has its own in force on the sheet's today, by grade. */
  readonly gradeProofThreshold = computed(() => {
    const out: Record<string, string> = {};
    for (const g of ['A', 'B', 'C']) {
      const v = this.valueOn(`proof-threshold-${g}`, this.today());
      if (v !== null && v !== '') out[g] = v;
    }
    return out;
  });
  /** The note threshold in force on the sheet's today; null when there is none or while being read. */
  readonly noteThreshold = computed(() => this.valueOn('note-threshold', this.today()));
  /** The review threshold in force on the sheet's today; null when there is none or while being read. */
  readonly reviewThreshold = computed(() => this.valueOn('review-threshold', this.today()));

  /** The rounding mode in force on the sheet's today; null when there is none or while being read. */
  readonly rounding = computed(() => this.roundingOn(this.today()));

  /** The rounding mode (half-up, half-even) in force on a date; null when none. */
  roundingOn(date: string | null): string | null {
    const v = this.valueOn('rounding', date);
    return v === null || v === '' ? null : v;
  }

  /** The floor in force on a date: the latest recorded on or before it, else the sheet's starting value. */
  floorOn(date: string | null): string {
    return this.valueOn('floor', date) || DEFAULT_FLOOR;
  }

  /** The late percent in force on a date: the latest recorded on or before it, else the sheet's starting value. */
  latePctOn(date: string | null): string {
    return this.valueOn('late-pct', date) || DEFAULT_LATE_PCT;
  }

  /** The grace days of a grade in force on a date; 0 when none. */
  graceOn(grade: string | undefined, date: string): number {
    if (grade === undefined) return 0;
    const v = this.valueOn(`grace-${grade}`, date);
    return v === null || v === '' ? 0 : Number(v);
  }

  /** The policy version in force on a date: the number of versions whose from-date is on or before it (one
   *  with no from-date counts always). */
  policyVersionOn(date: string): number {
    return this.policyVersions().filter((from) => from === null || from <= date).length;
  }

  /** The cap in force on a date; null when there is none. */
  capOn(date: string): string | null {
    return this.valueOn('cap', date);
  }

  /** A dated setting's value recorded latest on or before the date; null when none (or blank). */
  private valueOn(key: string, date: string | null): string | null {
    const values = this.history()?.[key] ?? [];
    let found: string | null = null;
    if (date === null) return null;
    for (const v of values) {
      if (v.from <= date) found = v.value;
    }
    return found;
  }

  constructor() {
    effect(() => {
      this.session.loads();
      untracked(() => void this.session.track(this.reload()));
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
    this.history.set(s ? (s.history ?? {}) : null);
    this.policyDate.set(s?.policyDate ?? null);
    this.policyVersions.set(s?.policyVersions ?? []);
    this.periodNumberingFrom.set(s?.periodNumberingFrom ?? null);
    this.entryDate.set(s?.entryDate ?? null);
    this.graceDays.set(s?.graceDays === null || s?.graceDays === undefined ? null : String(s.graceDays));
    this.escalateAfter.set(s?.escalateAfter === null || s?.escalateAfter === undefined ? null : String(s.escalateAfter));
    this.reviewSla.set(s?.reviewSla === null || s?.reviewSla === undefined ? null : String(s.reviewSla));
    this.pendingSla.set(s?.pendingSla === null || s?.pendingSla === undefined ? null : String(s.pendingSla));
    this.maxOpen.set(s?.maxOpen === null || s?.maxOpen === undefined ? null : String(s.maxOpen));
    this.scoreLog.set(s?.scoreLog ? 'on' : null);
    this.scoreMid.set(s?.scoreMid === null || s?.scoreMid === undefined ? null : String(s.scoreMid));
    this.scoreHigh.set(s?.scoreHigh === null || s?.scoreHigh === undefined ? null : String(s.scoreHigh));
    this.proofKinds.set(s?.proofKinds && s.proofKinds.length > 0 ? s.proofKinds.join(',') : null);
    this.defaultGrade.set(s?.defaultGrade ?? null);
    this.pot.set(s?.pot ?? null);
    this.alertThreshold.set(s?.alertThreshold ?? null);
    this.parent.set(s?.parent ?? null);
    this.fiscalStartMonth.set(s?.fiscalStartMonth ?? 1);
    this.permissions.set(s?.permissions ?? {});
    this.delegations.set(s?.delegations ?? []);
    this.holidays.set(s?.holidays ?? []);
    this.voidReasons.set(s?.voidReasons ?? []);
    this.templates.set(s?.templates ?? []);
  }

  /** Assign a role to a user name. Rejects when the store refuses it. */
  async setRole(name: string, role: string): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(this.http.post<SheetSettings>(`${this.base(sheetId)}/roles`, { user, name, role }));
    if (this.session.sheet()?.id === sheetId) this.apply(res);
  }

  /** Add a holiday (yyyy-mm-dd; blank: the sheet's today). Rejects when the store refuses it. */
  async addHoliday(date: string): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(this.http.post<SheetSettings>(`${this.base(sheetId)}/holidays`, { user, date }));
    if (this.session.sheet()?.id === sheetId) this.apply(res);
  }

  /** Add a void reason. Rejects when the store refuses it (blank, or already on the list). */
  async addVoidReason(reason: string): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(this.http.post<SheetSettings>(`${this.base(sheetId)}/void-reasons`, { user, reason }));
    if (this.session.sheet()?.id === sheetId) this.apply(res);
  }

  /** Save a claim template (a name saved again replaces it). Rejects when the store refuses it. */
  async saveTemplate(name: string, amount: string, note: string): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<SheetSettings>(`${this.base(sheetId)}/templates`, { user, name, amount, note }),
    );
    if (this.session.sheet()?.id === sheetId) this.apply(res);
  }

  /** Delegate the steward role to a user for a from-date to a to-date (blank: the defaults). Rejects when the store refuses it. */
  async delegate(name: string, from: string, to: string): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<SheetSettings>(`${this.base(sheetId)}/delegations`, { user, name, from, to }),
    );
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
