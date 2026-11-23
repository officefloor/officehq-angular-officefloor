import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { toCents } from './claims.service';

export interface Settings {
  /** The most a clerk may settle (two decimals); '' for no limit. */
  clerkLimit: string;
  /** The least a claim's live due can be (two decimals). */
  floor: string;
  /** The days after its date by which a claim is due (whole days). */
  terms: string;
  /** The percent of an overdue claim's figure charged for every full 30 days overdue (two decimals). */
  latePct: string;
  /** The date from which claims round half to even (before it half up), yyyy-mm-dd; '' for the sheet's today. */
  policyDate: string;
  /** The date from which (the sheet's today on or after it) an opened claim is numbered within its period, yyyy-mm-dd; '' for off. */
  periodNumberingFrom: string;
  /** The default date of a new claim while set (in place of the sheet's today), yyyy-mm-dd; '' for off. */
  entryDate: string;
  /** Each grade's own terms (whole days), by grade; '' when the grade uses the sheet's terms. */
  gradeTerms: Record<string, string>;
  /** Each grade's grace days in force (whole days after a claim's due-by before it is overdue), by grade; '' for none. */
  gradeGrace: Record<string, string>;
  /** Each grade's own proof threshold in force (two decimals), by grade; '' for none (the sheet's threshold applies). */
  gradeProof: Record<string, string>;
  /** Each grade's own clerk limit in force ('' for none: the sheet's limit applies). */
  gradeClerk: Record<string, string>;
  /** The most a person's due-total can be (two decimals); '' for no cap. */
  cap: string;
  /** The due above which a claim needs a proof to be settled or approved (two decimals); '' for none. */
  proofThreshold: string;
  /** The due above which a claim cannot be opened with an empty note (two decimals); '' for none. */
  noteThreshold: string;
  /** The due above which a claim goes to REVIEW when opened, instead of OPEN (two decimals); '' for none. */
  reviewThreshold: string;
  /** The whole days after a period's to-date before a change of today closes it; '' for off. */
  graceDays: string;
  escalateAfter: string;
  /** The whole days a REVIEW claim may wait from its review day before it is review-late; '' for none. */
  reviewSla: string;
  /** The whole days a PENDING claim may wait from its pending day before it is pending-late; '' for none. */
  pendingSla?: string;
  /** The score at or above which a person is in the MID band (whole number); '' for none. */
  scoreMid: string;
  /** The score at or above which a person is in the HIGH band (whole number); '' for none. */
  scoreHigh: string;
  /** The score log switch: "on", or "" for off. */
  scoreLog: string;
  maxOpen: string;
  /** The proof kinds a claim above the proof threshold needs one of each of (comma separated); '' for none. */
  proofKinds: string;
  /** The grade a new person takes from quick-add or an import line with a blank grade; '' for blank (A). */
  defaultGrade: string;
  /** The pot shared out among a balanced pool's members (two decimals); '' for none. */
  pot: string;
  /** The due-total above which a person is alerted (two decimals); '' for off. */
  alertThreshold: string;
  /** The parent sheet's id, whose rates fill the dates this sheet has none for; '' for none. */
  parent: string;
  /** The month (1 to 12) the sheet's fiscal year starts in; 1 unless set. */
  fiscalStartMonth: string;
  /** The rounding mode in force on the sheet's today: 'half-up' or 'half-even'; '' for none (the policy date decides). */
  rounding: string;
  /** The roles permitted each action (comma separated), by action; '' for the standing rule. */
  perms: Record<string, string>;
  /** Every dated setting's recorded values, by key, oldest from-date first (a value '' is blank). */
  history: Record<string, DatedValue[]>;
  /** The from-date (yyyy-mm-dd) of each policy version, in version order; '' for none (it counts on every date). */
  policyVersions?: string[];
}

/** A dated setting's value from a from-date (yyyy-mm-dd). */
export interface DatedValue {
  from: string;
  value: string;
}

/** The value in force on a date: the one with the latest from-date on or before it; '' when none (or blank). */
export function valueOn(history: readonly DatedValue[] | undefined, date: string): string {
  let found = '';
  for (const v of history ?? []) {
    if (v.from <= date) found = v.value;
  }
  return found;
}

/** The actions whose permitted roles are set (setting perm-<action>, undated). */
export const PERM_ACTIONS = ['open', 'settle', 'void', 'reassign', 'close', 'reopen', 'today'] as const;

/** The standing rule for an action whose permission entry is blank. */
export const PERM_DEFAULTS: Record<string, string> = {
  open: 'clerk and steward', settle: 'clerk and steward', void: 'clerk and steward',
  reassign: 'steward', close: 'clerk and steward', reopen: 'steward',
  today: 'anyone but a viewer',
};

