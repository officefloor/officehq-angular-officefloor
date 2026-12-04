import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

/** The key the settings read marks with `Session.markRead`: the sheet's dated settings (late percent, floor ...) are in. */
export const SETTINGS_READ = 'settings';

/**
 * A user name's role on a sheet: clerk (the default for any name), steward, viewer (sees everything, changes
 * nothing) or restricted (a clerk who sees on the people list only their crews' people and their own person).
 */
export interface Role {
  user: string;
  role: string;
}

/** A steward's delegation of the steward role to a user, from-date to to-date (yyyy-mm-dd, inclusive). */
export interface Delegation {
  steward: string;
  user: string;
  from: string;
  to: string;
}

/** The body of a delegation: the user and the from- and to-dates (blank: the sheet's today). */
export interface DelegationInput {
  user: string;
  from: string;
  to: string;
}

/** A value recorded for a dated setting from a from-date (yyyy-mm-dd); null: blank (no limit, no cap). */
export interface DatedValue {
  from: string;
  value: string | null;
}

/** The value of a dated setting in force on a date: the latest from-date on or before it; undefined when none is recorded by then. */
export function valueOn(entries: readonly DatedValue[] | undefined, date: string | null): string | null | undefined {
  if (!entries || date === null) return undefined;
  let found: DatedValue | undefined;
  for (const e of entries) if (e.from <= date && (!found || e.from >= found.from)) found = e;
  return found ? found.value : undefined;
}

/** A sheet's settings (each figure the one in force on the sheet's today): assigned roles, the clerk limit (two decimals; null: no limit) and the floor (two decimals). */
export interface Settings {
  roles: Role[];
  clerkLimit: string | null;
  floor: string;
  /** Whole days after a claim's date that it is due by. */
  terms: string;
  /** The late percent (two decimals) charged per full 30 days a claim is overdue. */
  latePct: string;
  /** The policy date (yyyy-mm-dd) the rounding turns on; null: the sheet's today. */
  policyDate: string | null;
  /** The date (yyyy-mm-dd) from which claims opened are numbered within their period; null: off. */
  periodNumberingFrom: string | null;
  /** Grade A's own terms (whole days); null: it uses the sheet's terms. */
  termsA: string | null;
  /** Grade B's own terms (whole days); null: it uses the sheet's terms. */
  termsB: string | null;
  /** Grade C's own terms (whole days); null: it uses the sheet's terms. */
  termsC: string | null;
  /** The cap (two decimals) on a person's due-total; null: none. */
  cap: string | null;
  /** The proof threshold (two decimals): a claim due above it needs a proof to be settled or approved; null: none. */
  proofThreshold: string | null;
  /** The note threshold (two decimals): a claim due above it cannot be opened with an empty note; null: none. */
  noteThreshold: string | null;
  /** For each dated key (clerk-limit, floor, terms, terms-A/B/C, late-pct, cap, proof-threshold, note-threshold, grace-A/B/C, proof-threshold-A/B/C, rounding, review-threshold), every value recorded, oldest from-date first. */
  dated: Record<string, DatedValue[]>;
  /** The permission matrix: for each action (open, settle, void, reassign, close, reopen, today) the roles that may do it, comma separated; blank: the standing rule. */
  permissions: Record<string, string>;
  /** Whole days after a period's to-date before a today change closes it; null (blank when changing): off. */
  graceDays: string | null;
  /** The default date (yyyy-mm-dd) of a new claim in place of the sheet's today; null: off. */
  entryDate: string | null;
  /** Every delegation of the steward role made on the sheet, in the order made. */
  delegations: Delegation[];
  /** Each grade's grace days (whole days) in force on the sheet's today; null: none. */
  graceA: string | null;
  graceB: string | null;
  graceC: string | null;
  /** Each grade's own proof threshold (two decimals) in force on the sheet's today; null: none (the sheet's applies). */
  proofThresholdA: string | null;
  proofThresholdB: string | null;
  proofThresholdC: string | null;
  /** The pot (two decimals; not dated) shared out by each balanced pool; null: none. */
  pot: string | null;
  /** The parent sheet id (not dated) whose rates apply where the sheet has none; null: none. */
  parent: string | null;
  /** The month (1 to 12; not dated) each fiscal year starts on; 1 unless set. */
  fiscalStartMonth: string;
  /** The alert threshold (two decimals; not dated); null: off. */
  alertThreshold: string | null;
  /** The rounding mode (half-up or half-even) in force on the sheet's today; null: none (the policy date decides). */
  rounding?: string | null;
  /** The review threshold in force on the sheet's today (two decimals); null: none. */
  reviewThreshold?: string | null;
  /** The escalation gap (whole days; not dated); null: off. */
  escalateAfter?: string | null;
  /** The review SLA (whole days; not dated); null: none. */
  reviewSla?: string | null;
  /** The pending SLA (whole days; not dated); null: none. */
  pendingSla?: string | null;
  /** The from-date of each policy version in the order made (null: none); the current version is their number. */
  policyVersions?: (string | null)[];
  /** The score thresholds, mid and high (whole numbers; not dated); null: none. */
  scoreMid?: string | null;
  scoreHigh?: string | null;
  /** The score log switch (on; not dated); null: off (blank). */
  scoreLog?: string | null;
  /** The maximum of OPEN or PENDING claims per person (whole number; not dated); null: none (blank). */
  maxOpen?: string | null;
  /** The proof kinds (a comma separated list of receipt and photo; not dated); null: none. */
  proofKinds?: string | null;
  /** The default grade (A, B or C; not dated) a quick-added person, or an imported line with a blank grade, takes; null: blank (A). */
  defaultGrade?: string | null;
  /** Each grade's own clerk limit (two decimals) in force on the sheet's today; null: none (the sheet's applies). */
  clerkLimitA?: string | null;
  clerkLimitB?: string | null;
  clerkLimitC?: string | null;
}

