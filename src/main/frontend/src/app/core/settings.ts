import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A role a sheet assigns to a user name; any name with none is a clerk. */
export interface RoleAssignment {
  user: string;
  role: string;
}

export interface SheetSettings {
  /** The clerk limit with two decimals; "" for no limit. */
  clerkLimit: string;
  roles: RoleAssignment[];
  /** The floor with two decimals: a claim's live due is at least it. */
  floor: string;
  /** The sheet's terms in days: a new claim of a grade without terms of its own is due by its date plus them. */
  terms: string;
  /** The terms each grade has of its own, in days, by grade; a grade left out uses the sheet's terms. */
  gradeTerms: Record<string, string>;
  /** The late percent with two decimals: an overdue claim gains the one in force on each full 30-day boundary of its figure. */
  latePct: string;
  /** The rounding policy date (yyyy-mm-dd); "" when blank: the sheet's today. */
  policyDate: string;
  /** The date period numbering is on from (yyyy-mm-dd); "" when off. */
  periodNumberingFrom: string;
  /** The cap with two decimals: a person's due-total is at most it; "" for none. */
  cap: string;
  /**
   * Every value recorded for each dated key (floor, late-pct, terms, terms-<grade>, grace-<grade>, clerk-limit, cap, proof-threshold, note-threshold), oldest
   * from-date first. The figures above are the ones in force on the sheet's today.
   */
  dated?: Record<string, DatedValue[]>;
  /** The proof threshold with two decimals: a claim whose due is above it needs a proof to be settled; "" for none. */
  proofThreshold?: string;
  /** The note threshold with two decimals: a claim whose due is above it cannot be opened with an empty note; "" for none. */
  noteThreshold?: string;
  /** The review threshold with two decimals: a claim whose due is above it goes to REVIEW when opened; "" for none. */
  reviewThreshold?: string;
  /**
   * The permission matrix as set: by action, the roles that may take it, comma separated. An action left out is
   * blank and keeps the standing rule (see DEFAULT_PERMISSIONS).
   */
  permissions?: Record<string, string>;
  /** The entry date (yyyy-mm-dd, not dated): while set, the date a new claim takes when its date is left blank; "" when off. */
  entryDate?: string;
  /** The grace days (a whole number, not dated); "" when off. */
  graceDays?: string;
  /** The escalation gap (a whole number of days, not dated): a reminder at least this long after the previous one escalates the claim; "" when off. */
  escalateAfter?: string;
  /** The review SLA (a whole number of days, not dated): a REVIEW claim is late once its review day plus these is before the sheet's today; "" for none. */
  reviewSla?: string;
  /** The pending SLA (a whole number of days, not dated): a PENDING claim is late once its pending day plus these is before the sheet's today; "" for none. */
  pendingSla?: string;
  /** The maximum of OPEN or PENDING claims a person may have (a whole number, not dated): opening one more is refused; "" for none. */
  maxOpen?: string;
  /** The mid score threshold (a whole number, not dated); "" when blank. */
  scoreMid?: string;
  /** The high score threshold (a whole number, not dated); "" when blank. */
  scoreHigh?: string;
  /** The score log switch (not dated): "on", or "" when off. */
  scoreLog?: string;
  /** The proof kinds (not dated; comma separated; "" for none): a claim above the proof threshold needs a proof of each. */
  proofKinds?: string;
  /** The default grade (not dated; A, B or C): the grade a quick-added person, or an import line with a blank grade, takes; "" for none (A). */
  defaultGrade?: string;
  /** The delegations of the steward role, oldest first. */
  delegations?: Delegation[];
  /** The grace days each grade has in force on the sheet's today, by grade; a grade left out has none (grace-<grade> is dated). */
  gradeGrace?: Record<string, string>;
  /**
   * The proof threshold each grade has of its own in force on the sheet's today, by grade (two decimals); a grade
   * left out has none, so the sheet's applies (proof-threshold-<grade> is dated).
   */
  gradeProofThreshold?: Record<string, string>;
  /**
   * The clerk limit each grade has of its own in force on the sheet's today, by grade (two decimals); a grade
   * left out has none, so the sheet's applies (clerk-limit-<grade> is dated).
   */
  gradeClerkLimit?: Record<string, string>;
  /** The pot with two decimals (not dated): each member of a balanced pool cuts their share of it; "" for none. */
  pot?: string;
  /** The parent sheet's id (not dated): a grade with no rate of its own on a date takes the parent's; "" for none. */
  parent?: string;
  /** The month (1 to 12) the sheet's fiscal year starts in; not dated, so an as-of view shows the sheet's own. */
  fiscalStartMonth?: string;
  /** The alert threshold with two decimals (not dated): a due-total crossing above it is alerted; "" when off. */
  alertThreshold?: string;
  /** The rounding mode in force on the sheet's today (half-up or half-even); "" for none: claims round by the policy date. */
  rounding?: string;
  /**
   * The from-date (yyyy-mm-dd; "" for none) of each policy version, version 1 first: every change to the rounding
   * mode, the floor, the cap, the terms, the late percent or the clerk limit is a new version.
   */
  policyVersions?: string[];
}

