import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A sheet as the server returns it. Later features add their collections here. */
export type PersonSort = 'added' | 'name' | 'grade' | 'due-total';

/** The kinds a proof can have, in the order shown; a proof added without one is a receipt. */
export const PROOF_KINDS: readonly string[] = ['receipt', 'photo'];

export interface Sheet {
  id: string;
  /** The sheet's today (yyyy-mm-dd): every date decision and default date uses it. */
  today: string;
  /** The sheet's people, in the order they were added. */
  people: Person[];
  /** Everyone's claimed added up, with two decimals. */
  claimedTotal: string;
  /** The rate in force on the sheet's today for each grade (grade order); a grade with none is absent. */
  rates: Rate[];
  /** Everyone's due-total added up (those with none skipped), with two decimals. */
  dueTotal: string;
  /** Every rate set, in grade order then from-date order (no from-date first). */
  rateList: Rate[];
  /** The sheet's periods, in date order. */
  periods: Period[];
  /** The roles set on the sheet, by user name; a name with none is a clerk. */
  roles: Role[];
  /** The clerk limit, two decimals; null when there is none. */
  clerkLimit: string | null;
  /** The floor a claim's rate figure is raised to before its late charge, two decimals. */
  floor: string;
  /** The sheet's terms: a claim's due-by is its date plus this many days. */
  terms: number;
  /** Each grade's own terms (days); a grade absent here uses the sheet's terms. */
  gradeTerms: Record<string, number>;
  /** Each grade's grace days in force on the sheet's today; a grade absent here has none. A claim is overdue only
   *  once its due-by plus the grace of its person's grade (on the claim's date) is before the sheet's today. */
  gradeGrace: Record<string, number>;
  /** Each grade's own proof threshold in force on the sheet's today, two decimals; a grade absent here has none
   *  and uses the sheet's. A claim's threshold is its person's grade's on its date when set, else the sheet's. */
  gradeProofThreshold: Record<string, string>;
  /** Each grade's own clerk limit in force on the sheet's today, two decimals; a grade absent here has none and
   *  uses the sheet's. A claim's limit is its person's grade's when set, else the sheet's. */
  gradeClerkLimit?: Record<string, string>;
  /** The late percent: an overdue claim's due gains this percent of its figure plus earlier charges per full 30 days (compounding), two decimals. */
  latePct: string;
  /** The policy date (yyyy-mm-dd) as set; null when blank (the policy date is then the sheet's today). A claim
   *  dated before it rounds half up, one on or after it half to even. */
  policyDate: string | null;
  /** The rounding mode in force on the sheet's today (half-up or half-even); null when none. Dated: a claim whose
   *  date has one in force rounds its live figures by it, else by the policy date. */
  rounding?: string | null;
  /** The classic due-total: everyone's due-total added up (those with none skipped; not trimmed), two decimals. */
  classicDueTotal: string;
  /** The period numbering from-date (yyyy-mm-dd); null when off. While on and the sheet's today is on or after
   *  it, a claim opened is numbered within its period (<period>-<n>, or X-<n> in no period). */
  periodNumberingFrom: string | null;
  /** The cap a person's due-total is at most, two decimals; null when there is none. */
  cap: string | null;
  /** The proof threshold in force on the sheet's today, two decimals; null when there is none. A claim whose due
   *  is above the threshold in force on its date cannot be settled or approved while its proofs count is 0. */
  proofThreshold: string | null;
  /** The note threshold in force on the sheet's today, two decimals; null when there is none. A DRAFT claim whose
   *  due is above the threshold in force on its date cannot be opened while its note is empty. */
  noteThreshold: string | null;
  /** The review threshold in force on the sheet's today, two decimals; null when there is none. A claim whose due
   *  is above the threshold in force on its date goes to REVIEW when opened, until a steward reviews it. */
  reviewThreshold?: string | null;
  /** The permission matrix: by action (open, settle, void, reassign, close, reopen, today), the roles (comma
   *  separated) that may take it; blank keeps the standing rule (open, settle, void and close by clerk and steward;
   *  reassign and reopen by steward; today by anyone but a viewer). */
  permissions: Record<string, string>;
  /** The grace days (whole days); null when off. When the sheet's today changes, every open period whose to-date
   *  plus the grace days is before the new today is closed. */
  graceDays: number | null;
  /** The escalation gap (whole days); null when off. Reminding a claim whose previous reminder was at least this
   *  many days before the sheet's today escalates it, once per claim ever. */
  escalateAfter?: number | null;
  /** The score thresholds (whole numbers; null = blank; not dated): while both are set each person shows a band. */
  scoreMid?: number | null;
  scoreHigh?: number | null;
  /** The score log switch ("on" or blank; not dated): while on, changing the today writes a SCORE line per person. */
  scoreLog?: string;
  /** The review SLA (whole days); null when none. A REVIEW claim whose review day plus it is before the sheet's
   *  today is late for review. */
  reviewSla?: number | null;
  /** The pending SLA (whole days); null when none. */
  pendingSla?: number | null;
  /** The most OPEN or PENDING claims a person may have; null when none. */
  maxOpen?: number | null;
  /** The entry date (yyyy-mm-dd); null when off. While set, it is the default date of a new claim in place of the
   *  sheet's today. */
  entryDate: string | null;
  /** The delegations of the steward role, in the order they were made. */
  delegations: Delegation[];
  /** Whether a steward has archived the sheet: it stays visible but every change to it is refused. */
  archived: boolean;
  /** How many counted claims are overdue across the sheet. */
  overdueCount: number;
  /** The dues of the sheet's counted overdue claims added up, two decimals. */
  overdueTotal: string;
  /** The people's settled-totals added up (trimmed), two decimals. */
  settledTotal: string;
  /** The people's open-totals added up (trimmed), two decimals. */
  openTotal: string;
  /** The sheet's holidays (yyyy-mm-dd), in date order. A claim's due-by fixed at creation is the terms-th
   *  business day after its date, skipping weekends and the holidays on the sheet when it was fixed. */
  holidays: string[];
  /** For every tag ever used on the sheet's claims, sorted, the dues of the counted claims carrying it. */
  tagDues: TagDue[];
  /** For every calendar month (yyyy-mm) any claim on the sheet is dated in, in month order, the dues of the
   *  counted claims dated in it. */
  monthDues: MonthDue[];
  /** The sheet's void reasons, in the order added, each with the count of VOID claims voided with it. While the
   *  list is not empty, voiding a claim needs a reason from it. */
  voidReasons: VoidReason[];
  /** The sheet's notes, newest first (as of a date, those added while the sheet's today was on or before it). */
  notes: Note[];
  /** The number of the sheet's last settle batch (a bulk settle that settled at least one claim); null when none. */
  settleBatch: number | null;
  /** The sheet's claim templates, by name. */
  templates: ClaimTemplate[];
  /** The sheet's pools, in the order added, then each crew as a pool (its lead and members at equal shares,
   *  the remainder on the lead; its members come from the crew). */
  pools: Pool[];
  /** The pot (two decimals); null when none. Not dated. The pot of each pool that is a member of none. */
  pot: string | null;
  /** The parent sheet's id; null when none. Not dated. A grade with no rate in force falls back to its rates. */
  parent: string | null;
  /** Over the sheet and all its descendants: the number of people, and each sheet's due-total and
   *  overdue-total as that sheet shows it, added up (two decimals). A sheet with no children shows its own. */
  consolidatedPeopleCount: number;
  consolidatedDueTotal: string;
  consolidatedOverdueTotal: string;
  /** Every person's settled-total, open-total and cut total over the tree, trimmed once over the tree. */
  consolidatedSettledTotal: string;
  consolidatedOpenTotal: string;
  consolidatedCutTotal: string;
  /** The sheet's current policy version: every change to the rounding mode, floor, cap, terms, late percent or
   *  clerk limit is a new one, numbered from 1 (0 = none yet). */
  policyVersion?: number;
  /** The sheet's policy versions, oldest first, each with how many of its claims fall under it. */
  policyVersions?: PolicyVersionLine[];
  /** Per grade, the due-totals of the people on it (retired left out) over the sheet and its descendants. */
  consolidatedGradeDueTotals: Record<string, string> | null;
  /** Per claim status, the count of claims in it over the sheet and its descendants. */
  consolidatedStatusCounts: Record<string, number> | null;
  /** The count of overdue claims that count over the sheet and its descendants. */
  consolidatedOverdueCount: number;
  /** The people's cut totals added up, trimmed (two decimals). */
  cutTotal: string;
  /** The people's age buckets added up (not trimmed, two decimals). */
  aged0to30: string;
  aged31to60: string;
  aged61: string;
  /** The sheet's plans, in the order they were added. */
  plans?: PersonPlan[];
  /** The fiscal year start month (1 to 12; 1 unless set). Not dated. */
  fiscalStartMonth: number;
  /** The proof kinds, comma separated ('' = none). Not dated. While set, a claim above the proof threshold needs
   *  a proof of each listed kind before it can be settled or approved. */
  proofKinds?: string;
  /** The default grade as set ('' = not set, A). Not dated. The grade a quick-added person and an import line
   *  with a blank grade get. */
  defaultGrade?: string;
  /** The sheet's retired grades, in grade order. Not dated. A retired grade cannot be chosen for a new person or
   *  in an edit; people already on it keep it. */
  retiredGrades?: string[];
  /** The sheet's grades: A, B and C, then those added to it in code order. Not dated. */
  grades?: string[];
  /** The alert threshold (two decimals); null when off. Not dated. */
  alertThreshold: string | null;
  /** The sheet's crews, in the order added. */
  crews?: Crew[];
  /** For each grade with a rate and each month of the sheet's today's calendar year, the rate in force on its first day. */
  rateCalendar?: RateMonth[];
}

/** A grade's rate in force on the first day of a month (yyyy-mm); null when none. */
export interface RateMonth {
  grade: Grade;
  month: string;
  rate: string | null;
}

/** A crew: its name, its lead, its members in the order added and its due-total (the lead's and the members'
 *  due-totals added up, n/a skipped; two decimals). */
export interface Crew {
  name: string;
  /** null (and lead blank) when the lead has left the sheet. */
  leadId: number | null;
  lead: string;
  members: { personId: number; name: string }[];
  dueTotal: string;
}

