import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, WritableSignal, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';

/** A grade's code: A, B or C, or one to three capital letters added to the sheet. */
export type Grade = string;

/** A locale a user may choose. */
export type Locale = 'en' | 'de';

export const LOCALES: readonly Locale[] = ['en', 'de'];

/** A figure as the locale shows it: under de a whole two-decimal number reads 1.234,56; anything else is unchanged. */
export function formatFigure(value: string | number | null | undefined, locale: Locale): string {
  if (value === null || value === undefined) return '';
  const text = String(value);
  if (locale !== 'de') return text;
  const m = /^([-+]?)(\d+)\.(\d{2})$/.exec(text);
  if (!m) return text;
  return `${m[1]}${m[2].replace(/\B(?=(\d{3})+(?!\d))/g, '.')},${m[3]}`;
}

/** The grades every sheet has; a sheet may add more (see {@link Sheet.grades}). */
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

/** The columns of the people list a user may switch off on their screen. */
export const PEOPLE_COLUMNS: readonly { key: string; label: string }[] = [
  { key: 'terms', label: 'Terms' },
  { key: 'contact', label: 'Contact' },
  { key: 'aliases', label: 'Aliases' },
  { key: 'claimed', label: 'Claimed' },
  { key: 'due-total', label: 'Due' },
  { key: 'excess', label: 'Excess' },
  { key: 'overdue-count', label: 'Overdue count' },
  { key: 'overdue-total', label: 'Overdue total' },
  { key: 'statement-count', label: 'Statements' },
  { key: 'stated-total', label: 'Last stated total' },
  { key: 'statement-date', label: 'Last statement date' },
  { key: 'retired', label: 'Retired' },
  { key: 'hold', label: 'On hold' },
  { key: 'patrons', label: 'Patrons' },
  { key: 'backing', label: 'Backing' },
];

export interface Claim {
  id: number;
  /** Two decimals, e.g. "2.50". */
  amount: string;
  /** yyyy-MM-dd. */
  date: string;
  /** May be empty. */
  note: string;
  /** Amount times the person's grade's rate / 100, rounded half to even to two decimals; "n/a" without a rate. */
  due: string;
  /** DRAFT when added; only OPEN, PENDING and SETTLED claims count toward claimed, due-total and the totals. */
  status: ClaimStatus;
  /** Given when the claim is opened: 1, 2, ... per sheet, or <period>-<n> / X-<n> while period numbering is on;
   *  null for a draft (a voided claim keeps the one it had). */
  number: string | null;
  /** The user who opened the claim; null when never opened. That user cannot settle it. */
  openedBy: string | null;
  /** Bound by the person's last statement to the due it had then (shown and totalled instead of the live due). */
  stated: boolean;
  /** The name of the sheet's period whose dates contain the claim's date; null when none does. */
  period: string | null;
  /** The terms-th business day (not a Saturday, Sunday or holiday) after the claim's date, with the terms of its
   *  person, else their grade's, else the sheet's, each in force on the day the claim was created (the sheet's today then) (yyyy-MM-dd). */
  dueBy: string;
  /** OPEN or PENDING with its due-by before the sheet's today. */
  overdue: boolean;
  /** The rate figure under the due (bound by a statement, else live; n/a), before the late charge and the floor. */
  figure: string;
  /** A correction (negative amount): the number of the SETTLED claim of the same person it corrects; else null. */
  corrects: string | null;
  /** The status log, oldest first: "<STATUS> by <user> on <date> due=<due>" per status the claim has had. */
  log: string[];
  /** Deferred (when OPEN, kept if then voided) until a date after the sheet's today, and not bound by a statement: counts in no total, not overdue, cannot be settled. */
  deferred: boolean;
  /** The date the claim was last deferred until (yyyy-MM-dd), kept once it has passed; null when never deferred. */
  deferredUntil: string | null;
  /** How many proofs were added to the claim (0 unless raised). */
  proofs: number;
  /** That count per kind (receipt, photo). */
  proofsByKind?: Partial<Record<'receipt' | 'photo', number>>;
  /** For a claim split off another: the number of the claim it was split from; else null. */
  splitFrom: string | null;
  /** The user whose open editor locks the claim for other users; null when it is not locked. */
  lockedBy: string | null;
  /** Added while the period its date lies in was soft-closed. */
  lateEntry: boolean;
  /** REVIEW, and the day it went to REVIEW plus the review SLA is before the sheet's today. */
  reviewLate?: boolean;
  /** PENDING, and the day it last went to PENDING plus the pending SLA is before the sheet's today. */
  pendingLate?: boolean;
  /** The policy version in force on the claim's date: how many versions have a from-date on or before it. */
  policy?: number;
  /** The last sheet-today a reminder was written for the claim (yyyy-MM-dd); null when never reminded. */
  reminded: string | null;
  /** A steward waived its late charge: it bears none from then on. */
  waived?: boolean;
  /** Held by its own toggle; a held claim still counts in every total. */
  held?: boolean;
  /** The number of the bulk settle batch that settled the claim; null when settled one at a time or never. */
  batch?: string | null;
  /** The claim's external reference (unique on the sheet, ignoring case); null when it has none. */
  ref: string | null;
  /** The claim's tags, sorted (empty for none). */
  tags: string[];
  /** Whether its due counts in the live totals. */
  counting: boolean;
  /** The claim's comments, oldest first: `<user> on <date>: <text>`. */
  comments: string[];
  /** The claim's lines, in the order added: `<label> <qty> x <unit>`; with lines, its amount is their total. */
  lines: string[];
  /** The other people holding a share of the claim, in the order shared: `<name> <share>`. */
  shares?: string[];
  /** The user a steward last assigned the claim to for review (kept once it leaves REVIEW); null when never. */
  reviewAssigned?: string | null;
}

/** PENDING: settled by a clerk above the clerk limit, waiting for a steward to approve or reject it. */
/** REVIEW: opened with a due above the review threshold, waiting for a steward's review to become OPEN. */
/** DELETED: a deleted DRAFT; it counts nowhere and is not among the statuses the header and summary count. */
export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID' | 'DELETED' | 'REVIEW';

/** Every claim status, in the order the summary and header show them. */
export const CLAIM_STATUSES: readonly Exclude<ClaimStatus, 'DELETED'>[] = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'];

/** Per status, the count of the sheet's claims with it (every person's, retired included), in status order. */
export function statusCounts(sheet: Sheet | null): { status: ClaimStatus; count: number }[] {
  const claims = (sheet?.people ?? []).flatMap((p) => p.claims);
  return CLAIM_STATUSES.map((status) => ({ status, count: claims.filter((c) => c.status === status).length }));
}

/** A change of a claim's status a person can ask for. */
export type ClaimAction = 'open' | 'settle' | 'void' | 'approve' | 'reject' | 'resettle' | 'delete' | 'restore' | 'review';

/** The action as the server names it. */
const ACTION_STATUS: Record<ClaimAction, string> = {
  open: 'OPEN', settle: 'SETTLED', void: 'VOID', approve: 'APPROVE', reject: 'REJECT', resettle: 'RESETTLE',
  delete: 'DELETE', restore: 'RESTORE', review: 'REVIEW',
};

/** A grade's rate on the sheet: a percent with two decimals, applying from a date (null: from the beginning). */
export interface Rate {
  grade: Grade;
  rate: string;
  /** yyyy-MM-dd, or null for a rate that applies from the beginning of time. */
  from: string | null;
  /** yyyy-MM-dd the rate applies through, or null when it has no end. */
  to: string | null;
  /** How many versions the rate has been set as (1 for the first); the rate shown is the newest. */
  version: number;
}

/** A period of the sheet: a unique name and from and to dates, inclusive; periods never overlap. */
export interface Period {
  name: string;
  /** yyyy-MM-dd. */
  from: string;
  /** yyyy-MM-dd. */
  to: string;
  /** The dues of the counting claims dated in the period added up (n/a skipped), two decimals. */
  dueTotal: string;
  /** Closed: its due-total is fixed and no claim dated in it can be added, edited, opened, settled or voided. */
  closed: boolean;
  /** Soft-closed (closed is also true): its figures are fixed, but its claims can still be added and changed. */
  soft: boolean;
  /** The fiscal year (FY<yyyy>) its from-date falls in. */
  fy?: string;
  /** The most OPEN or PENDING claims a person may have in it; null for none. */
  cap?: string | null;
  /** The classic due-total: its claims' dues counted by their status now (OPEN, SETTLED, PENDING), two decimals; once closed, the figure fixed then. */
  classicDueTotal?: string;
  /** Locked by a steward: it cannot be reopened until unlocked. */
  locked?: boolean;
  /** How many claims belong to it (due-by in it), VOID and DELETED left out. */
  claimsCount?: number;
}

/** A role the sheet assigns to a user name; a name without one is a clerk. */
export interface Role {
  user: string;
  role: 'clerk' | 'steward' | 'viewer' | 'restricted';
}

export interface Person {
  id: number;
  name: string;
  grade: Grade;
  /** The sum of the person's claims' amounts, two decimals. */
  claimed: string;
  /** Sum of the counting claims' dues (n/a skipped), 0.00 with none; "n/a" when the grade has no rate today and no settled claim keeps a due. */
  dueTotal: string;
  /** The person's claims, newest first. */
  claims: Claim[];
  /** Moves on with every edit of the person; an editor saves only while it is still the one it loaded. */
  version: number;
  /** How many statements have been taken of the person. */
  statementCount: number;
  /** The last statement's due-total; null with none. */
  statedTotal: string | null;
  /** The last statement's date (yyyy-MM-dd, the sheet's today then); null with none. */
  statementDate: string | null;
  /** A retirement date is set (whatever the date): left out of the list unless "show retired" is on. */
  retired: boolean;
  /** The date the person is retired from (yyyy-MM-dd); null when not retired. No claim may be dated after it. */
  retiredFrom: string | null;
  /** Past retirements (each ended by unretiring), oldest first, as "from to to". */
  retirements: string[];
  /** One line per dated thing about them in date order (on a date: grade changes, claims, holds, retirements,
   *  unretirements), as "date grade G", "date claim amount status", "date hold [to date]", "date retired",
   *  "date unretired". */
  timeline: string[];
  /** Snapshot lines, one per SNAPSHOT written for them (when today moved), oldest first, as "day due-total". */
  snapshots: string[];
  statements: string[];
  /** The reason the person is flagged for while the sheet's today is on or before the flag's until-date (then only a
   *  steward may open their claims); null otherwise. */
  flag?: string | null;
  /** The user name who may approve or reject their PENDING claims as a steward may; null when none. */
  approver?: string | null;
  /** The settled-total of their SETTLED claims that correct nothing / 100 minus 5 per overdue counting claim, rounded half to even to a whole number. */
  score: number;
  /** The person's own terms in days (their claims are due by these), null when none: their grade's, else the sheet's apply. */
  terms: number | null;
  /** The person's contact (trimmed, lower-cased; unique on the sheet), null when none. */
  contact: string | null;
  /** The person's tags, sorted (empty for none); a claim counts for a tag when it or its person carries it. */
  tags?: string[];
  /** The sheet the person was last transferred from, null when never transferred. */
  origin?: string | null;
  /** Whether the person has any hold. */
  held: boolean;
  /** Their holds, oldest first: a hold in force only takes them out of the pools' cuts; their claims count in
   *  every total. */
  holds: Hold[];
  /** How many of the person's counting claims are overdue. */
  overdueCount: number;
  /** The dues of those overdue claims added up (n/a skipped), two decimals. */
  overdueTotal: string;
  /** The people they named as patrons, each as "<name> (<grade>) <share>", sorted by name. */
  patrons: string[];
  /** The other names they are found by (quick-add, paste), sorted as names are compared. */
  aliases: string[];
  /** Whether their name or an alias is already used on another sheet of the sheet's tree; their edits are refused until renamed clear. */
  clashing: boolean;
  /** Their patrons' settled figures of the last 90 days, each times its share / 100, added up and rounded half to even; 0.00 with no patrons. */
  backing: string;
  /** How far the sum of their dues is above the sheet's cap, two decimals; 0.00 when not above it (or n/a). */
  excess: string;
  /** Their due-total for each period of the sheet, in period order: the dues of their counting claims dated in it
   *  (n/a skipped); for a closed period the figure fixed when it was closed (0.00 for a person added later). */
  periodDues: PeriodDue[];
  /** Whether they have an OPEN or PENDING counting claim dated within the 30 days up to and including the sheet's today. */
  active: boolean;
  /** The dues (n/a skipped) of their counting OPEN and PENDING claims aged 0 to 30 days from the claim's date to the
   *  sheet's today (a claim dated after today included), two decimals; 0.00 with none. */
  aged0to30: string;
  /** As aged0to30, for claims aged 31 to 60 days. */
  aged31to60: string;
  /** As aged0to30, for claims aged 61 days or more. */
  aged61: string;
  /** The dues of their counting SETTLED claims (frozen figures, corrections included), n/a skipped, two decimals. */
  settledTotal: string;
  /** The dues of their counting OPEN and PENDING claims (not deferred, not held out), n/a skipped, two decimals. */
  openTotal: string;
}