/** A delegation of the steward role: the user acts as a steward while the sheet's today is from `from` to `to`, inclusive. */
export interface Delegation {
  user: string;
  from: string;
  to: string;
  /** The steward who delegated. */
  by: string;
}

/** The actions the permission matrix covers. */
export const PERMISSION_ACTIONS = ['open', 'settle', 'void', 'reassign', 'close', 'reopen', 'today'] as const;

/** The roles allowed each action while its permission entry is blank. */
export const DEFAULT_PERMISSIONS: Record<string, string> = {
  open: 'clerk,steward',
  settle: 'clerk,steward',
  void: 'clerk,steward',
  reassign: 'steward',
  close: 'clerk,steward',
  reopen: 'steward',
  today: 'clerk,steward',
};

/** A comma separated list of roles (clerk, steward), or blank. */
export const PERMISSION_PATTERN = /^(\s*(clerk|steward)\s*(,\s*(clerk|steward)\s*)*)?$/;

/** A value recorded for a dated setting: in force from its from-date (yyyy-mm-dd); "" for none. */
export interface DatedValue {
  from: string;
  value: string;
}

/** The keys of the settings that carry a figure, each recorded from a from-date. */
export const DATED_KEYS = ['clerk-limit', 'floor', 'terms', 'late-pct', 'cap', 'proof-threshold', 'note-threshold', 'rounding', 'review-threshold'] as const;

/** A rounding mode: half-up or half-even, or blank (none). */
export const ROUNDING_PATTERN = /^(half-up|half-even)?$/;

/** The roles a user name can have. */
export const ROLES = ['clerk', 'steward', 'viewer', 'restricted'] as const;

/** An amount of 0.00 or more with up to two decimals, or blank. */
export const LIMIT_PATTERN = /^(\d{1,12}(\.\d{1,2})?)?$/;

/** An amount of 0.00 or more with up to two decimals (blank: the default). */
export const FLOOR_PATTERN = LIMIT_PATTERN;

/** The floor of a sheet that sets none. */
export const DEFAULT_FLOOR = '1.00';

/** A whole number of days, 0 or more (blank: the default). */
export const TERMS_PATTERN = /^(\d{1,5})?$/;

/** The terms of a sheet that sets none, in days. */
export const DEFAULT_TERMS = '14';

/** A percent of 0.00 or more with up to two decimals (blank: the default). */
export const LATE_PCT_PATTERN = /^(\d{1,6}(\.\d{1,2})?)?$/;

/** The late percent of a sheet that sets none. */
export const DEFAULT_LATE_PCT = '0.00';