/** A person's plan: a claim of the amount every N days from the start to the end, and how many it has made. */
export interface PersonPlan {
  id: number;
  personId: number;
  amount: string;
  start: string;
  every: number;
  end: string;
  generated: number;
  /** The day of the month a monthly plan runs on (1 to 31); null for an every-N-days plan. */
  day?: number | null;
  /** The first five plan dates after the sheet's today and on or before the end. */
  nextDates?: string[];
  /** Whether the plan is paused. */
  paused?: boolean;
  /** The plan's amount changes, oldest first, as `<date> amount=<amount>`. */
  changes?: string[];
  /** The descendant sheet the plan's claims go to; null for this sheet. */
  sheet?: string | null;
}

/** The plan form's fields, as typed. */
export interface PlanInput {
  amount: string;
  start: string;
  every: string;
  day: string;
  end: string;
  /** A descendant sheet's id, or blank for this sheet. */
  sheet: string;
}

/** A pool: its members in the order added, the total of their shares (a retired member's counts 0.00; two
 *  decimals) and whether it is balanced (the total is exactly 100.00). */
export interface Pool {
  name: string;
  members: PoolMember[];
  totalShare: string;
  balanced: boolean;
}

/** A member of a pool: a person (personId) or another pool (pool, its name), the share percent (two decimals)
 *  and whether they are retired. */
export interface PoolMember {
  personId: number | null;
  pool: string | null;
  name: string;
  share: string;
  retired: boolean;
  /** The member's cut of the pool's pot (two decimals); null when the pool is not balanced or has no pot (a pool
   *  that is a member of another has its cut there as its pot; one that is a member of none, the sheet's pot). */
  cut: string | null;
  /** The membership's from and to dates (null = open); a member not current (its dates leave out the sheet's today)
   *  counts toward neither the pool's total nor its balance, and has no cut. */
  from: string | null;
  to: string | null;
  current: boolean;
  /** For every period whose to-date is on or before the sheet's today (in date order), the member's cut as it stood
   *  at the end of that period (null when there was none). */
  history: { period: string; cut: string | null }[];
}

/** A claim template: a name, an amount (two decimals) and a note. */
export interface ClaimTemplate {
  name: string;
  amount: string;
  note: string;
}

/** A note on the sheet: the sheet's today when it was added, the user who added it and its text. */
export interface Note {
  date: string;
  user: string;
  text: string;
}

/** A void reason on the sheet's list and how many VOID claims were voided with it. */
export interface VoidReason {
  reason: string;
  count: number;
}

/** A calendar month (yyyy-mm) and the dues (two decimals) of the counted claims dated in it. */
export interface MonthDue {
  month: string;
  dueTotal: string;
}

/** A tag used on the sheet and the dues (two decimals) of the counted claims that carry it. */
export interface TagDue {
  tag: string;
  dueTotal: string;
}

/** A steward's delegation of the steward role to a user, from a date to a date (yyyy-mm-dd, inclusive). */
export interface Delegation {
  user: string;
  steward: string;
  from: string;
  to: string;
}

/** A role assigned to a user name on a sheet. */
export interface Role {
  user: string;
  role: string;
}

/** A period of the sheet: a unique name and a from and to date (yyyy-mm-dd, inclusive). */
export interface Period {
  name: string;
  from: string;
  to: string;
  /** The dues of the counted (OPEN or SETTLED) claims whose due-by is in the period, added up, two decimals. */
  dueTotal: string;
  /** Whether the period is closed: its due-total is then fixed and its claims cannot change. */
  closed: boolean;
  /** Whether the period is soft-closed: its figures are fixed but its claims can still change. */
  soft: boolean;
  /** The fiscal year (FY<yyyy>) the period's from-date falls in. */
  fy: string;
  /** The cap on OPEN or PENDING claims per person in the period; null when none. */
  cap: number | null;
  /** The classic due-total: the dues of the claims whose due-by is in the period that count by their status now
   *  (OPEN, PENDING or SETTLED), two decimals; for a closed period, the figure fixed when it closed. */
  classicDueTotal: string;
  /** Whether a steward locked the period: a locked period cannot be reopened. */
  locked: boolean;
  /** Its place (0 first) in the order the sheet's periods were added. */
  added: number;
  /** How many claims belong to it (their due-by falls in it), VOID and DELETED claims left out. */
  claimsCount: number;
}

/** The fields of the period form. */
export interface PeriodInput {
  name: string;
  from: string;
  to: string;
  /** The cap on open claims per person: a whole number, blank for none. */
  cap: string;
}

/** A grade's rate: a percent with two decimals, from a date (null = from the beginning of time),
 *  through a date (null = no end). */
export interface Rate {
  grade: Grade;
  rate: string;
  from: string | null;
  to: string | null;
  /** How many versions the rate has for its grade and from-date (the newest is in force); absent for rates in force. */
  versions?: number | null;
}

/** A percent of 0.00 or more with at most two decimals. */
export const RATE_PATTERN = /^\d{1,5}(\.\d{1,2})?$/;

/** A grade code: A, B, C, or one added to the sheet (one to three capital letters). */
export type Grade = string;

/** The grades every sheet starts with. */
export const BUILT_IN_GRADES: readonly string[] = ['A', 'B', 'C'];

export interface Person {
  id: number;
  name: string;
  grade: Grade;
  /** The person's own terms in days; null when they have none. */
  terms: number | null;
  /** The person's contact (trimmed, lower-cased); null when they have none. */
  contact: string | null;
  /** The person's tags (trimmed, lower-cased, no repeats), sorted. */
  tags: string[];
  /** The person's aliases, sorted as names are compared (ignoring case). */
  aliases: string[];
  /** The sheet the person was transferred from; null when they were not transferred in. */
  origin: string | null;
  /** Whether the person's name or an alias is used on another sheet of the sheet's tree. */
  clashing: boolean;
  /** The sum of the person's counted claim amounts, leaving out corrections, with two decimals. */
  claimed: string;
  /** Claimed at the person's grade's rate, two decimals; null when the grade has no rate. */
  dueTotal: string | null;
  /** The person's claims, newest first. */
  claims: Claim[];
  /** Raised by every edit; an editor saves only the version it loaded. */
  version: number;
  /** How many statements of the person were taken. */
  statementCount: number;
  /** The last statement's due-total; null when none was taken or it was n/a. */
  statedTotal: string | null;
  /** The sheet's today when the last statement was taken (yyyy-mm-dd); null when none was taken. */
  statementDate: string | null;
  /** Whether the person is retired: a retirement date is set, whatever it is. */
  retired: boolean;
  /** The date the person is retired from (yyyy-mm-dd); null when not retired. */
  retiredFrom: string | null;
  /** The person's past retirements ("<from> to <the day unretired>"), in the order they ended. */
  retirements: string[];
  /**
   * The person's timeline: one line per dated thing about them in date order (on one date grade changes, then
   * claims, then holds, then retirements, then unretirements): "<date> claim <amount> <status>", "<date> grade <grade>",
   * "<date> hold[ to <date>]", "<date> retired", "<date> unretired".
   */
  timeline: string[];
  /** The person's snapshot lines ("<the day being left> <due-total>"), one per SNAPSHOT written for them, oldest first. */
  snapshots: string[];
  /** The person's statements still standing ("<statement date> <due-total>"), oldest first. */
  statementLines: string[];
  /** The reason the person is flagged while the flag is in force (the sheet's today on or before its until
   *  date; only a steward may then open their claims); null otherwise. */
  flag: string | null;
  /** The user who may approve or reject the person's PENDING claims as a steward may; null when none. */
  approver: string | null;
  /** Settled figures / 100, minus 5 per overdue counted claim, rounded half to even to a whole number. */
  score: number;
  /** How many of the person's claims are OPEN. */
  openCount: number;
  /** How many of the person's claims are SETTLED. */
  settledCount: number;
  /** Whether the person has any hold. */
  held: boolean;
  /** The person's holds, in the order they were added: their claims still count in every total; a hold
   *  only takes their cut of a pool. */
  holds: Hold[];
  /** How many of the person's counted claims are overdue. */
  overdueCount: number;
  /** The dues of the person's counted overdue claims added up, two decimals. */
  overdueTotal: string;
  /** The person's patrons as "<name> (<grade>) <share>", sorted by name (shares split 100.00 in the order named). */
  patrons: string[];
  /** Each patron's recent settled figures times their share / 100, summed, two decimals; 0.00 with no patrons. */
  backing: string;
  /** How far the sum of the person's figures is above the sheet's cap (their due-total shows the cap), two
   *  decimals; 0.00 when not above it. */
  excess: string;
  /** The person's due-total for each period of the sheet, in date order (a closed period's fixed when it
   *  was closed). */
  periods: PersonPeriod[];
  /** The users watching the person, in the order they started watching. */
  watchers: string[];
  /** Whether the person has an OPEN or PENDING claim that counts dated within the 30 days up to and including
   *  the sheet's today. */
  active: boolean;
  /** The dues of the person's OPEN and PENDING claims that count, aged 0 to 30 days on the sheet's today (a claim
   *  dated after today included), two decimals. */
  aged0to30: string;
  /** As aged0to30, for claims aged 31 to 60 days. */
  aged31to60: string;
  /** As aged0to30, for claims aged 61 days or more. */
  aged61: string;
  /** The dues of the person's SETTLED claims that count (at their frozen figures, corrections included), two
   *  decimals. */
  settledTotal: string;
  /** The dues of the person's OPEN and PENDING claims that count, two decimals. With settledTotal, adds up to the
   *  due-total before the cap. */
  openTotal: string;
  /** Their cuts across every pool they are a member of, added up (two decimals). */
  cutTotal: string;
}

/**
 * A person's due-total for one period, and the carried figure: the due of their counted claims from earlier
 * periods still OPEN or PENDING at the period's end, both two decimals.
 */
export interface PersonPeriod {
  name: string;
  dueTotal: string;
  carried: string;
}

/** A hold on a person: from a date to an optional to-date (yyyy-mm-dd; null = open-ended), both inclusive. */
export interface Hold {
  from: string;
  to: string | null;
}