/** A person's due-total for one period, two decimals. */
export interface PeriodDue {
  period: string;
  dueTotal: string;
  /** Due of their counting claims of earlier periods still OPEN or PENDING at this period's end, two decimals. */
  carried: string;
}

/** A hold of a person: from a date to an optional one (both inclusive, yyyy-MM-dd; `to` null: no end). */
export interface Hold {
  from: string;
  to: string | null;
}

/** A save refused because someone else saved the same record meanwhile; the active sheet has been re-read. */
export class ConflictError extends Error {}

/** A claim's fields as typed: a blank date takes the sheet's today. */
export interface ClaimInput {
  amount: string;
  date: string;
  note: string;
  /** The number of the SETTLED claim a negative amount corrects; blank for an ordinary claim. */
  corrects: string;
  /** The external reference; blank (or absent) for none. */
  ref?: string;
  /** The tags, comma separated; blank (or absent) for none. */
  tags?: string;
}

/** A person's plan: a DRAFT claim of `amount` every `every` days, or on day `day` of every month, from `start` to `end`. */
export interface Plan {
  id: number;
  personId: number;
  /** Two decimals. */
  amount: string;
  /** yyyy-MM-dd. */
  start: string;
  /** Every how many days; null for a monthly plan. */
  every: number | null;
  /** The day of the month (1 to 31) a monthly plan runs on; null otherwise. */
  day: number | null;
  /** yyyy-MM-dd. */
  end: string;
  /** How many claims it has made so far. */
  generated: number;
  /** The first five plan dates after the sheet's today and on or before the end that a pause does not skip, comma
   *  and space separated. */
  nextDates: string;
  /** Whether the plan is paused: its dates from the day it was paused are skipped until it is resumed. */
  paused: boolean;
  /** Its amount changes, oldest first, each as `<date> amount=<amount>`. */
  changes: string[];
}

/** The fields of the plan form, as typed. */
export interface PlanInput {
  amount: string;
  start: string;
  every: string;
  /** The day of the month; when given the plan runs monthly and every is left blank. */
  day: string;
  end: string;
  /** A descendant sheet's id: the plan's claims are made there, for the person of the same name. Blank: none. */
  sheet: string;
}

/** A note on a sheet: the sheet's today when it was added (yyyy-mm-dd), who added it, and its text. */
export interface SheetNote {
  date: string;
  user: string;
  text: string;
}

/** One policy version of a sheet. */
export interface PolicyVersion {
  version: number;
  from: string;
  key: string;
  value: string;
  claims: number;
  /** The due of its claims that count, added up (two decimals). */
  dueTotal: string;
}

export interface Sheet {
  id: string;
  /** The sheet's own today (yyyy-MM-dd). Every date decision and default date uses it. */
  today: string;
  /** The people kept on the sheet, in the order they were added. */
  people: Person[];
  /** Everyone's claimed added up (corrections left out), two decimals. */
  claimedTotal: string;
  /** The rates in force on the sheet's today, in grade order; a grade not listed has none in force. */
  rates: Rate[];
  /** Everyone's due-total added up, skipping n/a, two decimals; with three or more figures the highest and lowest are left out. */
  dueTotal: string;
  /** Every rate set on the sheet, by grade then from-date (no from-date first). */
  rateHistory: Rate[];
  /** The sheet's periods, in from-date order. */
  periods: Period[];
  /** The roles assigned on the sheet, by user name. */
  roles: Role[];
  // The dated settings below (clerk limit, floor, terms, grades' terms, late percent, cap) are those in force on
  // the sheet's today.
  /** The most a clerk may settle a claim's due at, two decimals; null for no limit. */
  clerkLimit: string | null;
  /** The least a claim's live due is, two decimals (1.00 unless changed). */
  floor: string;
  /** Days after its date a claim is due by (14 unless changed). */
  terms: number;
  /** The terms set for grades, by grade; a grade left out uses the sheet's terms. */
  gradeTerms: Partial<Record<Grade, number>>;
  /** The grace days in force for grades on the sheet's today, by grade; a grade left out has none. */
  gradeGrace?: Partial<Record<Grade, number>>;
  /** The grades' own proof thresholds in force on the sheet's today (two decimals), by grade; a grade left out
   *  uses the sheet's. */
  gradeProofThreshold?: Partial<Record<Grade, string>>;
  /** The grades' own clerk limits in force on the sheet's today (two decimals), by grade; a grade left out
   *  uses the sheet's. */
  gradeClerkLimit?: Partial<Record<Grade, string>>;
  /** For every tag ever used on the sheet, the due of the counting claims carrying it (two decimals). */
  tagTotals?: Record<string, string>;
  /** For every month (yyyy-mm) any claim is dated in, the due of the counting claims dated in it (two decimals). */
  monthTotals?: Record<string, string>;
  /** For each month (yyyy-mm) of the sheet's today's calendar year, each grade's rate in force on its first day (two
   *  decimals), by grade; a grade left out has none in force that day. */
  rateCalendar?: Record<string, Partial<Record<Grade, string>>>;
  /** The number of the sheet's last bulk settle batch; null when there has been none. */
  lastBatch?: string | null;
  /** Everyone's overdue count added up. */
  overdueCount: number;
  /** Everyone's overdue-total added up, two decimals; with three or more people the highest and lowest are left out. */
  overdueTotal: string;
  /** Everyone's settled-total added up (not trimmed), two decimals. */
  settledTotal: string;
  /** Everyone's open-total added up (not trimmed), two decimals. */
  openTotal: string;
  /** The people's aged0to30 added up (not trimmed), two decimals. */
  aged0to30?: string;
  /** The people's aged31to60 added up (not trimmed), two decimals. */
  aged31to60?: string;
  /** The people's aged61 added up (not trimmed), two decimals. */
  aged61?: string;
  /** The sheet's void reasons, in the order they were added: while any, a void needs one of them. */
  voidReasons?: string[];
  /** The sheet's claim templates, by name: a claim made from one copies its amount and note at that moment. */
  templates?: ClaimTemplate[];
  /** The sheet's pools, in the order they were added. */
  pools?: Pool[];
  /** The sheet's crews, in the order they were added. */
  crews?: Crew[];
  /** Per void reason on the list, the count of VOID claims voided with it. */
  voidReasonCounts?: Record<string, number>;
  /** The sheet's holidays (yyyy-mm-dd), in date order: business days skip them when a claim's due-by is fixed. */
  holidays: string[];
  /** The sheet's notes, newest first: the sheet's today when each was added, its user and its text. */
  notes?: SheetNote[];
  /** The late percent, two decimals (0.00 unless changed): an overdue claim's due gains it of its figure plus the charges before every full 30 days (compounding). */
  latePct: string;
  /** The policy date (yyyy-mm-dd), null when blank (the sheet's today): a claim dated before it rounds half up,
   *  one dated on or after it half to even. */
  policyDate: string | null;
  /** The entry date (yyyy-mm-dd), null when off: while set, the default date of a new claim instead of the sheet's
   *  today. */
  entryDate: string | null;
  /** The date (yyyy-mm-dd) from which claims opened are numbered within their period; null when off. */
  periodNumberingFrom: string | null;
  /** The most a person's due-total is, two decimals; null for no cap. */
  cap: string | null;
  /** The due above which a claim needs a proof to be settled or approved (in force on the claim's date), two
   *  decimals; null for none. */
  proofThreshold: string | null;
  /** The due above which a claim cannot be opened with an empty note (in force on the claim's date), two
   *  decimals; null for none. */
  noteThreshold?: string | null;
  /** The due above which a claim goes to REVIEW when opened (in force on the claim's date), two decimals; null for
   *  none. Shown as in force on the sheet's today. */
  reviewThreshold?: string | null;
  /** The roles (comma separated) set for each action of the permission matrix; an action on its standing rule is left out. */
  permissions?: Record<string, string>;
  /** The grace days (not dated); null when off. */
  graceDays?: number | null;
  /** The escalation gap in days (not dated); null when off. */
  escalateAfter?: number | null;
  /** The mid score threshold (not dated, whole number); null when blank. */
  scoreMid?: number | null;
  /** The high score threshold (not dated, whole number); null when blank. */
  scoreHigh?: number | null;
  /** The score log switch (not dated): true while on. */
  scoreLog?: boolean;
  /** The review SLA in days (not dated); null for none. */
  reviewSla?: number | null;
  maxOpen?: number | null;
  /** How many claims are review-late. */
  reviewLateCount?: number;
  /** The pending SLA in days (not dated); null for none. */
  pendingSla?: number | null;
  /** How many claims are pending-late. */
  pendingLateCount?: number;
  /** The pot (not dated), two decimals; null when none. */
  pot?: string | null;
  /** The alert threshold (not dated), two decimals; null when off. */
  alertThreshold?: string | null;
  /** The rounding mode in force on the sheet's today (half-up or half-even), blank for none (the policy date decides). */
  rounding?: string;
  /** Everyone's due-total added up (n/a skipped), not trimmed, two decimals. */
  classicDueTotal?: string;
  /** The month (1 to 12, not dated) a fiscal year starts in; 1 unless set. */
  fiscalStartMonth?: number;
  /** The proof kinds (comma separated, not dated) a claim above the proof threshold needs one of each of; null when none. */
  proofKinds?: string | null;
  /** The id of the parent sheet (not dated); null when none. */
  parent?: string | null;
  /** The default grade (not dated) a quick-added person, or an import line with a blank grade, gets; null when unset (A). */
  defaultGrade?: string | null;
  /** People count over the sheet and all its descendants, people whose names or aliases match counted once. */
  consolidatedPeopleCount?: number;
  /** Due-totals of all the people of the tree added up, trimmed once over the whole tree, two decimals. */
  consolidatedDueTotal?: string;
  /** Overdue-totals of all the people of the tree added up, trimmed once over the whole tree, two decimals. */
  consolidatedOverdueTotal?: string;
  /** Settled-totals of all the people of the tree added up, trimmed once over the whole tree, two decimals. */
  consolidatedSettledTotal?: string;
  /** Open-totals of all the people of the tree added up, trimmed once over the whole tree, two decimals. */
  consolidatedOpenTotal?: string;
  /** Cut totals of all the people of the tree added up, trimmed once over the whole tree, two decimals. */
  consolidatedCutTotal?: string;
  /** The current policy version: how many changes to the policy settings have been made (0 with none). */
  policyVersion?: number;
  /** The policy versions, oldest first: each its number, from-date (or start), the setting it changed and its value,
   *  and how many claims it is the policy version of. */
  policyVersions?: PolicyVersion[];
  /** Everyone's cut total added up, the single highest and lowest left out when three or more, two decimals. */
  cutTotal?: string;
  /** Per grade, the due-totals of the people on it (retired left out) added up over the sheet and its descendants. */
  consolidatedGradeDueTotals?: Record<string, string>;
  /** Per claim status, the count of claims in it over the sheet and its descendants. */
  consolidatedStatusCounts?: Record<string, number>;
  /** The count of overdue claims that count over the sheet and its descendants. */
  consolidatedOverdueCount?: number;
  /** The grades retired on the sheet: kept by the people on them, chosen for no one else. */
  retiredGrades?: string[];
  /** The sheet's grades: A, B and C, then those added to it in the order they were added. */
  grades?: string[];
  /** The sheet's plans, in the order they were added. */
  plans?: Plan[];
  /** The users watching each person, by person id, in the order they started watching; a person no one watches is
   *  left out. */
  watchers?: Record<string, string[]>;
  /** The delegations of the steward role made on the sheet, in the order they were made. */
  delegations?: Delegation[];
  /** Archived by a steward: everything stays visible, every change is refused. */
  archived?: boolean;
}