const EMPTY: SheetSettings = {
  clerkLimit: '',
  roles: [],
  floor: DEFAULT_FLOOR,
  terms: DEFAULT_TERMS,
  gradeTerms: {},
  latePct: DEFAULT_LATE_PCT,
  policyDate: '',
  periodNumberingFrom: '',
  cap: '',
  dated: {},
  proofThreshold: '',
  noteThreshold: '',
  reviewThreshold: '',
  permissions: {},
  graceDays: '',
  escalateAfter: '',
  reviewSla: '',
  pendingSla: '',
  maxOpen: '',
  scoreMid: '',
  scoreHigh: '',
  scoreLog: '',
  proofKinds: '',
  gradeGrace: {},
  gradeProofThreshold: {},
  gradeClerkLimit: {},
  delegations: [],
  entryDate: '',
  pot: '',
  defaultGrade: '',
  parent: '',
  fiscalStartMonth: '1',
  alertThreshold: '',
  rounding: '',
  policyVersions: [],
};

/** The fiscal year start month: a whole month from 1 to 12. */
export const FISCAL_START_MONTH_PATTERN = /^(0?[1-9]|1[0-2])$/;

/** The pot: an amount of 0.00 or more with up to two decimals, or blank (none). */
export const POT_PATTERN = LIMIT_PATTERN;

/** The alert threshold: an amount of 0.00 or more with up to two decimals, or blank (off). */
export const ALERT_THRESHOLD_PATTERN = LIMIT_PATTERN;

/** The cap: an amount of 0.00 or more with up to two decimals, or blank (none). */
export const CAP_PATTERN = LIMIT_PATTERN;

/** The proof threshold: an amount of 0.00 or more with up to two decimals, or blank (none). */
export const PROOF_THRESHOLD_PATTERN = LIMIT_PATTERN;

/** The note threshold: an amount of 0.00 or more with up to two decimals, or blank (none). */
export const NOTE_THRESHOLD_PATTERN = LIMIT_PATTERN;

/** The review threshold: an amount of 0.00 or more with up to two decimals, or blank (none). */
export const REVIEW_THRESHOLD_PATTERN = LIMIT_PATTERN;

/** Grace days: a whole number of days, 0 or more, or blank (off). */
export const GRACE_DAYS_PATTERN = /^(\d{1,5})?$/;

/** A score threshold: a whole number (may be negative), or blank. */
export const SCORE_THRESHOLD_PATTERN = /^(-?\d{1,9})?$/;

/** The kinds a proof can be (receipt when none is chosen). */
export const PROOF_KINDS: readonly string[] = ['receipt', 'photo'];

/** A policy date: yyyy-mm-dd, or blank (the sheet's today). */
export const POLICY_DATE_PATTERN = /^(\d{4}-\d{2}-\d{2})?$/;

/** The sheet's settings: its clerk limit and the role it assigns to each user name. */
@Injectable({ providedIn: 'root' })
export class Settings {
  private readonly http = inject(HttpClient);

  readonly current = signal<SheetSettings>(EMPTY);

  reset(): void {
    this.current.set(EMPTY);
  }