export interface Claim {
  id: number;
  /** The amount with two decimals. */
  amount: string;
  /** yyyy-mm-dd */
  date: string;
  note: string;
  /** The amount at the person's grade's rate, two decimals; null when the grade has no rate. */
  due: string | null;
  /**
   * DRAFT, OPEN, PENDING (settled by a clerk above the clerk limit, awaiting a steward), SETTLED, VOID or
   * DELETED (a deleted draft: it counts nowhere and may be restored on the sheet-today it was deleted).
   * Only OPEN, PENDING and SETTLED count toward claimed and the totals.
   */
  status: ClaimStatus;
  /** The claim's number on the sheet, given when it is opened; null for a draft or a voided claim. */
  number: string | null;
  /** Who opened the claim; null when it was never opened. */
  openedBy: string | null;
  /** Whether the person's last statement bound the claim's figure (it then shows the bound figure). */
  stated: boolean;
  /** The name of the period whose dates contain the claim's due-by; null when none does. */
  period: string | null;
  /** The claim's due-by (yyyy-mm-dd), fixed when it was created: its date plus the terms of its person's grade
   *  in force on its date. */
  dueBy: string;
  /** Whether the claim is OPEN or PENDING and its due-by is before the sheet's today. */
  overdue: boolean;
  /** For a correction (a negative amount), the number of the settled claim it corrects; else null. */
  corrects: string | null;
  /** The claim's status log: one line per status it has had, oldest first. */
  log: ClaimLogLine[];
  /** Whether the claim counts toward the live totals (an OPEN claim dated within a hold, unless a statement
   *  bound it, does not). */
  counted: boolean;
  /** Whether the claim is deferred: it has a deferred-until date the sheet's today has not reached. */
  deferred: boolean;
  /** The date (yyyy-mm-dd) the claim was deferred until; null when it was never deferred. */
  deferredUntil: string | null;
  /** How many proofs the claim has. */
  proofs: number;
  /** How many proofs the claim has of each kind (receipt, photo). */
  proofKinds?: Record<string, number>;
  /** The claim's shares as "<name> <share>", comma and space separated, in the order shared; blank when none. */
  shares?: string;
  /** For a claim split off another, the number of the claim it was split from; null otherwise. */
  splitFrom: string | null;
  /** The user whose open editor locks the claim; null when it is not locked. */
  lockedBy: string | null;
  /** Whether the claim was added while its period was soft-closed. */
  lateEntry: boolean;
  /** The last sheet-today (yyyy-mm-dd) a reminder was written for the claim; null when never reminded. */
  reminded: string | null;
  /** Whether the claim is late for review: REVIEW, with the day it went to REVIEW plus the review SLA before the
   *  sheet's today. */
  reviewLate?: boolean;
  /** Whether a PENDING claim is late: the day it went to PENDING plus the pending SLA is before the sheet's today. */
  pendingLate?: boolean;
  /** The policy version in force on the claim's date: how many versions have no from-date or one on or before it. */
  policy?: number;
  /** Whether the claim's late charge is waived: it bears none, whatever its overdue state. */
  waived?: boolean;
  /** Whether the claim is held: a held claim still counts in every total. */
  held?: boolean;
  /** The user the claim's review is assigned to; null when never assigned (kept when its status moves on). */
  reviewAssignee?: string | null;
  /** The claim's external reference; null when it has none. */
  ref: string | null;
  /** The claim's tags (trimmed, lower-cased, no repeats), sorted. */
  tags: string[];
  /** The claim's comments, in the order written. */
  comments: ClaimComment[];
  /** The number of the settle batch that settled the claim; null when it was not settled by a bulk settle. */
  batch: number | null;
  /** The claim's lines, in the order added; with lines, its amount is their quantities times unit amounts. */
  lines?: ClaimLine[];
}

/** A line of a claim. */
export interface ClaimLine {
  /** Its label. */
  label: string;
  /** Its quantity: a whole number, at least 1. */
  qty: number;
  /** Its unit amount, with two decimals. */
  unit: string;
}

/** A comment on a claim. */
export interface ClaimComment {
  /** The user who wrote it; null when unnamed. */
  by: string | null;
  /** The sheet's today when it was written (yyyy-mm-dd). */
  on: string;
  /** Its text. */
  text: string;
}

/** A line of a claim's status log. */
export interface ClaimLogLine {
  /** The status the claim was given. */
  status: ClaimStatus;
  /** Who gave it; null when unnamed. */
  by: string | null;
  /** The sheet's today when it was given (yyyy-mm-dd). */
  on: string;
  /** The claim's due as computed then, two decimals; null when it had none. */
  due: string | null;
}

export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID' | 'DELETED' | 'REVIEW';

/** A change of a claim's status. */
export type ClaimAction = 'open' | 'settle' | 'void' | 'approve' | 'reject' | 'resettle' | 'delete' | 'restore' | 'review';

/** The fields of the claim form. A blank date takes the sheet's today. */
export interface ClaimInput {
  amount: string;
  date: string;
  note: string;
  /** For a correction (a negative amount), the number of the settled claim it corrects. */
  corrects: string;
  /** The claim's external reference (surrounding spaces removed; blank = none); unique on the sheet. */
  ref: string;
  /** The claim's tags, comma separated (each trimmed and lower-cased, repeats dropped). Not given = kept. */
  tags?: string;
}

/** A claim's amount: a number with at most two decimals; a negative one is a correction. */
export const CLAIM_AMOUNT_PATTERN = /^-?\d{1,12}(\.\d{1,2})?$/;

/** A number of 0.00 or more with at most two decimals. */
export const AMOUNT_PATTERN = /^\d{1,12}(\.\d{1,2})?$/;

/** The fields of the person form. */
export interface PersonInput {
  name: string;
  grade: string;
  /** The date the grade applies from (yyyy-mm-dd; blank = the sheet's today). Used by an edit. */
  gradeFrom?: string;
  /** The person's own terms in whole days (blank = none). */
  terms?: string;
  /** The date the terms apply from (yyyy-mm-dd; blank = from the beginning of time). */
  termsFrom?: string;
  /** The person's contact (blank = none). */
  contact?: string;
  /** The person's tags, comma separated (each trimmed and lower-cased, repeats dropped). Not given = kept. */
  tags?: string;
}

/** The people-list columns a user may switch off on their screen. */
export const PERSON_COLUMNS = [
  'claimed', 'due-total', 'excess', 'statement-count', 'stated-total', 'statement-date', 'overdue-count',
  'overdue-total', 'patrons', 'backing', 'hold', 'retired', 'terms', 'contact', 'aliases',
] as const;
export type PersonColumn = (typeof PERSON_COLUMNS)[number];

/** A locale a user may choose: how figures are shown to them. */
export type Locale = 'en' | 'de';

/** The locales a user may choose. */
export const LOCALES: readonly Locale[] = ['en', 'de'];