/** A steward's delegation of the steward role to a user, from a date to a date (yyyy-MM-dd, inclusive). */
export interface Delegation {
  user: string;
  by: string;
  from: string;
  to: string;
}

// Who is signed in and which sheet is active. Signing in is by name only (no password).
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  /** The signed-in user's locale, saved per user: under de figures are shown as 1.234,56. */
  readonly locale = signal<Locale>('en');
  /** The sheet shown. Set it with what the server sent: while a preview date is set on this screen, the sheet is
   *  re-read with that date standing in for its today and that view is shown instead (its today stays the real one). */
  readonly sheet: WritableSignal<Sheet | null> = this.previewing(signal<Sheet | null>(null));
  /** The active sheet's grades: A, B and C, then those added to it (A, B and C while no sheet is loaded). */
  readonly grades = computed<readonly Grade[]>(() => this.sheet()?.grades ?? GRADES);
  /** The preview date per user name; belongs to the signed-in user's screen. */
  private readonly previewByUser = signal<Readonly<Record<string, string>>>({});
  /** The signed-in user's preview date (yyyy-MM-dd), or null when none: every figure on the screen is then worked
   *  out as if the sheet's today were that date, over its current records; every change still uses the real today. */
  readonly preview = computed(() => {
    const u = this.user();
    return u ? this.previewByUser()[u] ?? null : null;
  });
  /** The preview date per user name whose figures are on the screen: set only once the preview view is shown, so
   *  what is read off the screen (an export) while it shows is already in preview figures. */
  private readonly shownPreviewByUser = signal<Readonly<Record<string, string>>>({});
  /** The signed-in user's preview date as the screen's figures show it, or null when none. */
  readonly shownPreview = computed(() => {
    const u = this.user();
    return u ? this.shownPreviewByUser()[u] ?? null : null;
  });
  /** Counts the sheets set, so only the latest one's preview is shown. */
  private previewSeq = 0;
  /** Settles once the latest sheet set is shown (its preview view read, when a preview date is on). */
  private previewShown: Promise<void> = Promise.resolve();
  /** The active sheet's today: use this, never the real clock, for dates and date defaults. */
  readonly today = computed(() => this.sheet()?.today ?? null);
  /** Whether retired people are listed: off when the screen is first opened, kept as it is by loading a sheet. */
  readonly showRetired = signal(false);
  /** The people-list columns switched off, per user name; belongs to the user's screen. */
  private readonly hiddenColumnsByUser = signal<Readonly<Record<string, readonly string[]>>>({});
  /** The people-list columns the signed-in user has switched off. */
  readonly hiddenColumns = computed(() => {
    const u = this.user();
    return new Set(u ? this.hiddenColumnsByUser()[u] ?? this.storedHiddenColumns(u) : []);
  });

  /** Switch a people-list column on or off for the signed-in user. */
  setColumnShown(key: string, shown: boolean): void {
    const u = this.user();
    if (!u) return;
    const next = new Set(this.hiddenColumns());
    if (shown) next.delete(key);
    else next.add(key);
    const list = [...next];
    this.hiddenColumnsByUser.update((m) => ({ ...m, [u]: list }));
    try {
      globalThis.localStorage?.setItem('hidden-columns:' + u, JSON.stringify(list));
    } catch {
      /* storage unavailable: kept for this screen only */
    }
  }

  private storedHiddenColumns(user: string): readonly string[] {
    try {
      const raw = globalThis.localStorage?.getItem('hidden-columns:' + user);
      const parsed: unknown = raw ? JSON.parse(raw) : [];
      return Array.isArray(parsed) ? parsed.filter((x): x is string => typeof x === 'string') : [];
    } catch {
      return [];
    }
  }
  /** The date (yyyy-MM-dd) this screen shows the sheet as of, or null for the sheet as it is now. It belongs to this
   *  screen alone, is kept by loading a sheet, and while it is set every change is refused. */
  readonly asOf = signal<string | null>(null);
  /** The ids of the claims selected (ticked) for a bulk action; emptied when a sheet is loaded. */
  readonly selectedClaims = signal<ReadonlySet<number>>(new Set());
  /** The ids of the people selected (ticked) for a bulk action; emptied when a sheet is loaded. */
  readonly selectedPeople = signal<ReadonlySet<number>>(new Set());

  signIn(name: string): boolean {
    const trimmed = name.trim();
    if (!trimmed) return false;
    this.user.set(trimmed);
    this.locale.set('en');
    void this.loadLocale();
    return true;
  }

  /** Re-read the signed-in user's locale from the store (en when never chosen). */
  async loadLocale(): Promise<void> {
    const user = this.user();
    if (user === null) return;
    try {
      const r = await firstValueFrom(this.http.get<{ locale: Locale }>('/api/users/locale', this.byUser()));
      if (this.user() === user) this.locale.set(r.locale === 'de' ? 'de' : 'en');
    } catch {
      /* keep the locale shown */
    }
  }

  /** Save the signed-in user's locale. Rejects with a message. */
  async setLocale(locale: string): Promise<void> {
    try {
      const r = await firstValueFrom(this.http.put<{ locale: Locale }>('/api/users/locale', { locale }, this.byUser()));
      this.locale.set(r.locale === 'de' ? 'de' : 'en');
    } catch (e) {
      throw new Error(errorMessage(e, 'The locale could not be saved.'));
    }
  }

  /** Load a sheet by id; a sheet never loaded before starts empty. Rejects with a message. */
  async loadSheet(id: string): Promise<void> {
    const trimmed = id.trim();
    if (!trimmed) throw new Error('Enter a sheet id.');
    try {
      let sheet = await firstValueFrom(
        this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(trimmed)}`, null),
      );
      const asOf = this.asOf();
      if (asOf !== null) {
        sheet = await firstValueFrom(
          this.http.get<Sheet>(`/api/sheets/${encodeURIComponent(trimmed)}/as-of`, { params: { date: asOf } }),
        );
      }
      await this.loadLocale();
      this.sheet.set(sheet);
      this.selectedClaims.set(new Set());
      this.selectedPeople.set(new Set());
    } catch (e) {
      throw new Error(errorMessage(e, 'The sheet could not be loaded.'));
    }
  }

  /** Read another sheet by id without loading or creating it; null when no sheet has that id. Rejects with a message. */
  async peekSheet(id: string): Promise<Sheet | null> {
    const trimmed = id.trim();
    if (!trimmed) throw new Error('Enter a sheet id.');
    try {
      const r = await firstValueFrom(
        this.http.get<{ sheet: Sheet | null }>(`/api/sheets/${encodeURIComponent(trimmed)}/peek`),
      );
      return r.sheet ?? null;
    } catch (e) {
      throw new Error(errorMessage(e, 'The sheet could not be read.'));
    }
  }

  /** Show the active sheet as it stood at the end of a date (yyyy-MM-dd), on this screen only. Rejects with a
   *  message and leaves the screen as it was when the date is not one or the sheet cannot be read. */
  async setAsOf(date: string): Promise<void> {
    const sheet = this.requireSheet();
    const trimmed = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) throw new Error('Enter an as-of date as yyyy-mm-dd.');
    try {
      const shown = await firstValueFrom(
        this.http.get<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/as-of`, { params: { date: trimmed } }),
      );
      this.asOf.set(trimmed);
      if (this.sheet()?.id === shown.id) this.sheet.set(shown);
      this.selectedClaims.set(new Set());
      this.selectedPeople.set(new Set());
    } catch (e) {
      throw new Error(errorMessage(e, 'The sheet could not be shown as of that date.'));
    }
  }

  /** The active sheet's activity: one line "<user> <EVENT> <count>" per user and event of its audit lines, sorted by
   *  user then event. Reads the file; records nothing. Rejects with a message. */
  async activityLines(): Promise<string[]> {
    const sheet = this.requireSheet();
    try {
      const activity = await firstValueFrom(
        this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/activity`),
      );
      return activity.lines;
    } catch (e) {
      throw new Error(errorMessage(e, 'The activity could not be read.'));
    }
  }

  /** The active sheet's audit lines exactly as the audit file holds them, newest first; with a name, only the lines
   *  about that person. Reads the file; records nothing. Rejects with a message. */
  async auditLines(name: string): Promise<string[]> {
    const sheet = this.requireSheet();
    try {
      const view = await firstValueFrom(
        this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/audit`, {
          params: { name: name.trim() },
        }),
      );
      return view.lines;
    } catch (e) {
      throw new Error(errorMessage(e, 'The audit could not be read.'));
    }
  }

  /** Search the active sheet and every other sheet of its tree for people whose name or an alias contains the text
   *  (case ignored): one line each as "sheet name due-total", this sheet's first. Rejects with a message. */
  async searchTree(text: string): Promise<string[]> {
    const sheet = this.requireSheet();
    try {
      const found = await firstValueFrom(
        this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/search`, {
          params: { text },
        }),
      );
      return found.lines;
    } catch (e) {
      throw new Error(errorMessage(e, 'The search could not be run.'));
    }
  }

  /** The people of the active sheet's whole tree, one row each as [sheet, name, grade, due-total]: this sheet's
   *  first in list order, then the other sheets' by sheet id. Rejects with a message. */
  async treePeople(): Promise<string[][]> {
    const sheet = this.requireSheet();
    try {
      const found = await firstValueFrom(
        this.http.get<{ rows: string[][] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/tree-people`),
      );
      return found.rows;
    } catch (e) {
      throw new Error(errorMessage(e, 'The tree could not be exported.'));
    }
  }

  /** Wraps the shown-sheet signal so that a sheet set while a preview date is on is swapped for its preview view. */
  private previewing(inner: WritableSignal<Sheet | null>): WritableSignal<Sheet | null> {
    const setRaw = inner.set.bind(inner);
    inner.set = (value: Sheet | null) => {
      const seq = ++this.previewSeq;
      const date = this.preview();
      if (value === null || date === null || this.asOf() !== null) {
        this.previewShown = Promise.resolve();
        setRaw(value);
        return;
      }
      // a different sheet shows at once; the same one keeps its figures until its preview view is read
      if (inner()?.id !== value.id) setRaw(value);
      this.previewShown = this.readPreview(value, date).then(
        (shown) => {
          if (seq === this.previewSeq) setRaw(shown);
        },
        () => {
          if (seq === this.previewSeq) setRaw(value);
        },
      );
    };
    return inner;
  }

  /** The sheet as it would show were its today the date given, over its current records; its today stays the real
   *  one, which every change uses. */
  private async readPreview(sheet: Sheet, date: string): Promise<Sheet> {
    const shown = await firstValueFrom(
      this.http.get<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/preview`, { params: { date } }),
    );
    return { ...shown, today: sheet.today };
  }

  /** Set the signed-in user's preview date (yyyy-MM-dd) on this screen. Rejects with a message and leaves the screen
   *  as it was when the date is not one or the sheet cannot be read. */
  async setPreview(date: string): Promise<void> {
    const sheet = this.requireSheet();
    const user = this.user();
    if (!user) throw new Error('Sign in first.');
    const trimmed = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) throw new Error('Enter a preview date as yyyy-mm-dd.');
    try {
      await firstValueFrom(
        this.http.get<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/preview`, { params: { date: trimmed } }),
      );
    } catch (e) {
      throw new Error(errorMessage(e, 'The sheet could not be previewed at that date.'));
    }
    this.previewByUser.update((m) => ({ ...m, [user]: trimmed }));
    await this.loadSheet(sheet.id);
    await this.previewShown;
    this.shownPreviewByUser.update((m) => ({ ...m, [user]: trimmed }));
  }

  /** Clear the signed-in user's preview date: the sheet shows as at its today again. */
  async clearPreview(): Promise<void> {
    const sheet = this.requireSheet();
    const user = this.user();
    if (!user) return;
    this.previewByUser.update((m) => {
      const next = { ...m };
      delete next[user];
      return next;
    });
    await this.loadSheet(sheet.id);
    await this.previewShown;
    this.shownPreviewByUser.update((m) => {
      const next = { ...m };
      delete next[user];
      return next;
    });
  }

  /** Show the active sheet as it is now again. */
  async clearAsOf(): Promise<void> {
    const sheet = this.requireSheet();
    this.asOf.set(null);
    await this.loadSheet(sheet.id);
  }

  /** Change the active sheet's today. Rejects with a message and changes nothing when refused. */
  async setToday(date: string): Promise<void> {
    const sheet = this.sheet();
    if (!sheet) throw new Error('Load a sheet first.');
    const trimmed = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(trimmed)) throw new Error('Enter a date as yyyy-mm-dd.');
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/today`, { today: trimmed }, this.byUser()),
      );
      if (this.sheet()?.id === updated.id) this.sheet.set(updated);
    } catch (e) {
      throw new Error(errorMessage(e, 'The date could not be changed.'));
    }
  }

  /** Archive the active sheet (a steward only). Rejects with a message and changes nothing when refused. */
  async archive(): Promise<void> {
    const sheet = this.requireSheet();
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/archive`, null, this.byUser()),
      );
      if (this.sheet()?.id === updated.id) this.sheet.set(updated);
    } catch (e) {
      throw new Error(errorMessage(e, 'The sheet could not be archived.'));
    }
  }

  /** Clone the active sheet to another, never used, id (a steward only). Rejects with a message and changes nothing
   *  when refused. */
  async cloneSheet(toSheet: string): Promise<void> {
    const sheet = this.requireSheet();
    const to = toSheet.trim();
    if (!to) throw new Error('Enter the id of the sheet to clone to.');
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/clone`, { toSheet: to }, this.byUser()),
      );
      if (this.sheet()?.id === updated.id) this.sheet.set(updated);
    } catch (e) {
      throw new Error(errorMessage(e, 'The sheet could not be cloned.'));
    }
  }

  /** Add a person to the active sheet. Rejects with a message and changes nothing when refused. */
  async addPerson(name: string, grade: string, terms = '', contact = '', tags = ''): Promise<void> {
    const sheet = this.requireSheet();
    checkPerson(name, grade, this.grades());
    terms = checkTerms(terms);
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people`, { name, grade, terms, contact, tags }, this.byUser()),
      'The person could not be added.',
    );
  }

  /**
   * Change a person of the active sheet, as loaded at `version`, recording the grade from `gradeFrom` (blank: the
   * sheet's today; nothing is recorded when the grade is unchanged and the date blank), and the terms from `termsFrom`
   * (blank: from the beginning of time). Rejects with a message and changes nothing when
   * refused; when someone else saved the person meanwhile, re-reads the sheet and rejects with a ConflictError.
   */
  async updatePerson(id: number, name: string, grade: string, gradeFrom: string, version: number, terms = '', contact = '', tags = '', termsFrom = ''): Promise<void> {
    const sheet = this.requireSheet();
    checkPerson(name, grade, this.grades());
    terms = checkTerms(terms);
    const from = gradeFrom.trim();
    if (from && !/^\d{4}-\d{2}-\d{2}$/.test(from)) throw new Error('Enter a grade from-date as yyyy-mm-dd.');
    termsFrom = termsFrom.trim();
    if (termsFrom && !/^\d{4}-\d{2}-\d{2}$/.test(termsFrom)) throw new Error('Enter a terms from-date as yyyy-mm-dd.');
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${id}`, { name, grade, version, gradeFrom: from, terms, contact, tags, termsFrom },
          this.byUser()),
      );
      if (this.sheet()?.id === updated.id) this.sheet.set(updated);
    } catch (e) {
      const message = errorMessage(e, 'The person could not be saved.');
      if (e instanceof HttpErrorResponse && e.status === 409) {
        await this.loadSheet(sheet.id).catch(() => undefined);
        throw new ConflictError(message);
      }
      if (e instanceof HttpErrorResponse && e.status >= 400 && e.status < 500) {
        // a refused edit closes the editor: re-read the sheet so the next edit starts from what is stored now
        await this.loadSheet(sheet.id).catch(() => undefined);
      }
      throw new Error(message);
    }
  }

  /** Take a person's statement on the active sheet, now or as of a date (yyyy-MM-dd; blank: now). Rejects with a
   *  message and changes nothing when refused. */
  async takeStatement(personId: number, asOf = ''): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/statement`,
        { asOf: asOf.trim() },
        this.byUser()),
      'The statement could not be taken.',
    );
  }

  /** Cancel a person's last statement on the active sheet. Rejects with a message and changes nothing when refused. */
  async cancelStatement(personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.delete<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/statement`,
        this.byUser()),
      'The statement could not be cancelled.',
    );
  }

  /** Retire a person of the active sheet from a date (blank: the sheet's today). Rejects with a message when refused. */
  async retirePerson(personId: number, from: string): Promise<void> {
    const sheet = this.requireSheet();
    const date = from.trim();
    if (date && !/^\d{4}-\d{2}-\d{2}$/.test(date)) throw new Error('Enter a retirement date as yyyy-mm-dd.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/retire`, { from: date },
        this.byUser()),
      'The person could not be retired.',
    );
  }

  /** Unretire a retired person of the active sheet on the sheet's today. Rejects with a message when refused. */
  async unretirePerson(personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/unretire`, {},
        this.byUser()),
      'The person could not be unretired.',
    );
  }

  /** Move a person of the active sheet up or down the list, swapping them with their neighbour. Rejects with a
   *  message when refused (the top person moving up, the bottom one down). */
  async movePerson(personId: number, direction: 'up' | 'down'): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/move`, { direction },
        this.byUser()),
      'The person could not be moved.',
    );
  }

  /** Merge a person of the active sheet into another (by id). Rejects with a message when refused. */
  async mergePerson(personId: number, intoId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/merge`, { intoId },
        this.byUser()),
      'The person could not be merged.',
    );
  }

  /** Undo the last merge into a person of the active sheet: the person merged into them is back. Rejects with a
   *  message when refused (not the steward who merged, a later day, no merge to undo). */
  async undoMerge(personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/merge-undo`, {},
        this.byUser()),
      'The merge could not be undone.',
    );
  }

  /** Transfer a person of the active sheet to another sheet (by id). Rejects with a message when refused. */
  async transferPerson(personId: number, toSheet: string): Promise<void> {
    const sheet = this.requireSheet();
    const to = toSheet.trim();
    if (!to) throw new Error('Enter the id of the sheet to transfer to.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/transfer`, { toSheet: to },
        this.byUser()),
      'The person could not be transferred.',
    );
  }

  /** Undo the transfer that brought a person to the active sheet. Rejects with a message when refused. */
  async undoTransfer(personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/transfer-undo`, {},
        this.byUser()),
      'The transfer could not be undone.',
    );
  }

  /** Add a hold to a person of the active sheet: from `from` (blank: the sheet's today) to `to` (blank: no end).
   *  Rejects with a message when refused. */
  async holdPerson(personId: number, from: string, to: string): Promise<void> {
    const sheet = this.requireSheet();
    if (from && !/^\d{4}-\d{2}-\d{2}$/.test(from)) throw new Error("Enter a hold's from-date as yyyy-mm-dd.");
    if (to && !/^\d{4}-\d{2}-\d{2}$/.test(to)) throw new Error("Enter a hold's to-date as yyyy-mm-dd.");
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/hold`, { from, to },
        this.byUser()),
      'The person could not be put on hold.',
    );
  }

  /** Flag a person of the active sheet with a reason until a date (a steward only). Rejects with a message when refused. */
  async flagPerson(personId: number, reason: string, until: string): Promise<void> {
    const sheet = this.requireSheet();
    if (!reason.trim()) throw new Error('Enter a reason for the flag.');
    if (until && !/^\d{4}-\d{2}-\d{2}$/.test(until)) throw new Error("Enter a flag's until-date as yyyy-mm-dd.");
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/flag`, { reason, until },
        this.byUser()),
      'The person could not be flagged.',
    );
  }

  /** Set the approver of a person of the active sheet (blank clears it). Rejects with a message when refused. */
  async setApprover(personId: number, user: string): Promise<void> {
    const sheet = this.requireSheet();
    if (/\s/.test(user.trim())) throw new Error('Enter an approver as a single user name.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/approver`, { user },
        this.byUser()),
      'The approver could not be set.',
    );
  }

  /** Whether the signed-in user (ignoring case) watches a person of the active sheet. */
  isWatching(personId: number): boolean {
    const me = (this.user() ?? '').trim().toLowerCase();
    const list = this.sheet()?.watchers?.[String(personId)] ?? [];
    return !!me && list.some((u) => u.toLowerCase() === me);
  }

  /** Start or stop watching a person of the active sheet as the signed-in user. Rejects with a message when refused. */
  async toggleWatch(personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/watch`, {}, this.byUser()),
      'The watch could not be changed.',
    );
  }

  /** Give a person of the active sheet an alias. Rejects with a message when refused. */
  async addAlias(personId: number, alias: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/aliases`, { alias },
        this.byUser()),
      'The alias could not be added.',
    );
  }

  /** Name another person of the active sheet as a patron of a person. Rejects with a message when refused. */
  async addPatron(personId: number, patronId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/patrons`, { patronId },
        this.byUser()),
      'The patron could not be added.',
    );
  }

  /** Add a plan to a person of the active sheet. Rejects with a message and changes nothing when refused. */
  async addPlan(personId: number, plan: PlanInput): Promise<void> {
    const sheet = this.requireSheet();
    const body = { amount: plan.amount.trim(), start: plan.start.trim(), every: plan.every.trim(), day: plan.day.trim(),
      end: plan.end.trim(), sheet: plan.sheet.trim() };
    if (!/^\d{1,12}(\.\d{1,2})?$/.test(body.amount)) throw new Error('An amount must be a number with at most two decimals.');
    if (body.start && !/^\d{4}-\d{2}-\d{2}$/.test(body.start)) throw new Error('Enter a start date as yyyy-mm-dd.');
    if (!/^\d{4}-\d{2}-\d{2}$/.test(body.end)) throw new Error('Enter an end date as yyyy-mm-dd.');
    if (body.day) {
      if (body.every) throw new Error('Enter either every N days or a day of the month, not both.');
      if (!/^\d{1,2}$/.test(body.day) || Number(body.day) < 1 || Number(body.day) > 31) {
        throw new Error('The day of the month must be a whole number from 1 to 31.');
      }
    } else if (!/^\d+$/.test(body.every) || Number(body.every) < 1) {
      throw new Error('Every must be a whole number of days, at least 1.');
    }
    if (body.end < (body.start || sheet.today)) throw new Error('The end date cannot be before the start date.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/plans`, body, this.byUser()),
      'The plan could not be added.',
    );
  }

  /** Change a plan's amount on the sheet's today: claims generated from then on take it. Rejects with a message
   *  and changes nothing when refused. */
  async changePlanAmount(planId: number, amount: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/plans/${planId}/amount`,
        { amount: amount.trim() }, this.byUser()),
      'The plan amount could not be changed.',
    );
  }

  /** Pause (true) or resume (false) a plan of the active sheet on the sheet's today. Rejects with a message when
   *  refused: pausing a paused plan or resuming a running one. */
  async pausePlan(planId: number, pause: boolean): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/plans/${planId}/${pause ? 'pause' : 'resume'}`,
        null, this.byUser()),
      pause ? 'The plan could not be paused.' : 'The plan could not be resumed.',
    );
  }

  /**
   * Make, for every plan on the active sheet, a DRAFT claim for each plan date up to its end and the sheet's today
   * that has none yet. Resolves with how many were made; rejects with a message when refused.
   */
  async generatePlans(): Promise<number> {
    const sheet = this.requireSheet();
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/plans/generate`, {}, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      return result.made;
    } catch (e) {
      throw new Error(errorMessage(e, 'The plans could not be generated.'));
    }
  }

  /** Add a claim to a person of the active sheet. Rejects with a message and changes nothing when refused. */
  async addClaim(personId: number, claim: ClaimInput): Promise<void> {
    const sheet = this.requireSheet();
    const body = checkClaim(claim);
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/claims`, body, this.byUser()),
      'The claim could not be added.',
    );
  }

  /**
   * Quick-add a DRAFT claim of `amount`, dated the sheet's today with an empty note, to the person named `name`,
   * adding them with grade A when not on the sheet. One change: rejects with a message and changes nothing when
   * refused.
   */
  async quickAdd(name: string, amount: string): Promise<void> {
    const sheet = this.requireSheet();
    checkPerson(name, 'A');
    const body = checkClaim({ amount, date: '', note: '', corrects: '' });
    if (body.amount.startsWith('-')) throw new Error('An amount must be 0.00 or more with at most two decimals.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/quick-add`,
        { name: name.trim(), amount: body.amount }, this.byUser()),
      'The claim could not be added.',
    );
  }

  /**
   * Paste claims: lines of `name,amount,date,note`, each opened by the signed-in user: a line matching a DRAFT of the
   * named person (by date and note) updates and opens it, the others add a claim and open it. One change: resolves
   * with how many lines went through, or rejects with a message and changes nothing when any line is refused.
   */
  async pasteClaims(text: string): Promise<number> {
    const sheet = this.requireSheet();
    const lines = text.split(/\r?\n|\r/).filter((l) => l.trim() !== '').length;
    if (lines === 0) throw new Error('Paste at least one line of name,amount,date,note.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/paste-claims`, { text }, this.byUser()),
      'The claims could not be added.',
    );
    return lines;
  }

  /**
   * Import people: lines of `name,grade,terms,contact` (terms and contact may be blank or absent), each checked by the
   * person form's rules; a line naming a person of the sheet (by name or alias) updates them, the others are added, in
   * order. One change: resolves with how many were added and how many updated, or rejects with a message and changes
   * nothing when any line is refused.
   */
  async importPeople(text: string): Promise<{ added: number; updated: number }> {
    const sheet = this.requireSheet();
    if (text.split(/\r?\n|\r/).every((l) => l.trim() === '')) {
      throw new Error('Paste at least one line of name,grade,terms,contact.');
    }
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; added: number; updated: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/import-people`, { text }, this.byUser()),
      );
      if (this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      return { added: result.added, updated: result.updated };
    } catch (e) {
      throw new Error(errorMessage(e, 'The people could not be imported.'));
    }
  }

  /** Change a claim of the active sheet. Rejects with a message and changes nothing when refused. */
  async updateClaim(claimId: number, claim: ClaimInput): Promise<void> {
    const sheet = this.requireSheet();
    const body = checkClaim(claim);
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}`, body, this.byUser()),
      'The claim could not be saved.',
    );
  }

  /** Lock a claim of the active sheet for the signed-in user, who is opening its editor. Rejects with a message and
   *  takes no lock when refused (the claim cannot be edited, or another user has it locked). */
  async lockClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/lock`, null, this.byUser()),
      'The claim could not be edited.',
    );
  }

  /** Release the signed-in user's lock on a claim of the active sheet (its editor was cancelled). */
  async unlockClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/unlock`, null, this.byUser()),
      'The claim could not be released.',
    );
  }

  /** Tick or untick a claim for a bulk action. */
  selectClaim(claimId: number, selected: boolean): void {
    this.selectedClaims.update((ids) => {
      const next = new Set(ids);
      if (selected) next.add(claimId);
      else next.delete(claimId);
      return next;
    });
  }

  /** Tick or untick a person for a bulk action. */
  selectPerson(personId: number, selected: boolean): void {
    this.selectedPeople.update((ids) => {
      const next = new Set(ids);
      if (selected) next.add(personId);
      else next.delete(personId);
      return next;
    });
  }

  /**
   * Give the selected people of the active sheet a grade together from a date (blank: the sheet's today), in list
   * order, each exactly as the person form would. Resolves with how many were changed, and clears the selection.
   * Rejects with a message, changing nothing, when refused.
   */
  async bulkGrade(grade: string, from: string): Promise<number> {
    const sheet = this.requireSheet();
    const personIds = [...this.selectedPeople()];
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; graded: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/bulk-grade`,
          { personIds, grade, from: from.trim() }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      this.selectedPeople.set(new Set());
      return result.graded;
    } catch (e) {
      throw new Error(errorMessage(e, 'The grades could not be set.'));
    }
  }

  /**
   * Retire the selected people of the active sheet together from a date (blank: the sheet's today), in list order,
   * each exactly as the row's retire would. Resolves with how many were retired, and clears the selection. Rejects
   * with a message, changing nothing, when refused.
   */
  async bulkRetire(from: string): Promise<number> {
    const sheet = this.requireSheet();
    const personIds = [...this.selectedPeople()];
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; retired: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/bulk-retire`,
          { personIds, from: from.trim() }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      this.selectedPeople.set(new Set());
      return result.retired;
    } catch (e) {
      throw new Error(errorMessage(e, 'The people could not be retired.'));
    }
  }

  /**
   * Hold the selected people of the active sheet together from a date (blank: the sheet's today) to an optional
   * to-date (blank: no end), in list order, each exactly as the row's hold would. Resolves with how many were held,
   * and clears the selection. Rejects with a message, changing nothing, when refused.
   */
  async bulkHold(from: string, to: string): Promise<number> {
    const sheet = this.requireSheet();
    const personIds = [...this.selectedPeople()];
    from = from.trim();
    to = to.trim();
    if (from && !/^\d{4}-\d{2}-\d{2}$/.test(from)) throw new Error("Enter a hold's from-date as yyyy-mm-dd.");
    if (to && !/^\d{4}-\d{2}-\d{2}$/.test(to)) throw new Error("Enter a hold's to-date as yyyy-mm-dd.");
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; held: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/bulk-hold`,
          { personIds, from, to }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      this.selectedPeople.set(new Set());
      return result.held;
    } catch (e) {
      throw new Error(errorMessage(e, 'The people could not be put on hold.'));
    }
  }

  /**
   * Open the selected claims of the active sheet together, in list order; each that cannot be opened is left as it
   * is. Resolves with how many were opened and refused, and clears the selection. Rejects with a message when the
   * request itself fails.
   */
  async bulkOpen(): Promise<{ opened: number; refused: number }> {
    const sheet = this.requireSheet();
    const claimIds = [...this.selectedClaims()];
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; opened: number; refused: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-open`, { claimIds }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      this.selectedClaims.set(new Set());
      this.selectedPeople.set(new Set());
      return { opened: result.opened, refused: result.refused };
    } catch (e) {
      throw new Error(errorMessage(e, 'The claims could not be opened.'));
    }
  }

  /**
   * Settle the selected claims of the active sheet together by the signed-in user, in list order, each by the rules
   * of settling one claim; a claim that goes to PENDING counts as settled, each that cannot be settled is left as it
   * is. Resolves with how many were settled and refused, and clears the selection. Rejects with a message when the
   * request itself fails.
   */
  async bulkSettle(): Promise<{ settled: number; refused: number }> {
    const sheet = this.requireSheet();
    const claimIds = [...this.selectedClaims()];
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; settled: number; refused: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-settle`, { claimIds }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      this.selectedClaims.set(new Set());
      this.selectedPeople.set(new Set());
      return { settled: result.settled, refused: result.refused };
    } catch (e) {
      throw new Error(errorMessage(e, 'The claims could not be settled.'));
    }
  }

  /**
   * Void the selected claims of the active sheet together, in list order, each exactly as voiding one claim with the
   * given void reason (blank for none); each that cannot be voided is left as it is. Resolves with how many were
   * voided and refused, and clears the selection. Rejects with a message when the request itself fails.
   */
  async bulkVoid(reason: string): Promise<{ voided: number; refused: number }> {
    const sheet = this.requireSheet();
    const claimIds = [...this.selectedClaims()];
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; voided: number; refused: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-void`, { claimIds, reason: reason.trim() },
          this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      this.selectedClaims.set(new Set());
      this.selectedPeople.set(new Set());
      return { voided: result.voided, refused: result.refused };
    } catch (e) {
      throw new Error(errorMessage(e, 'The claims could not be voided.'));
    }
  }

  /**
   * Move the selected claims of the active sheet to a person together, in list order, each by the rules of moving one
   * claim; each that cannot be moved is left as it is. Resolves with how many were moved and refused, and clears the
   * selection. Rejects with a message when no person is chosen or the request itself fails.
   */
  async bulkReassign(personId: number | null): Promise<{ reassigned: number; refused: number }> {
    const sheet = this.requireSheet();
    if (personId === null) throw new Error('Choose the person to move the claims to.');
    const claimIds = [...this.selectedClaims()];
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; reassigned: number; refused: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-reassign`, { claimIds, personId }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      this.selectedClaims.set(new Set());
      this.selectedPeople.set(new Set());
      return { reassigned: result.reassigned, refused: result.refused };
    } catch (e) {
      throw new Error(errorMessage(e, 'The claims could not be moved.'));
    }
  }

  /**
   * Re-date the selected claims of the active sheet together, in list order, each by the rules of re-dating one claim;
   * each that cannot be re-dated is left as it is. Resolves with how many were re-dated and refused, and clears the
   * selection. Rejects with a message when the date is missing or malformed or the request itself fails.
   */
  async bulkRedate(date: string): Promise<{ redated: number; refused: number }> {
    const sheet = this.requireSheet();
    if (!date.trim()) throw new Error('Enter the new date for the selected claims.');
    const claimIds = [...this.selectedClaims()];
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; redated: number; refused: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-redate`, { claimIds, date: date.trim() }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      this.selectedClaims.set(new Set());
      this.selectedPeople.set(new Set());
      return { redated: result.redated, refused: result.refused };
    } catch (e) {
      throw new Error(errorMessage(e, 'The claims could not be re-dated.'));
    }
  }

  /** Open, settle, void, approve, reject (with a reason) or re-settle (a steward, a SETTLED claim) a claim of the active sheet. Rejects with a message and
   *  changes nothing when refused. */
  async changeClaimStatus(claimId: number, action: ClaimAction, reason = '', on = ''): Promise<void> {
    const sheet = this.requireSheet();
    if (action === 'reject' && !reason.trim()) throw new Error('Enter a reason to reject the claim.');
    if (action === 'void' && (sheet.voidReasons ?? []).length && !reason.trim()) {
      throw new Error('Choose a void reason to void the claim.');
    }
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/status`,
        { status: ACTION_STATUS[action], reason: reason.trim(), on: on.trim() || null }, this.byUser()),
      'The claim\'s status could not be changed.',
    );
  }

  /** Defer an OPEN claim of the active sheet until a date after the sheet's today. Rejects with a message and
   *  changes nothing when refused. */
  async deferClaim(claimId: number, until: string): Promise<void> {
    const sheet = this.requireSheet();
    const date = until.trim();
    if (!date) throw new Error('Enter the date to defer the claim until.');
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) throw new Error('Enter the date to defer the claim until as yyyy-mm-dd.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/defer`,
        { until: date }, this.byUser()),
      'The claim could not be deferred.',
    );
  }

  /** Re-date an OPEN or PENDING claim of the active sheet (a steward only). Rejects with a message and changes
   *  nothing when refused. */
  async redateClaim(claimId: number, date: string): Promise<void> {
    const sheet = this.requireSheet();
    const d = date.trim();
    if (!d) throw new Error("Enter the claim's new date.");
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) throw new Error("Enter the claim's new date as yyyy-mm-dd.");
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/date`,
        { date: d }, this.byUser()),
      'The claim could not be re-dated.',
    );
  }

  /** Set the due-by of a DRAFT, OPEN or PENDING claim of the active sheet directly (a steward only); a holiday added
   *  later does not move it. Rejects with a message and changes nothing when refused. */
  async setClaimDueBy(claimId: number, date: string): Promise<void> {
    const sheet = this.requireSheet();
    const d = date.trim();
    if (!d) throw new Error("Enter the claim's new due-by.");
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) throw new Error("Enter the claim's new due-by as yyyy-mm-dd.");
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/due-by`,
        { dueBy: d }, this.byUser()),
      "The claim's due-by could not be set.",
    );
  }

  /** Split an amount (more than 0.00, less than the claim's amount) off an OPEN claim of the active sheet into a new
   *  OPEN claim of the same person. Rejects with a message and changes nothing when refused. */
  async splitClaim(claimId: number, amount: string): Promise<void> {
    const sheet = this.requireSheet();
    const value = amount.trim();
    if (!value) throw new Error('Enter the amount to split off the claim.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/split`,
        { amount: value }, this.byUser()),
      'The claim could not be split.',
    );
  }

  /** Part-settle an OPEN claim of the active sheet: split the amount off it and settle the new claim at once.
   *  Rejects with a message and changes nothing when refused. */
  async settlePartClaim(claimId: number, amount: string): Promise<void> {
    const sheet = this.requireSheet();
    const value = amount.trim();
    if (!value) throw new Error('Enter the amount to settle.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/settle-part`,
        { amount: value }, this.byUser()),
      'The claim could not be part-settled.',
    );
  }

  /** Remind an OPEN or PENDING claim on the sheet's today (once per day). Rejects with a message and changes nothing
   *  when refused. */
  /** A claim's timeline: the audit lines about it, newest first, exactly as the audit file holds them. */
  async claimTimeline(claimId: number): Promise<string[]> {
    const sheet = this.requireSheet();
    try {
      const view = await firstValueFrom(
        this.http.get<{ lines: string[] }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/timeline`,
        ),
      );
      return view.lines;
    } catch (e) {
      throw new Error(errorMessage(e, 'The claim timeline could not be read.'));
    }
  }

  /** Waive the late charge of an OPEN or PENDING claim (a steward only). Rejects with a message when refused. */
  async waiveClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/waive`, null, this.byUser()),
      'The late charge could not be waived.',
    );
  }

  /** Share a claim with another person of the sheet at a share percent. Rejects with a message and changes nothing
   *  when refused (the claim's own person, a person already holding a share, shares over 100.00, a share not above
   *  0.00, or a SETTLED, VOID or DELETED claim). */
  async shareClaim(claimId: number, personId: number | null, share: string): Promise<void> {
    const sheet = this.requireSheet();
    if (personId === null) throw new Error('Choose a person to share with.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/shares`,
        { personId, share: share.trim() }, this.byUser()),
      'The claim could not be shared.',
    );
  }

  /** Hold or release an OPEN or PENDING claim. Rejects with a message when refused. */
  async holdClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/hold`, null, this.byUser()),
      'The claim could not be held or released.',
    );
  }

  /** Assign a REVIEW claim to a user (a steward only). Rejects with a message and changes nothing when refused. */
  async assignReview(claimId: number, user: string): Promise<void> {
    const sheet = this.requireSheet();
    const value = user.trim();
    if (!value) throw new Error('Enter the user to assign the review to.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/review-assign`,
        { user: value }, this.byUser()),
      'The review could not be assigned.',
    );
  }

  async remindClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/remind`, null, this.byUser()),
      'The claim could not be reminded.',
    );
  }

  /** Add a comment to a claim, kept with the user and the sheet's today. Rejects with a message and changes nothing
   *  when refused (a blank comment). */
  async addComment(claimId: number, text: string): Promise<void> {
    const sheet = this.requireSheet();
    const value = text.trim();
    if (!value) throw new Error('Enter a comment.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/comments`,
        { text: value }, this.byUser()),
      'The comment could not be added.',
    );
  }

  /** Add a line (label, quantity, unit amount) to a DRAFT claim: its amount becomes its lines' total. Rejects with a
   *  message and changes nothing when refused. */
  async addClaimLine(claimId: number, label: string, qty: string, unit: string): Promise<void> {
    const sheet = this.requireSheet();
    const value = label.trim();
    if (!value) throw new Error('Enter a label for the line.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/lines`,
        { label: value, qty: qty.trim(), unit: unit.trim() }, this.byUser()),
      'The line could not be added.',
    );
  }

  /** Raise a DRAFT, OPEN or PENDING claim's proofs count by one. Rejects with a message and changes nothing when
   *  refused. */
  async addProof(claimId: number, kind = ''): Promise<void> {
    const sheet = this.requireSheet();
    const k = kind.trim();
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/proof`,
        k === '' ? {} : { kind: k }, this.byUser()),
      'The proof could not be added.',
    );
  }

  /** Move a DRAFT, OPEN or PENDING claim of the active sheet to another person of it (a steward only). Rejects with a
   *  message and changes nothing when refused. */
  async reassignClaim(claimId: number, personId: number | null): Promise<void> {
    const sheet = this.requireSheet();
    if (personId === null) throw new Error('Choose the person to move the claim to.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/person`,
        { personId }, this.byUser()),
      'The claim could not be moved.',
    );
  }

  /**
   * Set a grade's rate from a date (blank: from the beginning) on the active sheet, replacing any rate of that
   * grade and from-date. Rejects with a message and changes nothing when refused.
   */
  async setRate(grade: string, rate: string, from: string, to = ''): Promise<void> {
    const sheet = this.requireSheet();
    const pct = rate.trim();
    const fromDate = from.trim();
    const toDate = to.trim();
    if (!this.grades().includes(grade)) throw new Error("Choose one of the sheet's grades.");
    if (!pct) throw new Error('Enter a rate.');
    if (!/^\d+(\.\d{1,2})?$/.test(pct) || Number(pct) > 100) {
      throw new Error('A rate must be a percent from 0.00 to 100.00 with at most two decimals.');
    }
    if (fromDate && !/^\d{4}-\d{2}-\d{2}$/.test(fromDate)) throw new Error('Enter a from-date as yyyy-mm-dd.');
    if (toDate && !/^\d{4}-\d{2}-\d{2}$/.test(toDate)) throw new Error('Enter a to-date as yyyy-mm-dd.');
    if (fromDate && toDate && toDate < fromDate) throw new Error('A to-date cannot be before the from-date.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/rates`, { grade, rate: pct, from: fromDate, to: toDate },
        this.byUser()),
      'The rate could not be set.',
    );
  }

  /**
   * Withdraw the newest version of a grade's rate from a from-date (null: the rate with no from-date) on the active
   * sheet: the version before it applies again, or with none the rate is gone. A steward only; rejects with a message
   * and changes nothing when refused.
   */
  async withdrawRate(grade: string, from: string | null): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/rates/withdraw`, { grade, from: from ?? '' },
        this.byUser()),
      'The rate could not be withdrawn.',
    );
  }

  /**
   * Import rates: lines of `grade,rate,from,to` (from and to may be blank or absent), each checked by the rate form's
   * rules before any is set; then each is set in order as the form would. Resolves with how many were set, or rejects
   * with a message and changes nothing when any line is refused.
   */
  async importRates(text: string): Promise<number> {
    const sheet = this.requireSheet();
    if (text.split(/\r?\n|\r/).every((l) => l.trim() === '')) {
      throw new Error('Paste at least one line of grade,rate,from,to.');
    }
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; set: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/import-rates`, { text }, this.byUser()),
      );
      if (this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      return result.set;
    } catch (e) {
      throw new Error(errorMessage(e, 'The rates could not be imported.'));
    }
  }

  /**
   * Paste opening balances: lines of `name,period,amount` (a person by name or alias, a period on the sheet, an
   * amount of two decimals, 0.00 or more), all checked before any is stored; each adds its amount to the person's
   * carried figure for the period. Resolves with how many lines went through, or rejects with a message and changes
   * nothing when any line is refused.
   */
  async importOpenings(text: string): Promise<number> {
    const sheet = this.requireSheet();
    if (text.split(/\r?\n|\r/).every((l) => l.trim() === '')) {
      throw new Error('Paste at least one line of name,period,amount.');
    }
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; set: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/import-openings`, { text }, this.byUser()),
      );
      if (this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      return result.set;
    } catch (e) {
      throw new Error(errorMessage(e, 'The opening balances could not be pasted.'));
    }
  }

  /**
   * Preview a candidate rate for a grade on the active sheet: how many OPEN and PENDING claims of people on that
   * grade would show a different due were it the grade's rate on every date, and the sum of the differences.
   * Nothing is saved. Rejects with a message when the grade or rate is invalid.
   */
  async previewRate(grade: string, rate: string): Promise<{ count: number; diff: string }> {
    const sheet = this.requireSheet();
    const pct = rate.trim();
    if (!this.grades().includes(grade)) throw new Error("Choose one of the sheet's grades.");
    if (!pct) throw new Error('Enter a rate.');
    if (!/^\d+(\.\d{1,2})?$/.test(pct) || Number(pct) > 100) {
      throw new Error('A rate must be a percent from 0.00 to 100.00 with at most two decimals.');
    }
    try {
      return await firstValueFrom(
        this.http.post<{ count: number; diff: string }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/rates/preview`, { grade, rate: pct }, this.byUser()),
      );
    } catch (e) {
      throw new Error(errorMessage(e, 'The rate could not be previewed.'));
    }
  }

  /**
   * Add a period (name, from and to dates, inclusive; a blank from-date is the sheet's today) to the active
   * sheet. Rejects with a message and changes nothing when refused (a name in use, bad dates, or an overlap
   * with another period). The cap (blank for none) is the most OPEN or PENDING claims a person may have in it.
   */
  async addPeriod(name: string, from: string, to: string, cap = ''): Promise<void> {
    const sheet = this.requireSheet();
    const body = { name: name.trim(), from: from.trim() || sheet.today, to: to.trim(), cap: cap.trim() };
    if (!body.name) throw new Error('Enter a name.');
    if (!/^\d{4}-\d{2}-\d{2}$/.test(body.from)) throw new Error('Enter a from-date as yyyy-mm-dd.');
    if (!/^\d{4}-\d{2}-\d{2}$/.test(body.to)) throw new Error('Enter a to-date as yyyy-mm-dd.');
    if (body.from > body.to) throw new Error('The from-date must not be after the to-date.');
    if (body.cap && !/^[1-9]\d{0,8}$/.test(body.cap)) {
      throw new Error('A cap must be a whole number of at least 1, or blank for none.');
    }
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/periods`, body, this.byUser()),
      'The period could not be added.',
    );
  }

  /**
   * Save a claim template (name, amount, note) on the active sheet, replacing the one of the same name. Rejects with a
   * message and changes nothing when refused (a blank name, or an amount or note the claim form would refuse).
   */
  async saveTemplate(name: string, amount: string, note: string): Promise<void> {
    const sheet = this.requireSheet();
    if (!name.trim()) throw new Error('Enter a template name.');
    const claim = checkClaim({ amount, date: '', note, corrects: '' });
    const body = { name: name.trim(), amount: claim.amount, note: claim.note };
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/templates`, body, this.byUser()),
      'The template could not be saved.',
    );
  }

  /**
   * Add a DRAFT claim to a person from the named template: its amount and note as they are now, dated like a claim
   * with no date, by every rule of the claim form. Rejects with a message and changes nothing when refused.
   */
  async claimFromTemplate(personId: number, template: string): Promise<void> {
    const sheet = this.requireSheet();
    if (!template) throw new Error('Choose a template.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/template-claims`,
        { template }, this.byUser()),
      'The claim could not be added.',
    );
  }

  /**
   * Add a void reason to the end of the active sheet's list. Rejects with a message and changes nothing when refused
   * (blank, or already on the list).
   */
  async addVoidReason(reason: string): Promise<void> {
    const sheet = this.requireSheet();
    const body = { reason: reason.trim() };
    if (!body.reason) throw new Error('Enter a void reason.');
    if ((sheet.voidReasons ?? []).includes(body.reason)) throw new Error(`${body.reason} is already a void reason.`);
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/void-reasons`, body, this.byUser()),
      'The void reason could not be added.',
    );
  }

  /**
   * Add a crew with its lead (a person of the sheet) to the active sheet. Rejects with a message and changes nothing
   * when refused (blank, a name already taken, or no lead chosen).
   */
  async addCrew(name: string, leadId: number | null): Promise<void> {
    const sheet = this.requireSheet();
    const body = { name: name.trim(), leadId };
    if (!body.name) throw new Error('Enter a crew name.');
    if ((sheet.crews ?? []).some((c) => c.name === body.name)) throw new Error(`${body.name} is already a crew.`);
    if ((sheet.pools ?? []).some((p) => p.name === body.name)) throw new Error(`${body.name} is already a pool.`);
    if (leadId === null) throw new Error('Choose a lead.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/crews`, body, this.byUser()),
      'The crew could not be added.',
    );
  }

  /**
   * Add a person of the sheet to a crew. Rejects with a message and changes nothing when refused (nobody chosen, the
   * crew's lead, or a person already in the crew).
   */
  async addCrewMember(crew: string, personId: number | null): Promise<void> {
    const sheet = this.requireSheet();
    if (personId === null) throw new Error('Choose a person.');
    const found = (sheet.crews ?? []).find((c) => c.name === crew);
    if (found?.leadId === personId) throw new Error('This person leads the crew.');
    if (found?.members.some((m) => m.personId === personId)) throw new Error('This person is already in the crew.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/crew-members`, { crew, personId }, this.byUser()),
      'The member could not be added.',
    );
  }

  /**
   * Add a pool to the active sheet. Rejects with a message and changes nothing when refused (blank, or a name
   * already taken).
   */
  async addPool(name: string): Promise<void> {
    const sheet = this.requireSheet();
    const body = { name: name.trim() };
    if (!body.name) throw new Error('Enter a pool name.');
    if ((sheet.pools ?? []).some((p) => p.name === body.name)) throw new Error(`${body.name} is already a pool.`);
    if ((sheet.crews ?? []).some((c) => c.name === body.name)) throw new Error(`${body.name} is already a crew.`);
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/pools`, body, this.byUser()),
      'The pool could not be added.',
    );
  }

  /**
   * Add a member to a pool with a share percent (two decimals, more than 0.00 and at most 100.00): a person
   * (`{ personId }`) or another pool of the sheet (`{ pool }`). Rejects with a message and changes nothing when refused
   * (nothing chosen, a bad share, a person already in the pool, or a pool the server refuses: itself, one already in a
   * pool, one containing this pool, or a chain of pools more than three deep).
   */
  async addPoolMember(pool: string, member: PoolMemberChoice | null, share: string, from = '', to = ''): Promise<void> {
    const sheet = this.requireSheet();
    if (member === null) throw new Error('Choose a person or a pool.');
    const s = share.trim();
    if (!/^\d{1,3}(\.\d{1,2})?$/.test(s)) throw new Error('A share is a percent with at most two decimals.');
    const n = Number(s);
    if (!(n > 0) || n > 100) throw new Error('A share is more than 0.00 and at most 100.00.');
    const f = from.trim();
    const t = to.trim();
    if (f && !/^\d{4}-\d{2}-\d{2}$/.test(f)) throw new Error('Enter a from-date as yyyy-mm-dd.');
    if (t && !/^\d{4}-\d{2}-\d{2}$/.test(t)) throw new Error('Enter a to-date as yyyy-mm-dd.');
    if (f && t && t < f) throw new Error('A to-date cannot be before the from-date.');
    const found = (sheet.pools ?? []).find((p) => p.name === pool);
    if ('personId' in member) {
      if (found?.members.some((m) => m.personId === member.personId)) throw new Error('This person is already in the pool.');
    } else if (member.pool === pool) {
      throw new Error('A pool cannot be a member of itself.');
    }
    const body = 'personId' in member
      ? { pool, personId: member.personId, share: s, from: f || null, to: t || null }
      : { pool, memberPool: member.pool, share: s, from: f || null, to: t || null };
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/pool-members`, body, this.byUser()),
      'The member could not be added.',
    );
  }

  /** Add a note to the active sheet. Rejects with a message and changes nothing when refused (a blank text). */
  async addNote(text: string): Promise<void> {
    const sheet = this.requireSheet();
    const body = { text: text.trim() };
    if (!body.text) throw new Error('Enter the note\'s text.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/notes`, body, this.byUser()),
      'The note could not be added.',
    );
  }

  /** Retire a grade of the active sheet. Rejects with a message and changes nothing when refused. */
  /**
   * Merge a grade into another on the active sheet (a steward only): everyone whose grade in force on the sheet's
   * today is the merged grade is given the other from today. Resolves with how many people were given it; rejects
   * with a message, changing nothing, when refused.
   */
  async mergeGrade(from: string, into: string): Promise<number> {
    const sheet = this.requireSheet();
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; merged: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/grades/merge`, { from, into }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      return result.merged;
    } catch (e) {
      throw new Error(errorMessage(e, 'The grade could not be merged.'));
    }
  }

  /**
   * Add a grade to the active sheet: a code of one to three capital letters (trimmed) not yet a grade of it. Rejects
   * with a message and changes nothing when refused.
   */
  async addGrade(code: string): Promise<void> {
    const sheet = this.requireSheet();
    const grade = code.trim();
    if (!/^[A-Z]{1,3}$/.test(grade)) throw new Error('A grade is a code of one to three capital letters.');
    if (this.grades().includes(grade)) throw new Error(`${grade} is already a grade.`);
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/grades`, { grade }, this.byUser()),
      'The grade could not be added.',
    );
  }

  async retireGrade(grade: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/grades/retire`, { grade }, this.byUser()),
      'The grade could not be retired.',
    );
  }

  /**
   * Add a holiday (yyyy-mm-dd) to the active sheet's list. Rejects with a message and changes nothing when refused
   * (a bad date, or a date already on the list).
   */
  async addHoliday(date: string): Promise<void> {
    const sheet = this.requireSheet();
    const body = { date: date.trim() };
    if (!/^\d{4}-\d{2}-\d{2}$/.test(body.date)) throw new Error('Enter a date as yyyy-mm-dd.');
    if ((sheet.holidays ?? []).includes(body.date)) throw new Error(`${body.date} is already a holiday.`);
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/holidays`, body, this.byUser()),
      'The holiday could not be added.',
    );
  }

  /**
   * Generate one period per calendar month from the from-date's month to the to-date's month (a blank from-date is
   * the sheet's today), each named yyyy-mm; months already named or overlapping a period are left out. Resolves with
   * how many were made; rejects with a message and changes nothing when refused.
   */
  async generatePeriods(from: string, to: string): Promise<number> {
    const sheet = this.requireSheet();
    const body = { from: from.trim(), to: to.trim() };
    if (body.from && !/^\d{4}-\d{2}-\d{2}$/.test(body.from)) throw new Error('Enter a from-date as yyyy-mm-dd.');
    if (!/^\d{4}-\d{2}-\d{2}$/.test(body.to)) throw new Error('Enter a to-date as yyyy-mm-dd.');
    if (body.to < (body.from || sheet.today)) throw new Error('The to-date must not be before the from-date.');
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/generate`, body, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      return result.made;
    } catch (e) {
      throw new Error(errorMessage(e, 'The periods could not be generated.'));
    }
  }

  /**
   * Generate the twelve monthly periods of the fiscal year named by the year (yyyy), exactly as generatePeriods
   * does. Resolves with how many were made; rejects with a message and changes nothing when refused.
   */
  async generateFiscalYear(year: string): Promise<number> {
    const sheet = this.requireSheet();
    const y = year.trim();
    if (!/^[1-9]\d{3}$/.test(y)) throw new Error('Enter a fiscal year as yyyy.');
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/generate-fy`, { year: y }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      return result.made;
    } catch (e) {
      throw new Error(errorMessage(e, 'The fiscal year could not be generated.'));
    }
  }

  /**
   * Roll the fiscal year named by the year (yyyy) over (a steward only): make the next fiscal year's periods and carry
   * everyone's open figure into its first period. Resolves with how many periods were made; rejects with a message
   * and changes nothing when refused.
   */
  async rollover(year: string): Promise<number> {
    const sheet = this.requireSheet();
    const y = year.trim();
    if (!/^[1-9]\d{3}$/.test(y)) throw new Error('Enter a fiscal year as yyyy.');
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/rollover`, { year: y }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      return result.made;
    } catch (e) {
      throw new Error(errorMessage(e, 'The year could not be rolled over.'));
    }
  }

  /**
   * Undo the last rollover (the steward who made it, on the same sheet-today): its periods are removed and the
   * openings it set taken back. Rejects with a message and changes nothing when refused.
   */
  async rolloverUndo(): Promise<void> {
    const sheet = this.requireSheet();
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/rollover-undo`, {}, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
    } catch (e) {
      throw new Error(errorMessage(e, 'The rollover could not be undone.'));
    }
  }

  /**
   * Generate the four calendar quarters of the year (yyyy) as periods named yyyy-Q1 to yyyy-Q4, each as the period
   * form would add it (one already named or overlapping is left out). Resolves with how many were made; rejects with
   * a message and changes nothing when refused.
   */
  async generateQuarters(year: string): Promise<number> {
    const sheet = this.requireSheet();
    const y = year.trim();
    if (!/^[1-9]\d{3}$/.test(y)) throw new Error('Enter a year as yyyy.');
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet | null; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/generate-quarters`, { year: y }, this.byUser()),
      );
      if (result.sheet && this.sheet()?.id === result.sheet.id) this.sheet.set(result.sheet);
      return result.made;
    } catch (e) {
      throw new Error(errorMessage(e, 'The quarters could not be generated.'));
    }
  }

  /** Close a period of the active sheet, fixing its due-total. Rejects with a message and changes nothing when refused. */
  async closePeriod(name: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/close`, {},
        this.byUser()),
      'The period could not be closed.',
    );
  }

  /** Soft-close a period of the active sheet, fixing its figures while its claims stay changeable. Rejects with a
   *  message and changes nothing when refused. */
  async softClosePeriod(name: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/soft-close`,
        {}, this.byUser()),
      'The period could not be soft-closed.',
    );
  }

  /** Reopen a closed period of the active sheet (stewards only). Rejects with a message and changes nothing when refused. */
  async reopenPeriod(name: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/reopen`, {},
        this.byUser()),
      'The period could not be reopened.',
    );
  }

  /** Lock (or unlock) a period of the active sheet (stewards only). Rejects with a message and changes nothing when refused. */
  async lockPeriod(name: string, lock: boolean): Promise<void> {
    const sheet = this.requireSheet();
    const action = lock ? 'lock' : 'unlock';
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/${action}`, {},
        this.byUser()),
      `The period could not be ${action}ed.`,
    );
  }

  /** Assign a role (clerk, steward, viewer or restricted) to a user name on the active sheet. Rejects with a message when refused. */
  async setRole(user: string, role: string): Promise<void> {
    const sheet = this.requireSheet();
    const body = { user: user.trim(), role: role.trim() };
    if (!body.user) throw new Error('Enter a user name.');
    if (!['clerk', 'steward', 'viewer', 'restricted'].includes(body.role)) throw new Error('A role must be clerk, steward, viewer or restricted.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/roles`, body, this.byUser()),
      'The role could not be set.',
    );
  }

  /** Delegate the steward role to a user from a date (blank: the sheet's today) to a date (stewards only). Rejects
   *  with a message and changes nothing when refused. */
  async delegate(user: string, from: string, to: string): Promise<void> {
    const sheet = this.requireSheet();
    const body = { user: user.trim(), from: from.trim(), to: to.trim() };
    if (!body.user) throw new Error('Enter a user name.');
    await this.putSheet(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/delegations`, body, this.byUser()),
      'The steward role could not be delegated.',
    );
  }

  /** Set the active sheet's clerk limit (blank: no limit). Rejects with a message when refused. */
  async setClerkLimit(value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (v && !/^\d+(\.\d{1,2})?$/.test(v)) throw new Error('A clerk limit must be 0.00 or more with at most two decimals.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'clerk-limit', value: v, from: f },
        this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the active sheet's proof threshold (blank: none). Rejects with a message when refused. */
  async setProofThreshold(value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (v && !/^\d+(\.\d{1,2})?$/.test(v)) {
      throw new Error('A proof threshold must be blank or 0.00 or more with at most two decimals.');
    }
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'proof-threshold', value: v, from: f }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the active sheet's note threshold (blank: none). Rejects with a message when refused. */
  async setNoteThreshold(value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (v && !/^\d+(\.\d{1,2})?$/.test(v)) {
      throw new Error('A note threshold must be blank or 0.00 or more with at most two decimals.');
    }
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'note-threshold', value: v, from: f }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the active sheet's review threshold (blank: none). Rejects with a message when refused. */
  async setReviewThreshold(value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (v && !/^\d+(\.\d{1,2})?$/.test(v)) {
      throw new Error('A review threshold must be blank or 0.00 or more with at most two decimals.');
    }
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'review-threshold', value: v, from: f }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the roles that may take an action (blank: the standing rule). Not dated. Rejects with a message when refused. */
  async setPermission(action: string, value: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'perm-' + action, value: value.trim(), from: '' }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the active sheet's cap (blank: no cap). Rejects with a message when refused. */
  async setCap(value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (v && !/^\d+(\.\d{1,2})?$/.test(v)) throw new Error('A cap must be blank or 0.00 or more with at most two decimals.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'cap', value: v, from: f },
        this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the active sheet's rounding mode (half-up, half-even; blank: none) from a date. Rejects with a message when refused. */
  async setRounding(value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (v !== '' && v !== 'half-up' && v !== 'half-even') throw new Error('A rounding mode must be blank, half-up or half-even.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'rounding', value: v, from: f },
        this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the active sheet's floor: the least a claim's live due is. Rejects with a message when refused. */
  async setFloor(value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (!/^\d+(\.\d{1,2})?$/.test(v)) throw new Error('A floor must be 0.00 or more with at most two decimals.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'floor', value: v, from: f },
        this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the active sheet's terms: the days after its date a claim is due by. Rejects with a message when refused. */
  async setTerms(value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (!/^\d{1,4}$/.test(v)) throw new Error('Terms must be a whole number of days, 0 to 9999.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'terms', value: v, from: f },
        this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set a grade's own terms on the active sheet (blank: the grade uses the sheet's terms). Rejects with a message
   *  when refused. */
  async setGradeTerms(grade: Grade, value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (v !== '' && !/^\d{1,4}$/.test(v)) throw new Error('Terms must be blank or a whole number of days, 0 to 9999.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: `terms-${grade}`, value: v, from: f },
        this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set a grade's grace days on the active sheet, dated (blank: none). Rejects with a message when refused. */
  async setGradeGrace(grade: Grade, value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (v !== '' && !/^\d{1,4}$/.test(v)) throw new Error('Grace days must be blank or a whole number of days, 0 to 9999.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: `grace-${grade}`, value: v, from: f },
        this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set a grade's clerk limit on the active sheet, dated (blank: none, the sheet's applies). Rejects with a
   *  message when refused. */
  async setGradeClerkLimit(grade: Grade, value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (v !== '' && !/^\d+(\.\d{1,2})?$/.test(v)) {
      throw new Error('A clerk limit must be blank or 0.00 or more with at most two decimals.');
    }
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: `clerk-limit-${grade}`, value: v, from: f }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set a grade's proof threshold on the active sheet, dated (blank: none, the sheet's applies). Rejects with a
   *  message when refused. */
  async setGradeProofThreshold(grade: Grade, value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (v !== '' && !/^\d{1,15}(\.\d{1,2})?$/.test(v)) {
      throw new Error('A proof threshold must be blank or 0.00 or more with at most two decimals.');
    }
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: `proof-threshold-${grade}`, value: v, from: f }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the active sheet's entry date (blank: off). Rejects with a message when refused. */
  async setEntryDate(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^\d{4}-\d{2}-\d{2}$/.test(v)) throw new Error('An entry date must be blank or a date (yyyy-mm-dd).');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'entry-date', value: v },
        this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the active sheet's policy date (blank: the sheet's today). Rejects with a message when refused. */
  async setPolicyDate(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^\d{4}-\d{2}-\d{2}$/.test(v)) throw new Error('A policy date must be blank or a date (yyyy-mm-dd).');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'policy-date', value: v },
        this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the date period numbering starts from (blank: off). Rejects with a message when refused. */
  /** Set a score threshold, score-mid or score-high (not dated; blank: none). Rejects with a message when refused. */
  async setScoreThreshold(key: 'score-mid' | 'score-high', value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^-?\d{1,5}$/.test(v)) throw new Error('A score threshold must be blank or a whole number.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key, value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the sheet's score log switch (not dated; on, or blank: off). Rejects with a message when refused. */
  async setScoreLog(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim().toLowerCase();
    if (v !== '' && v !== 'on') throw new Error('The score log must be blank (off) or on.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'score-log', value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the sheet's escalation gap (not dated; blank: off). Rejects with a message when refused. */
  async setEscalateAfter(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^\d{1,4}$/.test(v)) throw new Error('An escalation gap must be blank or a whole number of days, 0 to 9999.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'escalate-after', value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the sheet's review SLA (not dated; blank: none). Rejects with a message when refused. */
  async setReviewSla(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^\d{1,4}$/.test(v)) throw new Error('A review SLA must be blank or a whole number of days, 0 to 9999.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'review-sla', value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the sheet's pending SLA (not dated; blank: none). Rejects with a message when refused. */
  async setPendingSla(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^\d{1,4}$/.test(v)) throw new Error('A pending SLA must be blank or a whole number of days, 0 to 9999.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'pending-sla', value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the sheet's maximum of open claims per person (not dated; blank: none). Rejects with a message when refused. */
  async setMaxOpen(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^\d{1,4}$/.test(v)) throw new Error('A maximum of open claims must be blank or a whole number, 0 to 9999.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'max-open', value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  async setGraceDays(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^\d{1,4}$/.test(v)) throw new Error('Grace days must be blank or a whole number of days, 0 to 9999.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'grace-days', value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the sheet's proof kinds (not dated; a comma separated list of receipt, photo; blank: none). Rejects with a
   *  message when refused. */
  async setProofKinds(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'proof-kinds', value: v }, this.byUser()),
      'The proof kinds could not be set.',
    );
  }

  /** Name the sheet's parent sheet (not dated; blank: none). Rejects with a message when refused. */
  async setParent(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && v === sheet.id) throw new Error('A sheet cannot be its own parent.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'parent', value: v }, this.byUser()),
      'The parent sheet could not be set.',
    );
  }

  /** Set the sheet's default grade (blank: A; not dated). Rejects with a message when refused. */
  async setDefaultGrade(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !this.grades().includes(v)) {
      throw new Error("A default grade must be blank (A) or one of the sheet's grades.");
    }
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'default-grade', value: v }, this.byUser()),
      'The default grade could not be set.',
    );
  }

  /** Set the sheet's fiscal year start month (1 to 12, not dated). Rejects with a message when refused. */
  async setFiscalStartMonth(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (!/^\d{1,2}$/.test(v) || Number(v) < 1 || Number(v) > 12) {
      throw new Error('A fiscal year start month must be a whole number, 1 to 12.');
    }
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'fiscal-start-month', value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the sheet's pot (not dated; blank: none). Rejects with a message when refused. */
  async setPot(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^\d{1,15}(\.\d{1,2})?$/.test(v)) throw new Error('A pot must be blank or 0.00 or more with at most two decimals.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'pot', value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the sheet's alert threshold (not dated; blank: off). Rejects with a message when refused. */
  async setAlertThreshold(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^\d{1,15}(\.\d{1,2})?$/.test(v)) throw new Error('An alert threshold must be blank or 0.00 or more with at most two decimals.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'alert-threshold', value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  async setPeriodNumberingFrom(value: string): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    if (v !== '' && !/^\d{4}-\d{2}-\d{2}$/.test(v)) throw new Error('Period numbering from must be blank or a date (yyyy-mm-dd).');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`,
        { key: 'period-numbering-from', value: v }, this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** Set the active sheet's late percent. Rejects with a message when refused. */
  async setLatePct(value: string, from = ''): Promise<void> {
    const sheet = this.requireSheet();
    const v = value.trim();
    const f = this.settingFrom(from);
    if (!/^\d+(\.\d{1,2})?$/.test(v)) throw new Error('A late percent must be 0.00 or more with at most two decimals.');
    await this.putSheet(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, { key: 'late-pct', value: v, from: f },
        this.byUser()),
      'The setting could not be saved.',
    );
  }

  /** A dated setting's from-date, trimmed (blank: the sheet's today). Throws when it is not a date. */
  private settingFrom(from: string): string {
    const f = from.trim();
    if (f !== '' && !/^\d{4}-\d{2}-\d{2}$/.test(f)) throw new Error('A from-date must be blank or a date (yyyy-mm-dd).');
    return f;
  }

  /** Request options naming the signed-in user, who is recorded as making the change. */
  private byUser(): { headers: Record<string, string> } {
    const headers: Record<string, string> = { 'X-User': this.user() ?? '' };
    const asOf = this.asOf();
    if (asOf !== null) headers['X-As-Of'] = asOf;   // the server refuses a change from an as-of view
    return { headers };
  }

  private requireSheet(): Sheet {
    const sheet = this.sheet();
    if (!sheet) throw new Error('Load a sheet first.');
    return sheet;
  }

  private async putSheet(request: Observable<Sheet>, fallback: string): Promise<void> {
    try {
      const updated = await firstValueFrom(request);
      if (this.sheet()?.id === updated.id) this.sheet.set(updated);
    } catch (e) {
      throw new Error(errorMessage(e, fallback));
    }
  }
}