  /** Reads a sheet's settings from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<SheetSettings> {
    return firstValueFrom(
      this.http.get<SheetSettings>(`/api/sheets/${encodeURIComponent(sheetId)}/settings`, {
        headers: headers(user),
      }),
    );
  }

  /** Sets the clerk limit ("" no limit); rejects (and changes nothing) when refused. */
  async setClerkLimit(sheetId: string, user: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/clerk-limit`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /**
   * The value of a dated key in force on a date: the one recorded with the latest from-date on or before it;
   * undefined when none is.
   */
  valueOn(key: string, date: string): string | undefined {
    let found: string | undefined;
    for (const d of this.current().dated?.[key] ?? []) {
      if (d.from <= date) found = d.value;
    }
    return found;
  }

  /** The floor in cents in force on a date (a claim's live due is at least the one on its date); 1.00 before any. */
  floorCents(date: string): number {
    return hundredths(this.valueOn('floor', date) || DEFAULT_FLOOR);
  }

  /** Sets the floor ("" the default); rejects (and changes nothing) when refused. */
  async setFloor(sheetId: string, user: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/floor`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** The terms in force for a grade, in days: its own, else the sheet's. */
  termsFor(grade: string): string {
    return this.current().gradeTerms?.[grade] || this.current().terms || DEFAULT_TERMS;
  }

  /** Sets a grade's own terms in days ("" none: the grade uses the sheet's terms); rejects (and changes nothing) when refused. */
  async setGradeTerms(sheetId: string, user: string, grade: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/terms/${encodeURIComponent(grade)}`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** A grade's grace days in force on the sheet's today; "" for none. */
  graceFor(grade: string): string {
    return this.current().gradeGrace?.[grade] ?? '';
  }

  /** The grace days a grade has in force on a date (a claim's overdue counts from its due-by plus them); 0 for none. */
  graceOn(grade: string, date: string): number {
    const v = this.valueOn('grace-' + grade, date);
    return v ? Number.parseInt(v, 10) : 0;
  }

  /** Sets a grade's grace days ("" none) from a date; rejects (and changes nothing) when refused. */
  async setGradeGrace(sheetId: string, user: string, grade: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/grace/${encodeURIComponent(grade)}`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** A grade's own clerk limit in force on the sheet's today; "" for none (the sheet's applies). */
  clerkLimitFor(grade: string): string {
    return this.current().gradeClerkLimit?.[grade] ?? '';
  }

  /** Sets a grade's own clerk limit ("" none) from a date; rejects (and changes nothing) when refused. */
  async setGradeClerkLimit(sheetId: string, user: string, grade: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/clerk-limit/${encodeURIComponent(grade)}`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** A grade's own proof threshold in force on the sheet's today; "" for none (the sheet's applies). */
  proofThresholdFor(grade: string): string {
    return this.current().gradeProofThreshold?.[grade] ?? '';
  }

  /** Sets a grade's own proof threshold ("" none) from a date; rejects (and changes nothing) when refused. */
  async setGradeProofThreshold(sheetId: string, user: string, grade: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/proof-threshold/${encodeURIComponent(grade)}`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the terms in days ("" the default); rejects (and changes nothing) when refused. */
  async setTerms(sheetId: string, user: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/terms`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** The late percent in hundredths of a percent in force on a date (a late charge uses the one on each 30-day boundary date); 0.00 before any. */
  latePctBp(date: string): number {
    return hundredths(this.valueOn('late-pct', date) || DEFAULT_LATE_PCT);
  }

  /** Sets the late percent ("" the default); rejects (and changes nothing) when refused. */
  async setLatePct(sheetId: string, user: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/late-pct`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** The rounding mode in force on a date (half-up or half-even); "" when none is (claims then round by the policy date). */
  roundingOn(date: string): string {
    return this.valueOn('rounding', date) ?? '';
  }

  /** Sets the rounding mode ("" none) from a date; rejects (and changes nothing) when refused. */
  async setRounding(sheetId: string, user: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/rounding`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /**
   * The policy date in force on a sheet whose today is `today`: the one set, else today. A claim whose
   * rounding date is before it rounds half up; on or after it, half to even.
   */
  policyDate(today: string): string {
    return this.current().policyDate || today;
  }

  /** Sets the policy date ("" the sheet's today); rejects (and changes nothing) when refused. */
  async setPolicyDate(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/policy-date`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the date period numbering is on from ("" off); rejects (and changes nothing) when refused. */
  async setPeriodNumberingFrom(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/period-numbering-from`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the entry date ("" off: a new claim takes the sheet's today); rejects (and changes nothing) when refused. */
  async setEntryDate(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/entry-date`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the grace days ("" off); rejects (and changes nothing) when refused. */
  async setGraceDays(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/grace-days`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the escalation gap ("" off); rejects (and changes nothing) when refused. */
  async setEscalateAfter(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/escalate-after`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the sheet's proof kinds (comma separated; blank: none); rejects (and changes nothing) when refused. */
  async setProofKinds(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/proof-kinds`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the review SLA ("" none); rejects (and changes nothing) when refused. */
  async setReviewSla(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/review-sla`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the pending SLA ("" none); rejects (and changes nothing) when refused. */
  async setPendingSla(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/pending-sla`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the maximum of open claims per person ("" none); rejects (and changes nothing) when refused. */
  async setMaxOpen(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/max-open`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the mid score threshold ("" blank); rejects (and changes nothing) when refused. */
  async setScoreMid(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/score-mid`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the high score threshold ("" blank); rejects (and changes nothing) when refused. */
  async setScoreHigh(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/score-high`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the score log switch ("on", or "" off); rejects (and changes nothing) when refused. */
  async setScoreLog(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/score-log`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the parent sheet ("" none); rejects (and changes nothing) when refused. */
  async setParent(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/parent`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the fiscal year start month (1 to 12); rejects (and changes nothing) when refused. */
  async setFiscalStartMonth(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/fiscal-start-month`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** The month (1 to 12) the sheet's fiscal year starts in. */
  readonly fiscalStartMonth = computed(() => {
    const m = Number(this.current().fiscalStartMonth);
    return Number.isInteger(m) && m >= 1 && m <= 12 ? m : 1;
  });

  /** The fiscal year (FY<yyyy>, by the calendar year its first day falls in) a date (yyyy-mm-dd) falls in. */
  fiscalYearOf(date: string): string {
    const year = Number(date.slice(0, 4));
    const month = Number(date.slice(5, 7));
    return 'FY' + String(month >= this.fiscalStartMonth() ? year : year - 1).padStart(4, '0');
  }

  /** Sets the default grade ("" none: A); rejects (and changes nothing) when refused. */
  async setDefaultGrade(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/default-grade`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the pot ("" none); rejects (and changes nothing) when refused. */
  async setPot(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/pot`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the alert threshold ("" off); rejects (and changes nothing) when refused. */
  async setAlertThreshold(sheetId: string, user: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/alert-threshold`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** The pot in cents; null when there is none. */
  readonly potCents = computed(() => {
    const pot = this.current().pot;
    if (!pot) return null;
    const [whole, frac = ''] = pot.split('.');
    return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
  });

  /** The cap in cents in force on a date; null when there is none. */
  capCentsOn(date: string): number | null {
    const cap = this.valueOn('cap', date);
    if (!cap) return null;
    const [whole, frac = ''] = cap.split('.');
    return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
  }

  /** The current policy version: the number of policy versions made (0 before any). */
  readonly policyVersion = computed(() => this.current().policyVersions?.length ?? 0);

  /**
   * The policy version in force on a date: the number of versions whose from-date is on or before it (a version
   * with no from-date counts always).
   */
  policyVersionOn(date: string): number {
    return (this.current().policyVersions ?? []).filter((from) => !from || from <= date).length;
  }

  /** Sets the cap ("" none); rejects (and changes nothing) when refused. */
  async setCap(sheetId: string, user: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/cap`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the proof threshold ("" none); rejects (and changes nothing) when refused. */
  async setProofThreshold(sheetId: string, user: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/proof-threshold`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the note threshold ("" none); rejects (and changes nothing) when refused. */
  async setNoteThreshold(sheetId: string, user: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/note-threshold`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the review threshold ("" none); rejects (and changes nothing) when refused. */
  async setReviewThreshold(sheetId: string, user: string, value: string, from = ''): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/review-threshold`,
          { value, from },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Sets the roles that may take an action ("" the standing rule); rejects (and changes nothing) when refused. */
  async setPermission(sheetId: string, user: string, action: string, value: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.put<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/settings/permissions/${encodeURIComponent(action)}`,
          { value },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Delegates the steward role to a user for a from-date to a to-date ("" the sheet's today); rejects (and changes nothing) when refused. */
  async delegate(sheetId: string, user: string, name: string, from: string, to: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.post<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/delegations`,
          { user: name, from, to },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Assigns a role to a user name; rejects (and changes nothing) when refused. */
  async setRole(sheetId: string, user: string, name: string, role: string): Promise<void> {
    this.current.set(
      await firstValueFrom(
        this.http.post<SheetSettings>(
          `/api/sheets/${encodeURIComponent(sheetId)}/roles`,
          { user: name, role },
          { headers: headers(user) },
        ),
      ),
    );
  }
}

/** An amount with up to two decimals in hundredths. */
function hundredths(v: string): number {
  const [whole, frac = ''] = v.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