/** The settings to change: a null one is left as it is; a blank clerk limit means no limit. */
export interface SettingsChange {
  clerkLimit: string | null;
  floor: string | null;
  terms: string | null;
  latePct: string | null;
  /** A blank policy date means the sheet's today. */
  policyDate: string | null;
  /** A blank period numbering from-date turns period numbering off. */
  periodNumberingFrom: string | null;
  termsA: string | null;
  termsB: string | null;
  termsC: string | null;
  /** A blank cap means none. */
  cap: string | null;
  /** A blank proof threshold means none. */
  proofThreshold: string | null;
  /** A blank note threshold means none. */
  noteThreshold: string | null;
  /** Each dated setting's from-date (yyyy-mm-dd); blank or null: the sheet's today. */
  clerkLimitFrom: string | null;
  floorFrom: string | null;
  termsFrom: string | null;
  latePctFrom: string | null;
  termsAFrom: string | null;
  termsBFrom: string | null;
  termsCFrom: string | null;
  capFrom: string | null;
  proofThresholdFrom: string | null;
  noteThresholdFrom: string | null;
  /** The rounding mode (half-up or half-even; blank: none); null: left as it is. */
  rounding?: string | null;
  /** The rounding mode's from-date (yyyy-mm-dd); blank or null: the sheet's today. */
  roundingFrom?: string | null;
  /** The review threshold (two decimals; blank: none); null: left as it is. */
  reviewThreshold?: string | null;
  /** The review threshold's from-date (yyyy-mm-dd); blank or null: the sheet's today. */
  reviewThresholdFrom?: string | null;
  /** Each permission entry to change, by action (a blank one keeps the standing rule); an action left out is left as it is. */
  permissions: Record<string, string>;
  /** Whole days after a period's to-date before a today change closes it; null (blank when changing): off. */
  graceDays: string | null;
  /** The default date of a new claim (yyyy-mm-dd); blank: off (the sheet's today); null: left as it is. */
  entryDate: string | null;
  /** Each grade's grace days (whole days; blank: none); null: left as it is. */
  graceA: string | null;
  graceB: string | null;
  graceC: string | null;
  /** Each grade's grace from-date (yyyy-mm-dd); blank or null: the sheet's today. */
  graceAFrom: string | null;
  graceBFrom: string | null;
  graceCFrom: string | null;
  /** Each grade's own proof threshold (two decimals; blank: none); null: left as it is. */
  proofThresholdA: string | null;
  proofThresholdB: string | null;
  proofThresholdC: string | null;
  /** Each grade's proof threshold from-date (yyyy-mm-dd); blank or null: the sheet's today. */
  proofThresholdAFrom: string | null;
  proofThresholdBFrom: string | null;
  proofThresholdCFrom: string | null;
  /** The pot (two decimals; blank: none); null: left as it is. */
  pot: string | null;
  /** The parent sheet id (blank: none); null: left as it is. */
  parent: string | null;
  /** The fiscal year start month (1 to 12); null: left as it is. */
  fiscalStartMonth: string | null;
  /** The alert threshold (two decimals; blank: off); null: left as it is. */
  alertThreshold: string | null;
  /** The escalation gap (whole days; blank: off); null: left as it is. */
  escalateAfter?: string | null;
  /** The review SLA (whole days; blank: none); null: left as it is. */
  reviewSla?: string | null;
  /** The pending SLA (whole days; blank: none); null: left as it is. */
  pendingSla?: string | null;
  /** The score thresholds, mid and high (whole numbers; blank: none); null: left as it is. */
  scoreMid?: string | null;
  scoreHigh?: string | null;
  /** The score log switch (on; not dated); null: off (blank). */
  scoreLog?: string | null;
  /** The maximum of OPEN or PENDING claims per person (whole number; not dated); null: none (blank). */
  maxOpen?: string | null;
  /** The proof kinds (a comma separated list of receipt and photo; blank: none); null: left as it is. */
  proofKinds?: string | null;
  /** The default grade (A, B or C; blank: A); null: left as it is. */
  defaultGrade?: string | null;
  /** Each grade's own clerk limit (two decimals; blank: none); null: left as it is. */
  clerkLimitA?: string | null;
  clerkLimitB?: string | null;
  clerkLimitC?: string | null;
  /** Each grade's clerk limit from-date (yyyy-mm-dd); blank or null: the sheet's today. */
  clerkLimitAFrom?: string | null;
  clerkLimitBFrom?: string | null;
  clerkLimitCFrom?: string | null;
}

/** The roles and settings endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class SettingsApi {
  private readonly http = inject(HttpClient);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}`;
  }

  load(sheetId: string): Observable<Settings> {
    return this.http.get<Settings>(`${this.base(sheetId)}/settings`);
  }

  /** The policy versions, oldest first: one line each as `<version> <from or start> <key>=<value> <claims>`. */
  policyVersions(sheetId: string): Observable<string[]> {
    return this.http.get<string[]>(`${this.base(sheetId)}/policy-versions`);
  }

  save(sheetId: string, change: SettingsChange): Observable<Settings> {
    return this.http.put<Settings>(`${this.base(sheetId)}/settings`, change);
  }

  setRole(sheetId: string, role: Role): Observable<Settings> {
    return this.http.put<Settings>(`${this.base(sheetId)}/roles`, role);
  }

  delegate(sheetId: string, delegation: DelegationInput): Observable<Settings> {
    return this.http.post<Settings>(`${this.base(sheetId)}/delegations`, delegation);
  }
}