/** A permission entry: roles (clerk, steward) separated by commas, or blank. */
export const PERM_PATTERN = /^\s*((clerk|steward)\s*(,\s*(clerk|steward)\s*)*)?$/i;

/** The grades that may have terms of their own. */
export const TERM_GRADES = ['A', 'B', 'C'] as const;

/** The floor a sheet starts with. */
export const DEFAULT_FLOOR = '1.00';

/** The terms a sheet starts with (days). */
export const DEFAULT_TERMS = '14';

/** The late percent a sheet starts with. */
export const DEFAULT_LATE_PCT = '0.00';

/** A date: yyyy-mm-dd. */
export const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

/** Terms: a whole number of days. */
export const TERMS_PATTERN = /^\d{1,4}$/;

export type RoleName = 'clerk' | 'steward' | 'viewer' | 'restricted';

export interface RoleAssignment {
  /** The user name the role is assigned to. */
  name: string;
  role: RoleName;
}

/** A delegation of the steward role to a user for an inclusive range of the sheet's today. */
export interface Delegation {
  /** The steward who delegated. */
  delegator: string;
  /** The user name the steward role is delegated to. */
  user: string;
  /** yyyy-mm-dd */
  from: string;
  /** yyyy-mm-dd */
  to: string;
}

/** A limit: 0.00 or more with at most two decimals. */
export const LIMIT_PATTERN = /^(\d{1,12}(\.\d{0,2})?|\.\d{1,2})$/;

/** The active sheet's settings and the roles assigned on it, read from and written to the store. */
@Injectable({ providedIn: 'root' })
export class SettingsService {
  private readonly http = inject(HttpClient);
  private loadSeq = 0;
  /** Bumped by each save, so a reload begun before it does not put back the settings it replaced. */
  private saveSeq = 0;

  readonly settings = signal<Settings | null>(null);
  /** The roles assigned on the loaded sheet, by user name; any other name is a clerk. */
  /** The floor in force on the loaded sheet. */
  readonly floor = computed(() => this.settings()?.floor ?? DEFAULT_FLOOR);
  readonly roles = signal<RoleAssignment[]>([]);
  /** The delegations of the steward role made on the loaded sheet, in the order made. */
  readonly delegations = signal<Delegation[]>([]);
  /** The holidays (yyyy-mm-dd) on the loaded sheet, by date. */
  readonly holidays = signal<string[]>([]);
  /** The void reasons on the loaded sheet, in the order added: while any, a claim is voided only with one of them. */
  readonly voidReasons = signal<string[]>([]);
  /** The terms (days) in force on the loaded sheet. */
  readonly terms = computed(() => Number(this.settings()?.terms ?? DEFAULT_TERMS));

  /** The late percent in force on the loaded sheet. */
  readonly latePct = computed(() => this.settings()?.latePct ?? DEFAULT_LATE_PCT);

  /** The floor in force on a date, in whole cents (the sheet's starting floor before any from-date). */
  readonly floorCentsOn = computed(() => {
    const history = this.settings()?.history?.['floor'];
    return (date: string) => toCents(valueOn(history, date) || DEFAULT_FLOOR);
  });

  /** The late percent in force on a date (the sheet's starting late percent before any from-date). */
  readonly latePctOn = computed(() => {
    const history = this.settings()?.history?.['late-pct'];
    return (date: string) => valueOn(history, date) || DEFAULT_LATE_PCT;
  });

  /** The grace days of a grade in force on a date (0: blank or none recorded then). */
  readonly graceOn = computed(() => {
    const history = this.settings()?.history ?? {};
    return (grade: string, date: string) => Number(valueOn(history['grace-' + grade], date) || 0);
  });

  /** The rounding mode in force on a date: 'half-up' or 'half-even'; '' for none (the policy date decides). */
  readonly roundingOn = computed(() => {
    const history = this.settings()?.history?.['rounding'];
    return (date: string) => valueOn(history, date);
  });

  /** The policy date as set on the loaded sheet ('' when blank: the sheet's today is the policy date). */
  readonly policyDate = computed(() => this.settings()?.policyDate ?? '');

  /** The pot on the loaded sheet ('' when blank: none). */
  readonly pot = computed(() => this.settings()?.pot ?? '');

  /** The month (1 to 12) the loaded sheet's fiscal year starts in; 1 unless set. */
  readonly fiscalStartMonth = computed(() => Number(this.settings()?.fiscalStartMonth || 1));

  /** The cap in force on the loaded sheet ('' when blank: no cap). */
  readonly cap = computed(() => this.settings()?.cap ?? '');