function checkPerson(name: string, grade: string, grades: readonly string[] = GRADES): void {
  if (!name.trim()) throw new Error('Enter a name.');
  if (!grades.includes(grade)) throw new Error("Choose one of the sheet's grades.");
}

/** A person's own terms as entered: blank (none) or a whole number of days, 0 to 9999; returned trimmed. */
function checkTerms(terms: string): string {
  const t = terms.trim();
  if (t && !/^\d{1,4}$/.test(t)) throw new Error('Terms must be blank or a whole number of days, 0 to 9999.');
  return t;
}

/** What is chosen to add to a pool: a person of the sheet, or another pool of it. */
export type PoolMemberChoice = { personId: number } | { pool: string };

/**
 * A member of a pool: a person (personId set) or another pool (pool set, its name), the share percent (two decimals)
 * and whether the person is retired (a pool never is).
 */
export interface PoolMember {
  personId: number | null;
  /** The member pool's name; null for a person. */
  pool?: string | null;
  name: string;
  share: string;
  retired: boolean;
  /** Their cut of the pool's pot, two decimals; null when the pool is unbalanced, has no pot, or they are not active. */
  cut?: string | null;
  /** Whether the membership's dates include the sheet's today; a member not active is left out of the pool. */
  active?: boolean;
  /** For each period whose to-date is on or before the sheet's today, by name, their cut as it stood at the end of
   *  that period; a closed or soft-closed period (whatever its to-date) shows instead the cut fixed when it was
   *  closed, until reopened. Null when there was none. */
  periodCuts?: Record<string, string | null> | null;
}