function isLocale(v: unknown): v is Locale {
  return v === 'en' || v === 'de';
}

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  /** The signed-in user's locale (en unless chosen); saved per user. Only how figures are shown changes. */
  readonly locale = signal<Locale>('en');
  readonly sheet = signal<Sheet | null>(null);
  /** The active sheet's grades (A, B and C before a sheet is loaded). */
  readonly grades = computed<readonly string[]>(() => this.sheet()?.grades ?? BUILT_IN_GRADES);
  /** Ids of the people this screen's user added by quick add since the sheet was last loaded; a restricted
   *  user's list keeps showing them until the sheet is loaded again. */
  readonly addedHere = signal<ReadonlySet<number>>(new Set());
  /** Whether retired people are listed; belongs to the screen, so loading a sheet leaves it as it is. */
  readonly showRetired = signal(false);
  /** How the people list is sorted on screen; belongs to the signed-in user's screen, so loading a sheet leaves it
   *  as it is. Only the order shown changes: list order (positions, rollups, actions) is unaffected. */
  readonly sortBy = signal<PersonSort>('added');
  /** The people-list columns switched off on this user's screen; only what is shown changes. */
  readonly hiddenColumns = signal<ReadonlySet<PersonColumn>>(new Set());

  /** Show or hide a people-list column on this screen. */
  showColumn(column: PersonColumn, on: boolean): void {
    this.hiddenColumns.update((s) => {
      const next = new Set(s);
      if (on) next.delete(column);
      else next.add(column);
      return next;
    });
  }
  /** The as-of date (yyyy-mm-dd) the sheet is shown as of; null = as it stands. Belongs to the signed-in user's
   *  screen, so loading a sheet leaves it as it is. While set, every change is refused. */
  readonly asOf = signal<string | null>(null);
  /** The preview date (yyyy-mm-dd): every figure on this screen is shown as if the sheet's today were that date,
   *  over the sheet's records as they stand; null = none. Belongs to the signed-in user's screen, so loading a sheet
   *  leaves it as it is. Changes still use the sheet's real today. */
  readonly preview = signal<string | null>(null);
  /** The ids of the claims selected for a bulk action; belongs to the screen. */
  readonly selectedClaims = signal<ReadonlySet<number>>(new Set());

  /** Select or unselect a claim for a bulk action. */
  selectClaim(claimId: number, on: boolean): void {
    const next = new Set(this.selectedClaims());
    if (on) next.add(claimId);
    else next.delete(claimId);
    this.selectedClaims.set(next);
  }

  /** The ids of the people selected for a bulk grade; belongs to the screen. */
  readonly selectedPeople = signal<ReadonlySet<number>>(new Set());

  /** Select or unselect a person for a bulk grade. */
  selectPerson(personId: number, on: boolean): void {
    const next = new Set(this.selectedPeople());
    if (on) next.add(personId);
    else next.delete(personId);
    this.selectedPeople.set(next);
  }

  /**
   * Give the selected people a grade from a date (yyyy-mm-dd; blank = the sheet's today), in list order, as the
   * person form would. Returns how many were changed, or an error. The selection is cleared once done.
   */
  async bulkGrade(grade: string, from: string): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const personIds = [...this.selectedPeople()];
    if (personIds.length === 0) return 'Select the people to grade.';
    if (!this.grades().includes(grade)) return 'The grade must be one of the sheet\'s grades.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; changed: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/bulk-grade`,
          { personIds, grade, from },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      this.selectedPeople.set(new Set());
      return result.changed;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The people could not be graded.';
    }
  }

  /**
   * Retire the selected people from a date (yyyy-mm-dd; blank = the sheet's today), in list order, as the row's
   * retire would. Returns how many were retired, or an error. The selection is cleared once done.
   */
  async bulkRetire(date: string): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const personIds = [...this.selectedPeople()];
    if (personIds.length === 0) return 'Select the people to retire.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; retired: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/bulk-retire`,
          { personIds, date },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      this.selectedPeople.set(new Set());
      return result.retired;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The people could not be retired.';
    }
  }

  /**
   * Hold the selected people from a date (yyyy-mm-dd; blank = the sheet's today) to an optional to-date, in list
   * order, as the row's hold would. Returns how many were held, or an error. The selection is cleared once done.
   */
  async bulkHold(from: string, to: string): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const personIds = [...this.selectedPeople()];
    if (personIds.length === 0) return 'Select the people to hold.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; held: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/bulk-hold`,
          { personIds, from, to },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      this.selectedPeople.set(new Set());
      return result.held;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The people could not be held.';
    }
  }

  /**
   * Open the selected claims together, numbered in list order; those that cannot be opened are left as they
   * are. Returns how many were opened and refused, or an error. The selection is cleared once done.
   */
  async bulkOpen(): Promise<{ opened: number; refused: number } | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const claimIds = [...this.selectedClaims()];
    if (claimIds.length === 0) return 'Select the claims to open.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; opened: number; refused: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-open`,
          { claimIds },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      this.selectedClaims.set(new Set());
      return { opened: result.opened, refused: result.refused };
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claims could not be opened.';
    }
  }

  /**
   * Settle the selected claims together, in list order, by the rules of a single settle; those that cannot be
   * settled are left as they are. Returns how many were settled and refused, or an error. The selection is
   * cleared once done.
   */
  async bulkSettle(): Promise<{ settled: number; refused: number } | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const claimIds = [...this.selectedClaims()];
    if (claimIds.length === 0) return 'Select the claims to settle.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; settled: number; refused: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-settle`,
          { claimIds },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      this.selectedClaims.set(new Set());
      return { settled: result.settled, refused: result.refused };
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claims could not be settled.';
    }
  }

  /**
   * Void the selected claims together with one reason (blank for none), in list order, by the rules of a single
   * void; those that cannot be voided are left as they are. Returns how many were voided and refused, or an
   * error. The selection is cleared once done.
   */
  async bulkVoid(reason: string): Promise<{ voided: number; refused: number } | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const claimIds = [...this.selectedClaims()];
    if (claimIds.length === 0) return 'Select the claims to void.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; voided: number; refused: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-void`,
          { claimIds, reason },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      this.selectedClaims.set(new Set());
      return { voided: result.voided, refused: result.refused };
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claims could not be voided.';
    }
  }

  /**
   * Move the selected claims to a person together, in list order, by the rules of a single move; those that
   * cannot be moved are left as they are. Returns how many were moved and refused, or an error. The selection
   * is cleared once done.
   */
  async bulkReassign(personId: number | null): Promise<{ reassigned: number; refused: number } | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (personId === null) return 'Choose the person to move the claims to.';
    const claimIds = [...this.selectedClaims()];
    if (claimIds.length === 0) return 'Select the claims to move.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; reassigned: number; refused: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-reassign`,
          { claimIds, personId },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      this.selectedClaims.set(new Set());
      return { reassigned: result.reassigned, refused: result.refused };
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claims could not be moved.';
    }
  }

  /**
   * Re-date the selected claims together to one date (yyyy-mm-dd), in list order, by the rules of a single
   * re-date; those that cannot be re-dated are left as they are. Returns how many were re-dated and refused, or
   * an error. The selection is cleared once done.
   */
  async bulkRedate(date: string): Promise<{ redated: number; refused: number } | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const d = date.trim();
    if (d === '') return 'Type the new date for the claims.';
    const claimIds = [...this.selectedClaims()];
    if (claimIds.length === 0) return 'Select the claims to re-date.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; redated: number; refused: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-redate`,
          { claimIds, date: d },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      this.selectedClaims.set(new Set());
      return { redated: result.redated, refused: result.refused };
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claims could not be re-dated.';
    }
  }

  /** Show the active sheet as of a date. Returns an error, or null once the sheet shows it. */
  async setAsOf(date: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const d = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d) || Number.isNaN(Date.parse(d))) return 'Type a date (yyyy-mm-dd).';
    const was = this.asOf();
    this.asOf.set(d);
    const err = await this.loadSheet(sheet.id);
    if (err) this.asOf.set(was);
    return err;
  }

  /** Show the active sheet as it stands again. Returns an error, or null once the sheet shows it. */
  async clearAsOf(): Promise<string | null> {
    const was = this.asOf();
    this.asOf.set(null);
    const sheet = this.sheet();
    if (!sheet) return null;
    const err = await this.loadSheet(sheet.id);
    if (err) this.asOf.set(was);
    return err;
  }

  /** Preview the active sheet as if its today were a date. Returns an error, or null once the sheet shows it. */
  async setPreview(date: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const d = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d) || Number.isNaN(Date.parse(d))) return 'Type a date (yyyy-mm-dd).';
    const was = this.preview();
    this.preview.set(d);
    const err = await this.loadSheet(sheet.id);
    if (err) this.preview.set(was);
    return err;
  }

  /** Stop previewing: show the sheet's figures on its real today again. Returns an error, or null once shown. */
  async clearPreview(): Promise<string | null> {
    const was = this.preview();
    this.preview.set(null);
    const sheet = this.sheet();
    if (!sheet) return null;
    const err = await this.loadSheet(sheet.id);
    if (err) this.preview.set(was);
    return err;
  }

  /** Sign in by name; there is no password. Returns an error message, or null when signed in. */
  signIn(name: string): string | null {
    const n = name.trim();
    if (!n) return 'Type a name to sign in.';
    this.user.set(n);
    this.hiddenColumns.set(new Set());
    this.locale.set('en');
    void this.loadLocale(n);
    return null;
  }

  /** Read the user's saved locale (en unless chosen). */
  private async loadLocale(user: string): Promise<void> {
    try {
      const r = await firstValueFrom(
        this.http.get<{ locale: string }>(`/api/users/${encodeURIComponent(user)}/locale`),
      );
      if (this.user() === user && isLocale(r.locale)) this.locale.set(r.locale);
    } catch {
      // keep en
    }
  }

  /** Save the signed-in user's locale. Returns an error, or null once saved. */
  async setLocale(locale: string): Promise<string | null> {
    const user = this.user();
    if (!user) return 'Sign in first.';
    if (!isLocale(locale)) return 'The locale must be en or de.';
    try {
      const r = await firstValueFrom(
        this.http.put<{ locale: string }>(`/api/users/${encodeURIComponent(user)}/locale`, { locale }),
      );
      if (isLocale(r.locale)) this.locale.set(r.locale);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The locale could not be saved.';
    }
  }

  /** Load a sheet by id; one never loaded before starts empty. Returns an error, or null. */
  async loadSheet(id: string): Promise<string | null> {
    const s = id.trim();
    if (!s) return 'Type a sheet id to load.';
    try {
      const sheet = await firstValueFrom(
        this.http.get<Sheet>(`/api/sheets/${encodeURIComponent(s)}`, {
          headers: { 'X-User': this.user() ?? '' },
        }),
      );
      if (this.sheet()?.id !== sheet.id) {
        this.selectedClaims.set(new Set());
        this.selectedPeople.set(new Set());
      }
      this.addedHere.set(new Set());
      this.sheet.set(sheet);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The sheet could not be loaded.';
    }
  }

  /** The active sheet's audit lines as the audit file holds them, newest first; with a name, only the lines
   *  about that person. Returns the lines, or an error. */
  async auditLines(filter: string): Promise<string[] | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const res = await firstValueFrom(
        this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/audit`, {
          params: { filter: filter.trim() },
          headers: { 'X-User': this.user() ?? '' },
        }),
      );
      return res.lines;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The audit could not be shown.';
    }
  }

  /** The sheet's activity: one line <user> <EVENT> <count> per user and event, sorted by user then event.
   *  Returns the lines, or an error. */
  async activityLines(): Promise<string[] | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const res = await firstValueFrom(
        this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/activity`, {
          headers: { 'X-User': this.user() ?? '' },
        }),
      );
      return res.lines;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The activity could not be shown.';
    }
  }

  /** A claim's timeline: the audit lines about it as the audit file holds them, newest first. Returns the lines,
   *  or an error. */
  async claimTimeline(claimId: number): Promise<string[] | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const res = await firstValueFrom(
        this.http.get<{ lines: string[] }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/timeline`,
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      return res.lines;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The timeline could not be shown.';
    }
  }

  /**
   * Search the active sheet's tree (this sheet and its ancestors and descendants) for the people whose name or an
   * alias contains the text, case ignored: lines `<sheet id> <name> <due-total>`. Returns the lines, or an error.
   */
  async searchTree(text: string): Promise<string[] | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const res = await firstValueFrom(
        this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/search`, {
          params: { text: text.trim() },
          headers: { 'X-User': this.user() ?? '' },
        }),
      );
      return res.lines;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The search could not be run.';
    }
  }

  /**
   * The people of the active sheet's tree (this sheet and its ancestors and descendants): rows
   * `[sheet id, name, grade, due-total]`, this sheet's people first in list order, then the other sheets' by sheet id.
   * Returns the rows, or an error.
   */
  async treePeople(): Promise<string[][] | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const res = await firstValueFrom(
        this.http.get<{ rows: string[][] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/tree-people`, {
          headers: { 'X-User': this.user() ?? '' },
        }),
      );
      return res.rows;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The tree could not be exported.';
    }
  }

  /**
   * Compare the active sheet with another: lines `<grade> <this due-total> <other due-total>`, one per grade; none
   * when the other sheet does not exist. Returns the lines, or an error.
   */
  async compareSheet(other: string): Promise<string[] | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const res = await firstValueFrom(
        this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/compare`, {
          params: { other: other.trim() },
          headers: { 'X-User': this.user() ?? '' },
        }),
      );
      return res.lines;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The sheets could not be compared.';
    }
  }

  /** Change the active sheet's today. Returns an error, or null once the sheet shows it. */
  async setToday(date: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const d = date.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) return 'Type a date (yyyy-mm-dd).';
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/today`,
          { date: d },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'Today could not be changed.';
    }
  }

  /** Archive the active sheet (a steward only). Returns an error, or null once the sheet shows it archived. */
  async archive(): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/archive`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The sheet could not be archived.';
    }
  }

  /** Clone the active sheet to another, unused id (a steward only). Returns an error, or null once cloned. */
  async cloneSheet(to: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const t = to.trim();
    if (!t) return 'Enter the id of the sheet to clone to.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/clone`,
          { to: t },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The sheet could not be cloned.';
    }
  }

  /** Set a grade's rate on the active sheet. Returns an error, or null once the sheet shows it. */
  async setRate(grade: string, rate: string, from: string, to: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!this.grades().includes(grade)) return 'The grade must be one of the sheet\'s grades.';
    const r = rate.trim();
    if (!r) return 'A rate is required.';
    if (!RATE_PATTERN.test(r)) return 'The rate must be a percent of 0.00 or more with at most two decimals.';
    const f = from.trim();
    if (f && !/^\d{4}-\d{2}-\d{2}$/.test(f)) return 'The from-date must be a date (yyyy-mm-dd).';
    const t = to.trim();
    if (t && !/^\d{4}-\d{2}-\d{2}$/.test(t)) return 'The to-date must be a date (yyyy-mm-dd).';
    if (f && t && t < f) return 'The to-date must not be before the from-date.';
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/rates`,
          { grade, rate: r, from: f, to: t },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The rate could not be set.';
    }
  }

  /** A steward withdraws the newest version of a grade's rate for a from-date (null = from the start). */
  async withdrawRate(grade: string, from: string | null): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/rates/withdraw`,
          { grade, from: from ?? '' },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The rate could not be withdrawn.';
    }
  }

  /**
   * Preview a candidate rate for a grade: how many OPEN and PENDING claims of people on that grade would show a
   * different due were the rate to apply on every date, and the sum of the differences. Saves nothing.
   */
  async previewRate(grade: string, rate: string): Promise<{ count: number; diff: string } | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!this.grades().includes(grade)) return 'The grade must be one of the sheet\'s grades.';
    const r = rate.trim();
    if (!r) return 'A rate is required.';
    if (!RATE_PATTERN.test(r)) return 'The rate must be a percent of 0.00 or more with at most two decimals.';
    try {
      return await firstValueFrom(
        this.http.post<{ count: number; diff: string }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/rate-preview`,
          { grade, rate: r },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The rate could not be previewed.';
    }
  }

  /** Assign a role (clerk, steward, viewer or restricted) to a user name. Returns an error, or null once the sheet shows it. */
  async setRole(user: string, role: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const u = user.trim();
    if (!u) return 'A user name is required.';
    const r = role.trim();
    if (r !== 'clerk' && r !== 'steward' && r !== 'viewer' && r !== 'restricted')
      return 'The role must be clerk, steward, viewer or restricted.';
    return this.putSheet('/roles', { user: u, role: r }, 'The role could not be set.');
  }

  /** Delegate the steward role to a user from a date (blank = the sheet's today) to a date, inclusive. Returns
   *  an error, or null once the sheet shows it. */
  async delegate(user: string, from: string, to: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const u = user.trim();
    if (!u) return 'A user name is required.';
    const f = from.trim();
    const t = to.trim();
    if (f && !/^\d{4}-\d{2}-\d{2}$/.test(f)) return 'The from-date must be a date (yyyy-mm-dd).';
    if (!t) return 'A to-date is required.';
    if (!/^\d{4}-\d{2}-\d{2}$/.test(t)) return 'The to-date must be a date (yyyy-mm-dd).';
    if (t < (f || sheet.today)) return 'The to-date must not be before the from-date.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/delegations`,
          { user: u, from: f, to: t },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The delegation could not be made.';
    }
  }

  /** Add a holiday to the sheet. Returns an error, or null once the sheet shows it. */
  async addHoliday(date: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const d = date.trim();
    if (!d) return 'A date is required.';
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) return 'The date must be a date (yyyy-mm-dd).';
    if ((sheet.holidays ?? []).includes(d)) return `${d} is already a holiday.`;
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/holidays`,
          { date: d },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The holiday could not be added.';
    }
  }

  /** Add a grade (one to three capital letters, not yet a grade) to the active sheet. Returns an error, or null. */
  async addGrade(grade: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const g = grade.trim();
    if (!/^[A-Z]{1,3}$/.test(g)) return 'A grade must be one to three capital letters.';
    if (this.grades().includes(g)) return `The grade ${g} is already a grade.`;
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/grades`,
          { grade: g },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The grade could not be added.';
    }
  }

  /** Retire a grade on the sheet. Returns an error, or null once the sheet shows it retired. */
  async retireGrade(grade: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const g = grade.trim();
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/grade-retire`,
          { grade: g },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The grade could not be retired.';
    }
  }

  /**
   * Merge a grade into another (steward only): everyone whose grade today is the merged grade gets the other from
   * the sheet's today. Returns how many people were moved, or an error.
   */
  async mergeGrade(from: string, into: string): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; merged: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/grade-merge`,
          { from: from.trim(), into: into.trim() },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      return result.merged;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The grades could not be merged.';
    }
  }

  /** Save a claim template (replacing one of the same name). Returns an error, or null once the sheet shows it. */
  async saveTemplate(name: string, amount: string, note: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const n = name.trim();
    if (!n) return 'A template name is required.';
    const a = amount.trim();
    if (!a) return 'An amount is required.';
    if (!CLAIM_AMOUNT_PATTERN.test(a)) return 'The amount must be a number with at most two decimals.';
    if (a.startsWith('-')) return 'A correction must name, by number, the settled claim it corrects.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/templates`,
          { name: n, amount: a, note },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The template could not be saved.';
    }
  }

  /** Add a DRAFT claim to a person from a template as it is now. Returns an error, or null once the sheet shows it. */
  async addClaimFromTemplate(personId: number, template: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!template) return 'Choose a template.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/claims/template`,
          { template },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim could not be added.';
    }
  }

  /** Add a pool to the sheet. Returns an error, or null once the sheet shows it. */
  async addPool(name: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const n = name.trim();
    if (!n) return 'A pool name is required.';
    if ((sheet.pools ?? []).some((p) => p.name === n)) return `"${n}" is already a pool.`;
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/pools`,
          { name: n },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The pool could not be added.';
    }
  }

  /** Add a person (their id) or another pool ("pool:<name>") to a pool with a share percent. Returns an error,
   *  or null once the sheet shows it. */
  async addPoolMember(pool: string, member: string, share: string, from = '', to = ''): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!member) return 'Choose a member.';
    const memberPool = member.startsWith('pool:') ? member.slice('pool:'.length) : null;
    const personId = memberPool === null ? Number(member) : null;
    const s = share.trim();
    if (!/^\d{1,3}(\.\d{1,2})?$/.test(s)) return 'The share must be a number with at most two decimals.';
    const v = Number(s);
    if (!(v > 0) || v > 100) return 'The share must be more than 0.00 and at most 100.00.';
    const f = from.trim();
    const t = to.trim();
    const date = /^\d{4}-\d{2}-\d{2}$/;
    if (f && !date.test(f)) return 'The from-date must be a date (yyyy-mm-dd).';
    if (t && !date.test(t)) return 'The to-date must be a date (yyyy-mm-dd).';
    if (f && t && t < f) return 'The to-date cannot be before the from-date.';
    const p = (sheet.pools ?? []).find((x) => x.name === pool);
    if (personId !== null && p?.members.some((m) => m.personId === personId)) {
      return 'That person is already in the pool.';
    }
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/pool-members`,
          { pool, personId, memberPool, share: s, from: f || null, to: t || null },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The member could not be added.';
    }
  }

  /** Add a crew with a lead (a person's id). Returns an error, or null once the sheet shows it. */
  async addCrew(name: string, leadId: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const n = name.trim();
    if (!n) return 'A crew name is required.';
    if (!leadId) return 'Choose a lead.';
    if ((sheet.crews ?? []).some((c) => c.name === n)) return `"${n}" is already a crew.`;
    if ((sheet.pools ?? []).some((p) => p.name === n)) return `"${n}" is already a pool.`;
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/crews`,
          { name: n, leadId: Number(leadId) },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The crew could not be added.';
    }
  }

  /** Add a person (their id) to a crew. Returns an error, or null once the sheet shows it. */
  async addCrewMember(crew: string, personId: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!personId) return 'Choose a person.';
    const id = Number(personId);
    const c = (sheet.crews ?? []).find((x) => x.name === crew);
    if (c && c.leadId === id) return 'That person is the crew\'s lead.';
    if (c && c.members.some((m) => m.personId === id)) return 'That person is already in the crew.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/crew-members`,
          { crew, personId: id },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The member could not be added.';
    }
  }

  /** Add a note to the sheet. Returns an error, or null once the sheet shows it. */
  async addNote(text: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const t = text.trim();
    if (!t) return 'A note cannot be blank.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/notes`,
          { text: t },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The note could not be added.';
    }
  }

  /** Add a void reason to the sheet's list. Returns an error, or null once the sheet shows it. */
  async addVoidReason(reason: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const r = reason.trim();
    if (!r) return 'A reason is required.';
    if ((sheet.voidReasons ?? []).some((v) => v.reason === r)) return `"${r}" is already a void reason.`;
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/void-reasons`,
          { reason: r },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The void reason could not be added.';
    }
  }

  /** Save the clerk limit (blank = no limit). Returns an error, or null once the sheet shows it. */
  /** Save the settings given; a setting left undefined is not changed. */
  async saveSettings(changes: {
    clerkLimit?: string;
    floor?: string;
    terms?: string;
    latePct?: string;
    policyDate?: string;
    rounding?: string;
    periodNumberingFrom?: string;
    gradeTerms?: Record<string, string>;
    gradeGrace?: Record<string, string>;
    gradeProofThreshold?: Record<string, string>;
    gradeClerkLimit?: Record<string, string>;
    cap?: string;
    proofThreshold?: string;
    noteThreshold?: string;
    reviewThreshold?: string;
    graceDays?: string;
    escalateAfter?: string;
    scoreMid?: string;
    scoreHigh?: string;
    scoreLog?: string;
    reviewSla?: string;
    pendingSla?: string;
    maxOpen?: string;
    entryDate?: string;
    pot?: string;
    alertThreshold?: string;
    parent?: string;
    /** The fiscal year start month (1 to 12). */
    fiscalStartMonth?: string;
    /** The proof kinds (a comma separated list of receipt, photo; blank = none). */
    proofKinds?: string;
    /** The default grade (A, B or C; blank = A). */
    defaultGrade?: string;
    /** The roles (comma separated; blank = the standing rule) to save, by action. */
    permissions?: Record<string, string>;
    /** The from-date of each dated setting saved, by setting key (blank = the sheet's today). */
    from?: Record<string, string>;
  }): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const body: {
      clerkLimit?: string;
      floor?: string;
      terms?: string;
      latePct?: string;
      policyDate?: string;
      rounding?: string;
      periodNumberingFrom?: string;
      gradeTerms?: Record<string, string>;
      gradeGrace?: Record<string, string>;
      gradeProofThreshold?: Record<string, string>;
    gradeClerkLimit?: Record<string, string>;
      cap?: string;
      proofThreshold?: string;
      noteThreshold?: string;
      reviewThreshold?: string;
      graceDays?: string;
      escalateAfter?: string;
      scoreMid?: string;
      scoreHigh?: string;
      scoreLog?: string;
      reviewSla?: string;
      pendingSla?: string;
      maxOpen?: string;
      entryDate?: string;
      pot?: string;
      alertThreshold?: string;
      parent?: string;
      fiscalStartMonth?: string;
      proofKinds?: string;
      defaultGrade?: string;
      permissions?: Record<string, string>;
      from?: Record<string, string>;
    } = {};
    if (changes.clerkLimit !== undefined) {
      const l = changes.clerkLimit.trim();
      if (l && !AMOUNT_PATTERN.test(l)) return 'The clerk limit must be a number of 0.00 or more with at most two decimals, or blank.';
      body.clerkLimit = l;
    }
    if (changes.floor !== undefined) {
      const f = changes.floor.trim();
      if (!AMOUNT_PATTERN.test(f)) return 'The floor must be a number of 0.00 or more with at most two decimals.';
      body.floor = f;
    }
    if (changes.terms !== undefined) {
      const t = changes.terms.trim();
      if (!/^\d{1,4}$/.test(t)) return 'The terms must be a whole number of days, 0 or more.';
      body.terms = t;
    }
    for (const [grade, text] of Object.entries(changes.gradeTerms ?? {})) {
      const t = text.trim();
      if (t && !/^\d{1,4}$/.test(t))
        return `The terms for grade ${grade} must be a whole number of days, 0 or more, or blank.`;
      body.gradeTerms = { ...(body.gradeTerms ?? {}), [grade]: t };
    }
    for (const [grade, text] of Object.entries(changes.gradeGrace ?? {})) {
      const t = text.trim();
      if (t && !/^\d{1,4}$/.test(t))
        return `The grace for grade ${grade} must be a whole number of days, 0 or more, or blank.`;
      body.gradeGrace = { ...(body.gradeGrace ?? {}), [grade]: t };
    }
    for (const [grade, text] of Object.entries(changes.gradeProofThreshold ?? {})) {
      const t = text.trim();
      if (t && !AMOUNT_PATTERN.test(t))
        return `The proof threshold for grade ${grade} must be a number of 0.00 or more with at most two decimals, or blank.`;
      body.gradeProofThreshold = { ...(body.gradeProofThreshold ?? {}), [grade]: t };
    }
    for (const [grade, text] of Object.entries(changes.gradeClerkLimit ?? {})) {
      const t = text.trim();
      if (t && !AMOUNT_PATTERN.test(t))
        return `The clerk limit for grade ${grade} must be a number of 0.00 or more with at most two decimals, or blank.`;
      body.gradeClerkLimit = { ...(body.gradeClerkLimit ?? {}), [grade]: t };
    }
    if (changes.latePct !== undefined) {
      const p = changes.latePct.trim();
      if (!/^\d{1,5}(\.\d{1,2})?$/.test(p)) return 'The late percent must be a percent of 0.00 or more with at most two decimals.';
      body.latePct = p;
    }
    if (changes.policyDate !== undefined) {
      const d = changes.policyDate.trim();
      if (d && !/^\d{4}-\d{2}-\d{2}$/.test(d)) return 'The policy date must be a date (yyyy-mm-dd), or blank.';
      body.policyDate = d;
    }
    if (changes.rounding !== undefined) {
      const r = changes.rounding.trim();
      if (r && r !== 'half-up' && r !== 'half-even') return 'The rounding mode must be half-up or half-even, or blank.';
      body.rounding = r;
    }
    if (changes.periodNumberingFrom !== undefined) {
      const d = changes.periodNumberingFrom.trim();
      if (d && !/^\d{4}-\d{2}-\d{2}$/.test(d))
        return 'The period numbering from-date must be a date (yyyy-mm-dd), or blank.';
      body.periodNumberingFrom = d;
    }
    if (changes.cap !== undefined) {
      const c = changes.cap.trim();
      if (c && !AMOUNT_PATTERN.test(c)) return 'The cap must be a number of 0.00 or more with at most two decimals, or blank.';
      body.cap = c;
    }
    if (changes.proofThreshold !== undefined) {
      const t = changes.proofThreshold.trim();
      if (t && !AMOUNT_PATTERN.test(t))
        return 'The proof threshold must be a number of 0.00 or more with at most two decimals, or blank.';
      body.proofThreshold = t;
    }
    if (changes.noteThreshold !== undefined) {
      const t = changes.noteThreshold.trim();
      if (t && !AMOUNT_PATTERN.test(t))
        return 'The note threshold must be a number of 0.00 or more with at most two decimals, or blank.';
      body.noteThreshold = t;
    }
    if (changes.reviewThreshold !== undefined) {
      const t = changes.reviewThreshold.trim();
      if (t && !AMOUNT_PATTERN.test(t))
        return 'The review threshold must be a number of 0.00 or more with at most two decimals, or blank.';
      body.reviewThreshold = t;
    }
    if (changes.graceDays !== undefined) {
      const g = changes.graceDays.trim();
      if (g && !/^\d{1,4}$/.test(g)) return 'The grace days must be a whole number of days, 0 or more, or blank.';
      body.graceDays = g;
    }
    if (changes.escalateAfter !== undefined) {
      const g = changes.escalateAfter.trim();
      if (g && !/^\d{1,4}$/.test(g))
        return 'The escalation gap must be a whole number of days, 0 or more, or blank.';
      body.escalateAfter = g;
    }
    if (changes.scoreMid !== undefined) {
      const g = changes.scoreMid.trim();
      if (g && !/^-?\d{1,9}$/.test(g)) return 'The mid score threshold must be a whole number, or blank.';
      body.scoreMid = g;
    }
    if (changes.scoreHigh !== undefined) {
      const g = changes.scoreHigh.trim();
      if (g && !/^-?\d{1,9}$/.test(g)) return 'The high score threshold must be a whole number, or blank.';
      body.scoreHigh = g;
    }
    if (changes.scoreLog !== undefined) {
      const g = changes.scoreLog.trim();
      if (g && g !== 'on') return 'The score log must be on, or blank.';
      body.scoreLog = g;
    }
    if (changes.reviewSla !== undefined) {
      const g = changes.reviewSla.trim();
      if (g && !/^\d{1,4}$/.test(g)) return 'The review SLA must be a whole number of days, 0 or more, or blank.';
      body.reviewSla = g;
    }
    if (changes.pendingSla !== undefined) {
      const g = changes.pendingSla.trim();
      if (g && !/^\d{1,4}$/.test(g)) return 'The pending SLA must be a whole number of days, 0 or more, or blank.';
      body.pendingSla = g;
    }
    if (changes.maxOpen !== undefined) {
      const g = changes.maxOpen.trim();
      if (g && !/^\d{1,6}$/.test(g)) return 'The maximum of open claims must be a whole number, 0 or more, or blank.';
      body.maxOpen = g;
    }
    if (changes.entryDate !== undefined) {
      const d = changes.entryDate.trim();
      if (d && !/^\d{4}-\d{2}-\d{2}$/.test(d)) return 'The entry date must be a date (yyyy-mm-dd), or blank.';
      body.entryDate = d;
    }
    if (changes.pot !== undefined) {
      const p = changes.pot.trim();
      if (p && !AMOUNT_PATTERN.test(p)) return 'The pot must be a number of 0.00 or more with at most two decimals, or blank.';
      body.pot = p;
    }
    if (changes.alertThreshold !== undefined) {
      const t = changes.alertThreshold.trim();
      if (t && !AMOUNT_PATTERN.test(t))
        return 'The alert threshold must be a number of 0.00 or more with at most two decimals, or blank.';
      body.alertThreshold = t;
    }
    if (changes.parent !== undefined) {
      body.parent = changes.parent.trim();
    }
    if (changes.fiscalStartMonth !== undefined) {
      const m = changes.fiscalStartMonth.trim();
      if (!/^\d{1,2}$/.test(m) || Number(m) < 1 || Number(m) > 12)
        return 'The fiscal year start month must be a whole number from 1 to 12.';
      body.fiscalStartMonth = m;
    }
    if (changes.proofKinds !== undefined) {
      const t = changes.proofKinds.trim();
      const kinds = t === '' ? [] : t.split(',').map((k) => k.trim());
      if (kinds.some((k, i) => !PROOF_KINDS.includes(k) || kinds.indexOf(k) !== i))
        return 'The proof kinds must be a comma separated list of receipt, photo, each at most once, or blank.';
      body.proofKinds = kinds.join(',');
    }
    if (changes.defaultGrade !== undefined) {
      const g = changes.defaultGrade.trim();
      if (g !== '' && !this.grades().includes(g)) return 'The default grade must be one of the sheet\'s grades, or blank.';
      body.defaultGrade = g;
    }
    for (const [action, text] of Object.entries(changes.permissions ?? {})) {
      const roles = text.split(',').map((r) => r.trim()).filter((r) => r !== '');
      if (roles.some((r) => r !== 'clerk' && r !== 'steward'))
        return `The roles for ${action} must be a comma separated list of clerk and steward, or blank.`;
      body.permissions = { ...(body.permissions ?? {}), [action]: text.trim() };
    }
    for (const [key, text] of Object.entries(changes.from ?? {})) {
      const d = text.trim();
      if (!d) continue;
      if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) return 'The from-date must be a date (yyyy-mm-dd), or blank.';
      body.from = { ...(body.from ?? {}), [key]: d };
    }
    if (
      body.cap === undefined &&
      body.proofThreshold === undefined &&
      body.noteThreshold === undefined &&
      body.reviewThreshold === undefined &&
      body.graceDays === undefined &&
      body.escalateAfter === undefined &&
      body.scoreMid === undefined &&
      body.scoreHigh === undefined &&
      body.scoreLog === undefined &&
      body.reviewSla === undefined &&
      body.pendingSla === undefined &&
      body.maxOpen === undefined &&
      body.entryDate === undefined &&
      body.pot === undefined &&
      body.alertThreshold === undefined &&
      body.parent === undefined &&
      body.fiscalStartMonth === undefined &&
      body.proofKinds === undefined &&
      body.defaultGrade === undefined &&
      body.permissions === undefined &&
      body.clerkLimit === undefined &&
      body.floor === undefined &&
      body.terms === undefined &&
      body.gradeTerms === undefined &&
      body.gradeGrace === undefined &&
      body.gradeProofThreshold === undefined &&
      body.gradeClerkLimit === undefined &&
      body.latePct === undefined &&
      body.policyDate === undefined &&
      body.rounding === undefined &&
      body.periodNumberingFrom === undefined
    )
      return null;
    return this.putSheet('/settings', body, 'The settings could not be saved.');
  }

  private async putSheet(path: string, body: object, fallback: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(sheet.id)}${path}`, body, {
          headers: { 'X-User': this.user() ?? '' },
        }),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || fallback;
    }
  }

  /** Add a period to the active sheet. Returns an error, or null once the sheet shows it. */
  async addPeriod(p: PeriodInput): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const name = p.name.trim();
    if (!name) return 'A period name is required.';
    const from = p.from.trim();
    const to = p.to.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(from)) return 'The from-date must be a date (yyyy-mm-dd).';
    if (!/^\d{4}-\d{2}-\d{2}$/.test(to)) return 'The to-date must be a date (yyyy-mm-dd).';
    if (to < from) return 'The to-date must be on or after the from-date.';
    const cap = (p.cap ?? '').trim();
    if (cap !== '' && (!/^\d+$/.test(cap) || Number(cap) < 1)) return 'The cap must be a whole number of 1 or more.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods`,
          { name, from, to, cap },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The period could not be added.';
    }
  }

  /**
   * Generate one period per calendar month from the from-date's month to the to-date's month (blank is the
   * sheet's today). Months already taken or overlapping a period are left out. Returns how many were made, or an
   * error.
   */
  async generatePeriods(f: { from: string; to: string }): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const from = f.from.trim();
    const to = f.to.trim();
    if (from && !/^\d{4}-\d{2}-\d{2}$/.test(from)) return 'The from-date must be a date (yyyy-mm-dd).';
    if (to && !/^\d{4}-\d{2}-\d{2}$/.test(to)) return 'The to-date must be a date (yyyy-mm-dd).';
    if (from && to && to < from) return 'The to-date must be on or after the from-date.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/generate`,
          { from, to },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      return result.made;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The periods could not be generated.';
    }
  }

  /**
   * Generate the twelve monthly periods of a fiscal year (yyyy, as in FY<yyyy>) the way the period generator does.
   * Returns how many were made, or an error.
   */
  async generateQuarters(year: string): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const y = year.trim();
    if (!/^\d{4}$/.test(y) || Number(y) < 1) return 'The year must be a year (yyyy).';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/generate-quarters`,
          { year: y },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      return result.made;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The quarters could not be generated.';
    }
  }

  async generateFiscalYear(year: string): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const y = year.trim();
    if (!/^\d{4}$/.test(y)) return 'The fiscal year must be a year (yyyy).';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/generate-fy`,
          { year: y },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      return result.made;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The fiscal year could not be generated.';
    }
  }

  /**
   * Roll a fiscal year over (a steward's action): generate the next fiscal year's periods and carry each
   * person's open figure into its first period. Returns how many periods were made, or an error.
   */
  async rollover(year: string): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const y = year.trim();
    if (!/^\d{4}$/.test(y) || Number(y) < 1) return 'The fiscal year must be a year (yyyy).';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/rollover`,
          { year: y },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      return result.made;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The year could not be rolled over.';
    }
  }

  /**
   * Undo the last rollover (a steward's action, the same sheet-today it was made): its periods are removed and
   * the opening balances it set taken back. Returns an error, or null once the sheet shows it undone.
   */
  async undoRollover(): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/rollover-undo`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The rollover could not be undone.';
    }
  }

  /** Add a person to the active sheet. Returns an error, or null once the sheet shows them. */
  addPerson(p: PersonInput): Promise<string | null> {
    return this.savePerson('post', '/people', p, 'The person could not be added.');
  }

  /**
   * Change a person on the active sheet, as of the version the editor loaded. Returns an error, or null
   * once the sheet shows it. When someone else saved the person since, the save is refused and the
   * sheet is re-loaded so it holds the person's current values.
   */
  async updatePerson(id: number, p: PersonInput, version: number): Promise<string | null> {
    return this.savePerson('put', `/people/${id}`, p, 'The person could not be saved.', version);
  }

  /**
   * Take a person's statement on the active sheet, as of a date (yyyy-mm-dd; blank = now). Returns an error,
   * or null once the sheet shows it.
   */
  async takeStatement(personId: number, asOf = ''): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/statement`,
          asOf ? { asOf } : {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The statement could not be taken.';
    }
  }

  /**
   * Cancel a person's last statement on the active sheet (a steward only). Returns an error, or null once
   * the sheet shows it.
   */
  async cancelStatement(personId: number): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/unstate`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The statement could not be cancelled.';
    }
  }

  /**
   * Unretire a retired person on the active sheet, on the sheet's today. Returns an error, or null once the sheet
   * shows it.
   */
  async unretirePerson(personId: number): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/unretire`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The person could not be unretired.';
    }
  }

  /**
   * Retire a person on the active sheet from a date (blank = the sheet's today). Returns an error, or null
   * once the sheet shows it.
   */
  async retirePerson(personId: number, date: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const d = date.trim();
    if (d && !/^\d{4}-\d{2}-\d{2}$/.test(d)) return 'The retirement date must be a date (yyyy-mm-dd).';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/retire`,
          { date: d },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The person could not be retired.';
    }
  }

  /** Flag a person with a reason until a date (a steward's action). Returns an error, or null once the sheet shows it. */
  async flagPerson(personId: number, reason: string, until: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!reason.trim()) return 'A flag needs a reason.';
    const d = until.trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(d)) return 'The flag\'s until date must be a date (yyyy-mm-dd).';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/flag`,
          { reason, until: d },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The person could not be flagged.';
    }
  }

  /** Set a person's approver (blank clears it). Returns an error, or null once the sheet shows it. */
  async setApprover(personId: number, user: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/approver`,
          { user: user.trim() },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The approver could not be set.';
    }
  }

  /** Merge a person into another (a steward's action). Returns an error, or null once the sheet shows it. */
  async mergePerson(personId: number, intoId: number | null): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (intoId === null) return 'Choose the person to merge into.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/merge`,
          { into: intoId },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The person could not be merged.';
    }
  }

  /**
   * Undo the last merge into a person (the steward who made it, on the same sheet-today). Returns an error, or null
   * once the sheet shows the merged person back.
   */
  async undoMerge(personId: number): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/merge-undo`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The merge could not be undone.';
    }
  }

  /**
   * Transfer a person to another sheet by id (a steward's action). Returns an error, or null once the sheet
   * shows them gone.
   */
  async transferPerson(personId: number, to: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (to.trim() === '') return 'Enter the id of the sheet to transfer to.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/transfer`,
          { to: to.trim() },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The person could not be transferred.';
    }
  }

  /**
   * Undo the transfer that brought a person to this sheet today (a steward's action): they go back to the sheet
   * they came from. Returns an error, or null once the sheet shows them gone.
   */
  async undoTransfer(personId: number): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/transfer-undo`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The transfer could not be undone.';
    }
  }

  /**
   * Start (true) or stop (false) watching a person as the signed-in user. Returns an error, or null once
   * the sheet shows it.
   */
  async watchPerson(personId: number, on: boolean): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/watch`,
          { on },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The watch could not be changed.';
    }
  }

  /**
   * Swap a person with the one above ('up') or below ('down') them in the list. Returns an error, or null once
   * the sheet shows it.
   */
  async movePerson(personId: number, direction: 'up' | 'down'): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/move`,
          { direction },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The person could not be moved.';
    }
  }

  /**
   * Put a person on hold from a date (blank = the sheet's today) to an optional to-date (blank = none).
   * Returns an error, or null once the sheet shows it.
   */
  async addHold(personId: number, from: string, to: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const f = from.trim();
    const t = to.trim();
    if (f && !/^\d{4}-\d{2}-\d{2}$/.test(f)) return "The hold's from-date must be a date (yyyy-mm-dd).";
    if (t && !/^\d{4}-\d{2}-\d{2}$/.test(t)) return "The hold's to-date must be a date (yyyy-mm-dd).";
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/hold`,
          { from: f, to: t },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The person could not be held.';
    }
  }

  /** Add a plan to a person. Returns an error, or null once the sheet shows it. */
  async addPlan(personId: number, f: PlanInput): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/plans`,
          { amount: f.amount, start: f.start, every: f.every, day: f.day, end: f.end, sheet: f.sheet },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The plan could not be added.';
    }
  }

  /** Pause (true) or resume (false) a plan. Returns an error, or null once the sheet shows it. */
  async pausePlan(planId: number, pause: boolean): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/plans/${planId}/${pause ? 'pause' : 'resume'}`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || (pause ? 'The plan could not be paused.' : 'The plan could not be resumed.');
    }
  }

  /** Change a plan's amount. Returns an error, or null once the sheet shows it. */
  async changePlanAmount(planId: number, amount: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/plans/${planId}/amount`,
          { amount },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The plan amount could not be changed.';
    }
  }

  /** Generate the plans' claims. Returns how many were made, or an error. */
  async generatePlans(): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; made: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/plans/generate`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      return result.made;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The plans could not be generated.';
    }
  }

  /** Add an alias to a person. Returns an error, or null once the sheet shows it. */
  async addAlias(personId: number, alias: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (alias.trim() === '') return 'An alias is required.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/aliases`,
          { alias },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The alias could not be added.';
    }
  }

  /** Name another person as a person's patron. Returns an error, or null once the sheet shows it. */
  async addPatron(personId: number, patronId: number | null): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (patronId === null) return 'Choose a patron.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/${personId}/patrons`,
          { patronId },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The patron could not be added.';
    }
  }

  /** Close a period of the active sheet. Returns an error, or null once the sheet shows it closed. */
  async closePeriod(name: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/close`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The period could not be closed.';
    }
  }

  /** Soft-close a period of the active sheet. Returns an error, or null once the sheet shows it soft-closed. */
  async softClosePeriod(name: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/soft-close`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The period could not be soft-closed.';
    }
  }

  /** Lock (or unlock) a period of the active sheet (stewards only). Returns an error, or null once it shows so. */
  async lockPeriod(name: string, lock: boolean): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/${lock ? 'lock' : 'unlock'}`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || (lock ? 'The period could not be locked.' : 'The period could not be unlocked.');
    }
  }

  /** Reopen a closed period of the active sheet (stewards only). Returns an error, or null once it shows open. */
  async reopenPeriod(name: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/reopen`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The period could not be reopened.';
    }
  }

  /** Add a claim to a person on the active sheet. Returns an error, or null once the sheet shows it. */
  addClaim(personId: number, c: ClaimInput): Promise<string | null> {
    return this.saveClaim('post', `/people/${personId}/claims`, c, 'The claim could not be added.');
  }

  /**
   * Quick-add a DRAFT claim of {@code amount}, dated the sheet's today, for the named person, adding them
   * with grade A first when the name is not on the sheet. Returns an error, or null once the sheet shows it.
   */
  async quickAdd(name: string, amount: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!name.trim()) return 'A name is required.';
    const a = amount.trim();
    if (!a) return 'An amount is required.';
    if (!AMOUNT_PATTERN.test(a)) return 'The amount must be a number of 0.00 or more with at most two decimals.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/quick-add`,
          { name, amount: a },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      const known = new Set(sheet.people.map((p) => p.id));
      const added = updated.people.filter((p) => !known.has(p.id)).map((p) => p.id);
      if (added.length) this.addedHere.update((ids) => new Set([...ids, ...added]));
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim could not be added.';
    }
  }

  /**
   * Paste lines of name,amount,date,note, adding a DRAFT claim per line for the named person. Every line is
   * checked first; if any fails nothing is added. Returns how many were added, or an error.
   */
  async pasteClaims(text: string): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!text.trim()) return 'Paste at least one line of name,amount,date,note.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; added: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/paste`,
          { text },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      return result.added;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claims could not be added.';
    }
  }

  /**
   * Import people as lines of name,grade,terms,contact; a line naming a person on the sheet updates them. Returns
   * how many were added and updated, or an error (nothing is imported when any line fails).
   */
  async importPeople(text: string): Promise<{ added: number; updated: number } | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!text.trim()) return 'Paste at least one line of name,grade,terms,contact.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; added: number; updated: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/people/import`,
          { text },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      return { added: result.added, updated: result.updated };
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The people could not be imported.';
    }
  }

  /** Import lines of grade,rate,from,to as rates: how many were set, or an error (nothing set). */
  async importRates(text: string): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!text.trim()) return 'Paste at least one line of grade,rate,from,to.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; set: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/rates/import`,
          { text },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      return result.set;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The rates could not be imported.';
    }
  }

  /** Paste lines of name,period,amount as opening balances: how many went through, or an error (nothing added). */
  async importOpenings(text: string): Promise<number | string> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!text.trim()) return 'Paste at least one line of name,period,amount.';
    try {
      const result = await firstValueFrom(
        this.http.post<{ sheet: Sheet; added: number }>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/openings/import`,
          { text },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(result.sheet);
      return result.added;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The opening balances could not be pasted.';
    }
  }

  /** Change a claim on the active sheet. Returns an error, or null once the sheet shows it. */
  updateClaim(claimId: number, c: ClaimInput): Promise<string | null> {
    return this.saveClaim('put', `/claims/${claimId}`, c, 'The claim could not be saved.');
  }

  /**
   * Open a claim's editor: lock the claim for the signed-in user. Returns an error (the claim cannot be edited,
   * or another user holds its lock), or null once the lock is taken.
   */
  lockClaim(claimId: number): Promise<string | null> {
    return this.postClaim(claimId, 'lock', 'The claim could not be opened for editing.');
  }

  /** Cancel a claim's editor: release the signed-in user's lock on the claim. */
  unlockClaim(claimId: number): Promise<string | null> {
    return this.postClaim(claimId, 'unlock', 'The claim editor could not be closed.');
  }

  private async postClaim(claimId: number, path: string, fallback: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/${path}`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || fallback;
    }
  }

  /** Change a claim's status on the active sheet. Returns an error, or null once the sheet shows it. */
  async changeClaimStatus(claimId: number, action: ClaimAction, reason = '', on = ''): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/status`,
          on ? { action, reason, on } : { action, reason },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim status could not be changed.';
    }
  }

  /** Raise a claim's proofs count by one, of a kind (receipt when none is chosen). Returns an error, or null once
   *  the sheet shows it. */
  async addClaimProof(claimId: number, kind = ''): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/proof`,
          kind === '' ? {} : { kind },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The proof could not be added.';
    }
  }

  /**
   * Defer an OPEN claim until a date after the sheet's today. Returns an error, or null once the sheet shows it.
   */
  async deferClaim(claimId: number, until: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (until.trim() === '') return 'Enter the date to defer the claim until.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/defer`,
          { until: until.trim() },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim could not be deferred.';
    }
  }

  /**
   * Waive an OPEN or PENDING claim's late charge (a steward only). Returns an error, or null once the sheet shows it.
   */
  async waiveClaim(claimId: number): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/waive`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || "The claim's late charge could not be waived.";
    }
  }

  /**
   * Assign a REVIEW claim's review to a user (a steward only). Returns an error, or null once the sheet shows it.
   */
  async assignReview(claimId: number, user: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/review-assign`,
          { user },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || "The claim's review could not be assigned.";
    }
  }

  /**
   * Hold an OPEN or PENDING claim, or release it when held. Returns an error, or null once the sheet shows it.
   */
  async holdClaim(claimId: number): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/hold`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim could not be held or released.';
    }
  }

  /** Share a claim with another person and a share percent. Returns an error, or null once the sheet shows it. */
  async shareClaim(claimId: number, personId: number | null, share: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/share`,
          { personId, share },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim could not be shared.';
    }
  }

  /** Add a line to a draft claim. Returns an error, or null once the sheet shows it. */
  async addClaimLine(claimId: number, label: string, qty: string, unit: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/lines`,
          { label, qty, unit },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The line could not be added.';
    }
  }

  /** Comment a claim. Returns an error, or null once the sheet shows it. */
  async commentClaim(claimId: number, text: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (text.trim() === '') return 'A comment cannot be empty.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/comments`,
          { text: text.trim() },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The comment could not be added.';
    }
  }

  /**
   * Remind an OPEN or PENDING claim, once per sheet-today. Returns an error, or null once the sheet shows it.
   */
  async remindClaim(claimId: number): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/remind`,
          {},
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim could not be reminded.';
    }
  }

  /**
   * Re-date an OPEN or PENDING claim (a steward only). Returns an error, or null once the sheet shows it.
   */
  async redateClaim(claimId: number, date: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (date.trim() === '') return 'Enter the new date for the claim.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/redate`,
          { date: date.trim() },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim could not be re-dated.';
    }
  }

  /**
   * Set a claim's due-by directly (a steward, on a DRAFT, OPEN or PENDING claim). Returns an error, or null once
   * the sheet shows it.
   */
  async setClaimDueBy(claimId: number, date: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (date.trim() === '') return 'Enter the new due-by for the claim.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/due-by`,
          { date: date.trim() },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The due-by could not be set.';
    }
  }

  /**
   * Split an amount off an OPEN claim into a new OPEN claim. Returns an error, or null once the sheet shows it.
   */
  async splitClaim(claimId: number, amount: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (amount.trim() === '') return 'Enter the amount to split off.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/split`,
          { amount: amount.trim() },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim could not be split.';
    }
  }

  /**
   * Part-settle an OPEN claim: split the amount off and settle the new claim at once. Returns an error, or null
   * once the sheet shows it.
   */
  async settlePart(claimId: number, amount: string): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (amount.trim() === '') return 'Enter the amount to settle.';
    try {
      const updated = await firstValueFrom(
        this.http.post<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/settle-part`,
          { amount: amount.trim() },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim could not be part-settled.';
    }
  }

  /**
   * Move a DRAFT, OPEN or PENDING claim to another person on the active sheet (a steward's action). Returns an
   * error, or null once the sheet shows it.
   */
  async reassignClaim(claimId: number, personId: number | null): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (personId === null) return 'Choose the person to move the claim to.';
    try {
      const updated = await firstValueFrom(
        this.http.put<Sheet>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${claimId}/person`,
          { personId },
          { headers: { 'X-User': this.user() ?? '' } },
        ),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || 'The claim could not be moved.';
    }
  }

  private async saveClaim(
    method: 'post' | 'put',
    path: string,
    c: ClaimInput,
    fallback: string,
  ): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    const amount = c.amount.trim();
    if (!amount) return 'An amount is required.';
    if (!CLAIM_AMOUNT_PATTERN.test(amount)) return 'The amount must be a number with at most two decimals.';
    const corrects = c.corrects.trim();
    if (amount.startsWith('-') && !corrects) return 'A correction must name, by number, the settled claim it corrects.';
    if (corrects && !/^(\d+|.+-\d+)$/.test(corrects)) return 'The claim corrected must be given by its number.';
    const date = c.date.trim();
    if (date && !/^\d{4}-\d{2}-\d{2}$/.test(date)) return 'The date must be a date (yyyy-mm-dd).';
    try {
      const updated = await firstValueFrom(
        this.http.request<Sheet>(method.toUpperCase(), `/api/sheets/${encodeURIComponent(sheet.id)}${path}`, {
          body: { amount, date, note: c.note, corrects, ref: c.ref.trim(), tags: c.tags },
          headers: { 'X-User': this.user() ?? '' },
        }),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      return msg || fallback;
    }
  }

  private async savePerson(
    method: 'post' | 'put',
    path: string,
    p: PersonInput,
    fallback: string,
    version?: number,
  ): Promise<string | null> {
    const sheet = this.sheet();
    if (!sheet) return 'Load a sheet first.';
    if (!p.name.trim()) return 'A name is required.';
    if (!this.grades().includes(p.grade)) return 'The grade must be one of the sheet\'s grades.';
    if (!/^\d{0,4}$/.test((p.terms ?? '').trim()))
      return 'The terms must be a whole number of days, 0 or more, or blank.';
    try {
      const updated = await firstValueFrom(
        this.http.request<Sheet>(method.toUpperCase(), `/api/sheets/${encodeURIComponent(sheet.id)}${path}`, {
          body: { name: p.name, grade: p.grade, gradeFrom: p.gradeFrom ?? '', terms: p.terms ?? '', termsFrom: p.termsFrom ?? '', contact: p.contact ?? '', tags: p.tags ?? null, version: version ?? null },
          headers: { 'X-User': this.user() ?? '' },
        }),
      );
      this.sheet.set(updated);
      return null;
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' ? e.error : '';
      if (e instanceof HttpErrorResponse && e.status === 409) await this.loadSheet(sheet.id);
      return msg || fallback;
    }
  }
}

/** One policy version: its number, from-date (null = from the start), the setting it changed and its value
 *  (null = cleared), how many claims fall under it, and the due of those that count, added up. */
export interface PolicyVersionLine {
  version: number;
  from: string | null;
  key: string;
  value: string | null;
  claims: number;
  dueTotal: string;
}