  /** The cap in force on a date, in whole cents (null: no cap, or no date). */
  readonly capCentsOn = computed(() => {
    const history = this.settings()?.history?.['cap'];
    return (date: string | null) => {
      const cap = date ? valueOn(history, date) : '';
      return cap ? toCents(cap) : null;
    };
  });

  /** The current policy version: how many policy versions have been made on the loaded sheet. */
  readonly policyVersion = computed(() => this.settings()?.policyVersions?.length ?? 0);

  /** The policy version in force on a date: the versions whose from-date is on or before it (or have none). */
  readonly policyVersionOn = computed(() => {
    const versions = this.settings()?.policyVersions ?? [];
    return (date: string) => versions.filter((from) => !from || from <= date).length;
  });

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  /** Re-read the sheet's settings and roles from the store. Only the latest load wins. */
  async reload(sheetId: string): Promise<void> {
    const seq = ++this.loadSeq;
    const saves = this.saveSeq;
    this.settings.set(null);
    this.roles.set([]);
    this.delegations.set([]);
    this.holidays.set([]);
    this.voidReasons.set([]);
    const [settings, roles, delegations, holidays, voidReasons] = await Promise.all([
      firstValueFrom(this.http.get<Settings>(`${this.base(sheetId)}/settings`)),
      firstValueFrom(this.http.get<RoleAssignment[]>(`${this.base(sheetId)}/roles`)),
      firstValueFrom(this.http.get<Delegation[]>(`${this.base(sheetId)}/delegations`)),
      firstValueFrom(this.http.get<string[]>(`${this.base(sheetId)}/holidays`)),
      firstValueFrom(this.http.get<string[]>(`${this.base(sheetId)}/void-reasons`)),
    ]);
    if (seq !== this.loadSeq) return;
    if (saves === this.saveSeq) this.settings.set(settings);
    this.roles.set(roles);
    this.delegations.set(delegations);
    this.holidays.set(holidays);
    this.voidReasons.set(voidReasons);
  }

  /** Save the settings given; one left out (undefined) is not changed. */
  async save(sheetId: string, user: string, changes: { clerkLimit?: string; floor?: string; terms?: string; latePct?: string; policyDate?: string; periodNumberingFrom?: string; entryDate?: string; gradeTerms?: Record<string, string>; gradeGrace?: Record<string, string>; gradeProof?: Record<string, string>; gradeClerk?: Record<string, string>; cap?: string; proofThreshold?: string; noteThreshold?: string; reviewThreshold?: string; escalateAfter?: string; reviewSla?: string; pendingSla?: string; scoreMid?: string; scoreHigh?: string; scoreLog?: string; maxOpen?: string; proofKinds?: string; defaultGrade?: string; graceDays?: string; pot?: string; alertThreshold?: string; rounding?: string; parent?: string; fiscalStartMonth?: string; perms?: Record<string, string>; from?: Record<string, string> }): Promise<Settings> {
    const saved = await firstValueFrom(
      this.http.put<Settings>(`${this.base(sheetId)}/settings`, { user, ...changes }),
    );
    this.saveSeq++;
    this.settings.set(saved);
    return saved;
  }

  async setRole(sheetId: string, user: string, name: string, role: string): Promise<RoleAssignment> {
    const saved = await firstValueFrom(
      this.http.put<RoleAssignment>(`${this.base(sheetId)}/roles`, { user, name, role }),
    );
    this.roles.update((list) =>
      [...list.filter((r) => r.name !== saved.name), saved].sort((a, b) => a.name.localeCompare(b.name)),
    );
    return saved;
  }

  /** Delegate the steward role (a steward only) to a user for a from/to range; the store refuses anything else. */
  async delegate(sheetId: string, user: string, name: string, from: string, to: string): Promise<Delegation[]> {
    const list = await firstValueFrom(
      this.http.post<Delegation[]>(`${this.base(sheetId)}/delegations`, { user, name, from, to }),
    );
    this.delegations.set(list);
    return list;
  }

  /** Add a date to the sheet's holidays; the store refuses a date already on the list. */
  async addHoliday(sheetId: string, user: string, date: string): Promise<string[]> {
    const list = await firstValueFrom(
      this.http.post<string[]>(`${this.base(sheetId)}/holidays`, { user, date }),
    );
    this.holidays.set(list);
    return list;
  }

  /** Add a reason to the sheet's void reasons; the store refuses a blank one or one already on the list. */
  async addVoidReason(sheetId: string, user: string, reason: string): Promise<string[]> {
    const list = await firstValueFrom(
      this.http.post<string[]>(`${this.base(sheetId)}/void-reasons`, { user, reason }),
    );
    this.voidReasons.set(list);
    return list;
  }
}