/** A pool of a sheet: its members, their total share (a retired member counts its share as given) and whether it is exactly 100.00. */
export interface Pool {
  name: string;
  members: PoolMember[];
  totalShare: string;
  balanced: boolean;
  /** Whether it is a crew's pool: its members are the crew's lead and members at equal shares, none added here. */
  crew?: boolean;
}

/** A member of a crew: a person of the sheet. */
export interface CrewMember {
  personId: number;
  name: string;
}

/**
 * A crew of a sheet: its lead (null once they left the sheet), its members in the order added, and its due-total (the
 * lead's and the members' due-totals added up, n/a skipped, two decimals).
 */
export interface Crew {
  name: string;
  leadId: number | null;
  lead: string | null;
  members: CrewMember[];
  dueTotal: string;
}

/** A claim template of a sheet: its name, amount (two decimals) and note. */
export interface ClaimTemplate {
  name: string;
  amount: string;
  note: string;
}

function checkClaim(claim: ClaimInput): ClaimInput {
  const amount = claim.amount.trim();
  const date = claim.date.trim();
  if (!amount) throw new Error('Enter an amount.');
  const corrects = claim.corrects.trim();
  if (!/^-?\d+(\.\d{1,2})?$/.test(amount)) throw new Error('An amount must be a number with at most two decimals.');
  if (date && !/^\d{4}-\d{2}-\d{2}$/.test(date)) throw new Error('Enter a date as yyyy-mm-dd.');
  if (corrects && !/^([1-9]\d*|\S.*-[1-9]\d*)$/.test(corrects)) {
    throw new Error('Enter the number of the claim corrected: a whole number, or a period number such as P1-2.');
  }
  if (amount.startsWith('-') && Number(amount) < 0 && !corrects) {
    throw new Error('A negative amount is a correction: name the number of the SETTLED claim it corrects.');
  }
  return { amount, date, note: claim.note.trim(), corrects, ref: (claim.ref ?? '').trim(), tags: claim.tags ?? '' };
}

function errorMessage(e: unknown, fallback: string): string {
  return e instanceof HttpErrorResponse && typeof e.error?.error === 'string' ? e.error.error : fallback;
}
