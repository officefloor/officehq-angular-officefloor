import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';
import { PreviewDate } from './preview-date';

/** A grade code: A, B, C or one the sheet added (one to three capital letters). */
export type Grade = string;

/** The grades every sheet has. */
export const BASE_GRADES: readonly Grade[] = ['A', 'B', 'C'];

export interface ClaimDto {
  id: number;
  /** The amount with two decimals, e.g. "2.50". */
  amount: string;
  /** yyyy-MM-dd */
  date: string;
  note: string;
  /** The amount times the person's grade's rate, divided by 100 (two decimals), or "n/a". */
  due: string;
  status: ClaimStatus;
  /** The claim's number on the sheet, given when it is opened; '' for a draft or a voided claim. */
  number: string;
  /** The number of the bulk-settle batch that settled the claim; '' when none did. */
  batch: string;
  /** The user who opened the claim; '' for one never opened (a voided claim keeps its opener). */
  openedBy: string;
  /** 'yes' while the person's last statement binds the claim to the figure it showed then. */
  stated: 'yes' | 'no';
  /** The name of the sheet's period whose dates contain the claim's due-by; '' when none does. */
  period: string;
  /** Fixed when the claim was created: its date plus the first of the person's own terms, their
   *  grade's terms and the sheet's terms, as in force on the day it was created (yyyy-MM-dd). */
  dueBy: string;
  /** 'yes' when the claim is OPEN or PENDING and its due-by is before the sheet's today. */
  overdue: 'yes' | 'no';
  /** For a correction (a negative amount), the number of the settled claim it corrects; else ''. */
  corrects: string;
  /** The claim's status log, oldest first: "<STATUS> by <user> on <date> due=<due>". */
  log: string[];
  /** 'yes' while the claim is OPEN and deferred until a date after the sheet's today: it then
   *  counts in no total, is not overdue and cannot be settled. Also 'yes' for a claim voided while
   *  deferred, until that date. */
  deferred: 'yes' | 'no';
  /** The date an OPEN claim was last deferred until (kept once passed); else ''. */
  deferredUntil: string;
  /** How many proofs the claim has. */
  proofs: number;
  /** How many of its proofs are receipts. */
  proofReceipts: number;
  /** How many of its proofs are photos. */
  proofPhotos: number;
  /** For a claim split off another, the number of that claim; else ''. */
  splitFrom: string;
  /** The people the claim is shared with, "<name> <share>" in the order added, comma and space
   *  separated; '' when none. */
  shares: string;
  /** The user whose open editor locks the claim for everyone else; '' when not locked. */
  lockedBy: string;
  /** 'yes' when the claim was added while the period of its due-by was soft-closed; else 'no'. */
  lateEntry: 'yes' | 'no';
  /** The last sheet-today a reminder was written for the claim; '' when never reminded. */
  reminded: string;
  /** The claim's external reference; '' when none. */
  ref: string;
  /** The claim's tags, sorted, comma and space separated; '' when none. */
  tags: string;
  /** The claim's comments, oldest first: "<user> on <date>: <text>". */
  comments: string[];
  /** The claim's lines, oldest first: "<label> <qty> x <unit>". */
  lines: string[];
  /** 'yes' when the claim is REVIEW and its review day plus the review SLA is before the sheet's today. */
  reviewLate: 'yes' | 'no';
  /** 'yes' once a steward waived the claim's late charge (it bears none from then on); else 'no'. */
  waived: 'yes' | 'no';
  /** 'yes' while the claim is held (it still counts in every total); else 'no'. */
  held: 'yes' | 'no';
  /** The user a steward assigned the claim's review to; '' when nobody. */
  reviewAssigned: string;
  /** 'yes' when the claim is PENDING and its pending day plus the pending SLA is before the sheet's today. */
  pendingLate: 'yes' | 'no';
  /** The number of the policy version in force on the claim's date (0: none). */
  policy: number;
}

/** A claim starts DRAFT; OPEN, PENDING and SETTLED claims count toward claimed and due totals.
 *  DELETED: a deleted DRAFT; it counts nowhere and can be restored on the sheet-today it was deleted.
 *  PENDING: a clerk settled it above the clerk limit; it awaits a steward's approval.
 *  REVIEW: opened with a due above the review threshold; it awaits a steward's review (then OPEN).
 *  It counts in no total and has no number yet. */
export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID' | 'DELETED' | 'REVIEW';

/** A change of a claim's status. */
export type ClaimAction = 'open' | 'settle' | 'approve' | 'reject' | 'void' | 'delete' | 'restore' | 'review';

export interface ClaimInput {
  amount: string;
  /** yyyy-MM-dd, or '' for the sheet's today. */
  date: string;
  note: string;
  /** For a correction (a negative amount): the number of the settled claim of the same person it
   *  corrects; '' for any other claim. */
  corrects: string;
  /** The claim's external reference (trimmed); '' for none. Unique on the sheet, ignoring case. */
  ref: string;
  /** The claim's tags, comma separated (trimmed and lower-cased by the store); '' for none. */
  tags: string;
}

export interface PersonDto {
  id: number;
  name: string;
  grade: Grade;
  /** Raised by one each time the person is edited; an edit sends the version its form loaded. */
  version: number;
  /** The sum of the amounts of the person's claims that count, leaving out corrections, with two decimals. */
  claimed: string;
  /** The person's claims, newest first. */
  claims: ClaimDto[];
  /** The sum of the counting claims' rounded due figures (0.00 when none), or "n/a" when the grade has no rate today and no settled claim keeps a figure. */
  dueTotal: string;
  /** How many statements were taken of the person. */
  statementCount: number;
  /** The last statement's due-total; '' when none was taken. */
  statedTotal: string;
  /** The sheet's today when the last statement was taken (yyyy-MM-dd); '' when none was. */
  statementDate: string;
  /** 'yes' once a retirement date is set, whatever the date. */
  retired: 'yes' | 'no';
  /** The date the person is retired from (yyyy-MM-dd); '' when not retired. */
  retiredFrom: string;
  /** 'yes' while the person has any hold: it only takes them out of pool cuts; their claims still
   *  count in every total. */
  hold: 'yes' | 'no';
  /** The person's holds, by from-date. */
  holds: HoldDto[];
  /** How many of the person's counting claims are overdue. */
  overdueCount: number;
  /** The sum of those overdue claims' due figures, skipping n/a (two decimals). */
  overdueTotal: string;
  /** The names of the people this person named as patrons, sorted, comma and space separated. */
  patrons: string;
  /** The patrons' settled figures over their SETTLED claims dated within the 90 days up to the sheet's today (0.00 with none). */
  backing: string;
  /** How far the sum of their due figures is above the sheet's cap less their cut total (not below 0.00; 0.00 when not). */
  excess: string;
  /** The person's due-total for each of the sheet's periods, by from-date (fixed once closed). */
  periodTotals: PersonPeriodTotalDto[];
  /** The person's own terms in days in force on the sheet's today ('' when none): they take over from their grade's and the sheet's. */
  terms: string;
  /** The person's contact, trimmed and lower-cased ('' when none). */
  contact: string;
  /** The person's tags, sorted, comma and space separated ('' when none). */
  tags: string;
  /** The person's aliases, sorted as names are compared, comma and space separated ('' when none). */
  aliases: string;
  /** The id of the sheet the person was transferred from ('' for a person never transferred). */
  origin: string;
  /** The person's past retirements, one "<from> to <the day unretired>" line each. */
  retirements: string[];
  /** The person's timeline, one line per dated thing about them in date order (on one date: grade
   *  changes, claims, holds, retirements, unretirements). */
  timeline: string[];
  /** The person's snapshot lines, "<the day being left> <due-total>", one per SNAPSHOT written for
   *  them, oldest first. */
  snapshots: string[];
  /** The person's standing statements, "<statement date> <due-total>", oldest first. */
  statementLines: string[];
  /** The reason of the person's flag while it is in force on the sheet's today; '' otherwise. */
  flag: string;
  /** The user who may approve or reject the person's PENDING claims as a steward may; '' when none. */
  approver: string;
  /** 'yes' when they have an OPEN or PENDING claim that counts dated within the 30 days up to and
   *  including the sheet's today. */
  active: 'yes' | 'no';
  /** The due of their OPEN and PENDING claims that count aged 0 to 30 days on the sheet's today
   *  (a claim dated after today included), skipping n/a (two decimals). */
  aged0to30: string;
  /** The same for claims aged 31 to 60 days. */
  aged31to60: string;
  /** The same for claims aged 61 days or more. */
  aged61: string;
  /** The due of their SETTLED claims that count, at their frozen figures (two decimals). */
  settledTotal: string;
  /** The settled figure their score uses: the due of their SETTLED claims that count and correct
   *  nothing (two decimals). */
  scoreSettledTotal: string;
  /** The due of their OPEN and PENDING claims that count (two decimals). */
  openTotal: string;
  /** The late percent with two decimals: an overdue claim's due gains, for each full 30 days it is overdue, the
   *  percent in force on that boundary date of its figure (starts at 0.00). */
  latePct: string;
}

/** A person's due-total for one period: the due of their counting claims dated in it (two
 *  decimals); once the period is closed, the figure fixed then (0.00 for a person added since). */
export interface PersonPeriodTotalDto {
  period: string;
  dueTotal: string;
  /** The due of their counting claims of earlier periods still OPEN or PENDING at this period's end. */
  carried: string;
}

/** One of a person's holds: from (yyyy-MM-dd; '' for the beginning of time) to (yyyy-MM-dd; '' when open-ended). */
export interface HoldDto {
  from: string;
  to: string;
}

/** The answer to a bulk open: how many of the selected claims were opened and how many refused. */
export interface BulkOpenResult {
  opened: number;
  refused: number;
}

/** The answer to a bulk grade: how many of the selected people were changed. */
export interface BulkGradeResult {
  graded: number;
}

/** The answer to a bulk hold: how many of the selected people were held. */
export interface BulkHoldResult {
  held: number;
}

/** The answer to a bulk retire: how many of the selected people were retired. */
export interface BulkRetireResult {
  retired: number;
}

/** The answer to an import of people: how many people were added. */
export interface ImportPeopleResult {
  added: number;
  updated: number;
}

/** The answer to a paste of claims: how many lines went through (claims opened). */
export interface PasteClaimsResult {
  added: number;
}

/** The answer to an import of rates: how many rates were set. */
export interface ImportRatesResult {
  set: number;
}

/** The answer to a paste of opening balances: how many lines went through. */
export interface ImportOpeningsResult {
  set: number;
}

/** The answer to a generate of periods: how many monthly periods were made. */
export interface GeneratePeriodsResult {
  made: number;
}

/** The answer to a bulk settle: how many of the selected claims were settled (PENDING counts) and how many refused. */
export interface BulkSettleResult {
  settled: number;
  refused: number;
}

/** The answer to a bulk void: how many of the selected claims were voided and how many refused. */
export interface BulkVoidResult {
  voided: number;
  refused: number;
}

/** The answer to a bulk move: how many of the selected claims were moved and how many refused. */
export interface BulkReassignResult {
  reassigned: number;
  refused: number;
}

/** The answer to a bulk re-date: how many of the selected claims were re-dated and how many refused. */
export interface BulkRedateResult {
  redated: number;
  refused: number;
}

export interface PersonInput {
  name: string;
  grade: Grade;
  /** The grade's from-date (yyyy-MM-dd; '' for the sheet's today). A new person's first grade
   *  applies from the beginning of time. */
  gradeFrom?: string;
  /** The person's own terms in days ('' for none). */
  terms?: string;
  /** The terms' from-date (yyyy-MM-dd; '' for from the beginning of time); terms recorded from it
   *  keep those already recorded. */
  termsFrom?: string;
  /** The person's contact ('' for none); one another person on the sheet has is refused. */
  contact?: string;
  /** The person's tags, comma separated ('' for none): trimmed, lower-cased, repeats dropped. */
  tags?: string;
}

/** An edit of a person: the new values and the version of the person the editor loaded. */
export interface PersonEdit extends PersonInput {
  version: number;
}

export interface SheetDto {
  id: string;
  /** The sheet's today (yyyy-MM-dd): every date-dependent rule and default date uses it. */
  today: string;
  /** The sheet's people, in list order (by position; a new person goes to the end). */
  people: PersonDto[];
  /** Everyone's claimed added up, with two decimals. */
  claimedTotal: string;
  /** Each grade's rate in force on the sheet's today, a percent with two decimals; a grade with
   *  none in force is absent. */
  rates: Partial<Record<Grade, string>>;
  /** Everyone's due-total added up, skipping n/a, with two decimals; with three or more figures the
   *  single highest and single lowest are left out. */
  dueTotal: string;
  /** Every rate set, by grade then from-date. */
  rateRows: RateRowDto[];
  /** The rate calendar: keyed "grade-yyyy-MM" for each grade and month of the sheet's today's year,
   *  the rate in force on the month's first day (two decimals, '' when none). */
  rateCalendar?: Record<string, string>;
  /** The sheet's periods, by from-date. */
  periods: PeriodDto[];
  /** The clerk limit in force on the sheet's today, with two decimals: a clerk settles only a claim
   *  whose due is at or below it; '' when there is no limit. The floor, terms, late percent, grade
   *  terms and cap below are likewise the values in force on the sheet's today. */
  clerkLimit: string;
  /** The floor with two decimals: a claim's live due is at least it (starts at 1.00). */
  floor: string;
  /** The roles assigned on the sheet, by user name; a name not listed is a clerk. */
  roles: RoleDto[];
  /** The terms in days: a claim's due-by is its date plus them (starts at 14). */
  terms: number;
  /** Everyone's overdue count added up. */
  overdueCount: number;
  /** Everyone's overdue-total added up, with two decimals; with three or more people the single
   *  highest and single lowest are left out. */
  overdueTotal: string;
  /** The late percent with two decimals: an overdue claim's due gains, for each full 30 days it is overdue, the
   *  percent in force on that boundary date of its figure (starts at 0.00). */
  latePct: string;
  /** The policy date (yyyy-MM-dd; '' when blank, the sheet's today then): a claim dated before it
   *  rounds half up, one on or after it half to even. */
  policyDate: string;
  periodNumberingFrom: string;
  /** The entry date (yyyy-MM-dd; '' when off): while set, the default date of a new claim. */
  entryDate: string;
  /** Everyone's settled-total added up (not trimmed). */
  settledTotal: string;
  /** Everyone's open-total added up (not trimmed). */
  openTotal: string;
  /** Each grade's own terms in days; '' when the grade has none and uses the sheet's terms. */
  gradeTerms: Record<string, string>;
  /** The cap with two decimals: each person's due-total is at most it ('' when none). */
  cap: string;
  /** The proof threshold in force on the sheet's today, two decimals ('' when none). */
  proofThreshold: string;
  /** The note threshold in force on the sheet's today, two decimals ('' when none): a claim due above
   *  the one in force on its date cannot be opened with an empty note. */
  noteThreshold: string;
  /** The review threshold in force on the sheet's today, two decimals ('' when none): a claim whose
   *  due is above the one in force on its date goes to REVIEW when opened. */
  reviewThreshold: string;
  /** The permission matrix: each action's roles, comma separated ('' when blank: the standing rule). */
  perms: Record<string, string>;
  /** Grace days: on a today change, an open period whose to-date plus these days is before the new
   *  today is closed ('' when off). */
  graceDays: string;
  /** The ids of the people the signed-in user watches. */
  watched: number[];
  /** The delegations of the steward role, in the order they were made. */
  delegations: DelegationDto[];
  /** 'yes' once a steward archived the sheet: it stays visible and every change is refused. */
  archived: string;
  /** The number of the sheet's last bulk-settle batch; '' when there has been none. */
  lastBatch: string;
  /** The sheet's holidays (yyyy-MM-dd), earliest first: a claim's due-by is moved past them when it is created. */
  holidays: string[];
  /** Each grade's grace days in force on the sheet's today; '' when none. */
  gradeGrace: Record<string, string>;
  /** Each grade's own proof threshold in force on the sheet's today; '' when none (the sheet's applies). */
  gradeProof: Record<string, string>;
  /** For every tag ever used on the sheet, sorted: the due of the claims that count carrying it. */
  tagTotals: Record<string, string>;
  /** For every calendar month (yyyy-mm) any claim is dated in, earliest first: the due of the claims
   *  dated in it that count. */
  monthTotals: Record<string, string>;
  /** The sheet's list of void reasons, sorted, each with how many VOID claims were voided with it.
   *  While it is not empty, voiding a claim needs one of them. */
  voidReasons: VoidReasonDto[];
  /** The sheet's claim templates, sorted by name. */
  templates: TemplateDto[];
  /** The sheet's pools, in the order they were added, then its crews as pools (lead and members at equal shares). */
  pools: PoolDto[];
  /** The sheet's crews, in the order they were added. */
  crews?: CrewDto[];
  /** The pot, two decimals ('' when none): split among a balanced pool's members by share. Not dated. */
  pot: string;
  /** The alert threshold, two decimals ('' when off). Not dated. */
  alertThreshold: string;
  /** The escalation gap, whole days ('' when off). Not dated. */
  escalateAfter: string;
  /** The proof kinds, comma separated ('' when none). */
  proofKinds: string;
  /** The default grade a new person takes from the quick-add bar or a blank import grade ('' when blank: A). Not dated. */
  defaultGrade: string;
  /** Each grade's own clerk limit in force on the sheet's today; '' when none (the sheet's applies). */
  gradeClerkLimit: Record<string, string>;
  /** Everyone's due aged 0 to 30 days added up, not trimmed (two decimals). */
  aged0to30: string;
  /** Everyone's due aged 31 to 60 days added up, not trimmed. */
  aged31to60: string;
  /** Everyone's due aged 61 days or more added up, not trimmed. */
  aged61: string;
  /** The sheet's notes, newest first: "<sheet's today when added> <user>: <text>" (under an as-of
   *  date, those added while the sheet's today was on or before it). */
  notes: string[];
  /** The review SLA, whole days ('' when none). Not dated. */
  reviewSla: string;
  /** The pending SLA, whole days ('' when none). Not dated. */
  pendingSla: string;
  /** The number of the current policy version: how many changes to the policy settings have been made. */
  policyVersion: string;
  /** The policy versions, oldest first, each as "<version> <from-date or start> <key>=<value> <count of
   *  claims whose policy version it is>". */
  policyLines: string[];
  /** The policy versions as export rows: version, from, key, value, claims, due-total. */
  policyRows: string[][];
  /** The most OPEN or PENDING claims a person may have, a whole number ('' when none). Not dated. */
  maxOpen: string;
  /** The sheet's retired grades, sorted: none of them can be chosen for a person. */
  retiredGrades: Grade[];
  /** The sheet's grades: A, B and C, then those added, in the order they were added. */
  grades: Grade[];
  /** The score thresholds, whole numbers ('' when blank). Not dated. */
  scoreMid: string;
  scoreHigh: string;
  /** The score log switch, "on" or "" (off). Not dated. */
  scoreLog: string;
  /** The rounding mode in force on the sheet's today: half-up or half-even, '' when none. */
  rounding: string;
  /** Everyone's due-total added up, with no trimming (skipping n/a), two decimals. */
  classicDueTotal: string;
  /** The parent sheet's id ('' when none): its rates stand in where this sheet has none. Not dated. */
  parent: string;
  /** The ids of the people whose name or an alias another sheet of the sheet's tree uses. */
  clashing: number[];
  /** The sheet's plans, in the order they were added. */
  plans: PlanDto[];
  /** The fiscal year start month, 1 to 12 (1 unless set). Not dated. */
  fiscalStartMonth: string;
}

/** A person's plan: its id, the person's id, amount (two decimals), start, every (days; 0 for a monthly
 *  plan), end, how many claims it has made so far and the day of the month a monthly plan runs on (null
 *  for a plan every N days). */
export interface PlanDto {
  id: number;
  personId: number;
  amount: string;
  start: string;
  every: number;
  end: string;
  generated: number;
  day: number | null;
  /** The first five plan dates after the sheet's today, on or before the end, earliest first, leaving
   *  out those skipped by a pause. */
  nextDates: string[];
  /** Whether the plan is paused now. */
  paused: boolean;
  /** The plan's amount changes, oldest first, as "<date> amount=<amount>". */
  changes: string[];
  /** The descendant sheet the plan makes its claims on ('' for this sheet). */
  sheet: string;
}

/** The plan form's values as typed ('' start: the sheet's today; a day of the month instead of every
 *  for a monthly plan, '' otherwise). */
export interface PlanInput {
  amount: string;
  start: string;
  every: string;
  day: string;
  end: string;
  /** The id of a descendant sheet to make the claims on ('' for this sheet). */
  sheet: string;
}

/** The answer to a generate of the plans: how many claims were made. */
export interface GeneratePlansResult {
  made: number;
}

/** A crew: its name, its lead (id and name; '' when no longer on the sheet), its members in the order
 *  added and its due-total (the lead's and members' due-totals added up, n/a skipped, two decimals). */
export interface CrewDto {
  name: string;
  leadId: number;
  lead: string;
  members: CrewMemberDto[];
  dueTotal: string;
}

/** A member of a crew: the person's id and name. */
export interface CrewMemberDto {
  personId: number;
  name: string;
}

/** A pool: its name, total share (two decimals; a retired member's share counts as given), balanced
 *  ('yes' when the total is exactly 100.00) and its members in the order they were added. */
export interface PoolDto {
  name: string;
  totalShare: string;
  balanced: 'yes' | 'no';
  members: PoolMemberDto[];
}

/** A member of a pool: the person's id and name, their share (two decimals) and whether they are retired.
 *  A pool as the member has personId 0, its name as name and memberPool. */
export interface PoolMemberDto {
  personId: number;
  /** The member pool's name; '' when the member is a person. */
  memberPool: string;
  name: string;
  share: string;
  retired: 'yes' | 'no';
  /** Their cut of the pool's pot (the sheet's pot, or for a pool that is a member of another its cut
   *  there), two decimals; '' when the pool is not balanced or has no pot, or when the membership's
   *  dates do not include the sheet's today (the member is then left out of the pool entirely). */
  cut: string;
}

/** A claim template: a name, an amount (two decimals) and a note. */
export interface TemplateDto {
  name: string;
  amount: string;
  note: string;
}

/** A reason on the sheet's list of void reasons and the count of VOID claims voided with it. */
export interface VoidReasonDto {
  reason: string;
  count: number;
}

/** A steward (by) delegating the steward role to a user from a from-date to a to-date (yyyy-MM-dd),
 *  inclusive, by the sheet's today. */
export interface DelegationDto {
  id: number;
  by: string;
  user: string;
  from: string;
  to: string;
}

/** Settings to save; a setting left out is kept. termsA/termsB/termsC: a grade's own terms in days
 *  ('' for none: the sheet's terms). Each dated setting's ...From is the date (yyyy-MM-dd) it is
 *  recorded from; left out or '' for the sheet's today. */
export interface SettingsChange {
  clerkLimitFrom?: string;
  floorFrom?: string;
  termsFrom?: string;
  latePctFrom?: string;
  termsAFrom?: string;
  termsBFrom?: string;
  termsCFrom?: string;
  capFrom?: string;
  proofThresholdFrom?: string;
  proofThreshold?: string;
  noteThresholdFrom?: string;
  noteThreshold?: string;
  reviewThresholdFrom?: string;
  reviewThreshold?: string;
  permOpen?: string;
  permSettle?: string;
  permVoid?: string;
  permReassign?: string;
  permClose?: string;
  permReopen?: string;
  permToday?: string;
  clerkLimit?: string;
  floor?: string;
  terms?: string;
  latePct?: string;
  policyDate?: string;
  periodNumberingFrom?: string;
  entryDate?: string;
  termsA?: string;
  termsB?: string;
  termsC?: string;
  cap?: string;
  graceDays?: string;
  pot?: string;
  alertThreshold?: string;
  escalateAfter?: string;
  proofKinds?: string;
  defaultGrade?: string;
  reviewSla?: string;
  pendingSla?: string;
  maxOpen?: string;
  scoreMid?: string;
  scoreHigh?: string;
  scoreLog?: string;
  rounding?: string;
  roundingFrom?: string;
  parent?: string;
  fiscalStartMonth?: string;
  graceA?: string;
  graceB?: string;
  graceC?: string;
  graceAFrom?: string;
  graceBFrom?: string;
  graceCFrom?: string;
  proofThresholdA?: string;
  proofThresholdB?: string;
  proofThresholdC?: string;
  proofThresholdAFrom?: string;
  proofThresholdBFrom?: string;
  proofThresholdCFrom?: string;
  clerkLimitA?: string;
  clerkLimitB?: string;
  clerkLimitC?: string;
  clerkLimitAFrom?: string;
  clerkLimitBFrom?: string;
  clerkLimitCFrom?: string;
}

/** A user's role on the sheet: a steward settles any claim, a clerk only up to the clerk limit, a
 *  viewer sees everything and changes nothing. */
export type Role = 'clerk' | 'steward' | 'viewer' | 'restricted';

export interface RoleDto {
  user: string;
  role: Role;
}

/** A period of the sheet: a name unique on the sheet and its from and to dates (yyyy-MM-dd),
 *  inclusive, with its due-total: the due figures of the counting claims dated in it (two decimals). */
export interface PeriodDto {
  name: string;
  from: string;
  to: string;
  /** Once closed, the due-total fixed when it was closed. */
  dueTotal: string;
  /** 'yes' once the period was closed: no claim dated in it can then be changed; 'soft' once it was
   *  soft-closed: its figures are fixed but claims dated in it can still be changed. */
  closed: 'yes' | 'no' | 'soft';
  /** The fiscal year its from-date falls in, FY<yyyy>. */
  fy: string;
  /** The most OPEN or PENDING claims a person may have in the period; '' for no cap. */
  cap: string;
  /** The classic due-total: the due of the claims in it that count by their status now (OPEN,
   *  SETTLED, PENDING); once closed, the figure fixed when it was closed. */
  classicDueTotal: string;
  /** 'yes' while a steward has locked the period (it then cannot be reopened); else 'no'. */
  locked: 'yes' | 'no';
  /** How many claims belong to the period, VOID and DELETED ones left out. */
  claimsCount: number;
}

export interface PeriodInput {
  name: string;
  from: string;
  to: string;
  /** A whole number of at least 1, or '' for no cap. */
  cap: string;
}

/** A rate of a grade, in force from its from-date (yyyy-MM-dd; '' from the beginning of time). */
export interface RateRowDto {
  grade: Grade;
  from: string;
  /** A percent with two decimals. */
  pct: string;
  /** The last date it applies through (yyyy-MM-dd; '' open-ended). */
  to: string;
  /** How many versions it has had; the values shown are the newest, the one in force. */
  version: number;
}

/** One pool member's cut as it stood at the end of one period (to-date on or before the sheet's today). */
export interface CutHistoryDto {
  pool: string;
  /** 'pool-<name>' for a pool as the member, else the person's id. */
  member: string;
  period: string;
  /** Two decimals; '' when there was none. */
  cut: string;
}

/** A sheet's consolidated figures over itself and all its descendants. */
export interface ConsolidatedDto {
  peopleCount: number;
  /** Two decimals. */
  dueTotal: string;
  /** Two decimals. */
  overdueTotal: string;
  /** Everyone's settled-total over the tree added up once, single highest and lowest left out when three or more. */
  settledTotal: string;
  /** Everyone's open-total over the tree, trimmed the same way. */
  openTotal: string;
  /** Everyone's cut total over the tree, trimmed the same way. */
  cutTotal: string;
  /** Per grade (A, B, C): the due-totals of the people on it, retired people left out, two decimals. */
  gradeDueTotals: Record<string, string>;
  /** Per claim status: how many claims over the tree have it. */
  statusCounts: Record<string, number>;
  /** Each sheet's overdue count (the overdue claims that count, as that sheet shows it) added up over the tree. */
  overdueCount: number;
}

// The active sheet. A sheet is chosen by id and re-read from the server each time it is loaded;
// a sheet never loaded before starts empty.
@Injectable({ providedIn: 'root' })
export class SheetStore {
  private readonly http = inject(HttpClient);
  readonly current = signal<SheetDto | null>(null);
  /** The ids of the people this screen added (add person, quick add) since the sheet was last
   *  loaded: a restricted user still sees on the list the people they just added, until a re-load. */
  readonly addedHere = signal<ReadonlySet<number>>(new Set());
  /** The active sheet's today, never the real clock; '' when no sheet is loaded. */
  readonly today = computed(() => this.current()?.today ?? '');
  /** The ids of the claims selected (ticked) for a bulk action. */
  readonly selectedClaims = signal<ReadonlySet<number>>(new Set());
  /** The ids of the people selected (ticked) for a bulk action. */
  readonly selectedPeople = signal<ReadonlySet<number>>(new Set());
  /** The as-of date of this user's screen (yyyy-MM-dd; '' when off): while set, the sheet is shown as it
   *  stood at the end of that day and every change is refused. */
  readonly asOf = signal('');
  /** The as-of date the sheet now in {@link current} was read at ('' when read as it is now): it follows
   *  {@link asOf} once the re-read sheet has arrived, so what is shown (and exported) is the as-of sheet. */
  readonly shownAsOf = signal('');
  private readonly previewDate = inject(PreviewDate);
  /** The preview date of this user's screen (yyyy-MM-dd; '' when off): while set, every figure is shown
   *  as if the sheet's today were that date, over the sheet's current records; changes still use the
   *  sheet's real today. Sent with every request (see {@link PreviewDate}). */
  readonly preview = this.previewDate.date.asReadonly();
  /** The preview date the sheet now in {@link current} was read under ('' when none). */
  readonly shownPreview = signal('');
  private seq = 0;

  /** Preview the sheet as if its today were a date ('' to stop), re-reading the active sheet. */
  async setPreview(date: string): Promise<void> {
    const was = this.previewDate.date();
    this.previewDate.date.set(date);
    const sheet = this.current();
    if (!sheet) {
      this.shownPreview.set(date);
      return;
    }
    try {
      await this.load(sheet.id);
    } catch (e) {
      this.previewDate.date.set(was);
      throw e;
    }
  }

  /** Show the sheet as of a date ('' to show it as it is now), re-reading the active sheet. */
  async setAsOf(date: string): Promise<void> {
    const was = this.asOf();
    this.asOf.set(date);
    const sheet = this.current();
    if (!sheet) return;
    try {
      await this.load(sheet.id);
    } catch (e) {
      this.asOf.set(was);
      throw e;
    }
  }

  /** Tick (true) or untick (false) a claim for a bulk action. */
  selectClaim(claimId: number, selected: boolean): void {
    this.selectedClaims.update((ids) => {
      const next = new Set(ids);
      if (selected) next.add(claimId);
      else next.delete(claimId);
      return next;
    });
  }

  /** Tick (true) or untick (false) a person for a bulk action. */
  selectPerson(personId: number, selected: boolean): void {
    this.selectedPeople.update((ids) => {
      const next = new Set(ids);
      if (selected) next.add(personId);
      else next.delete(personId);
      return next;
    });
  }

  async load(id: string): Promise<void> {
    const mine = ++this.seq;
    this.selectedClaims.set(new Set());
    this.selectedPeople.set(new Set());
    const asOf = this.asOf();
    const preview = this.previewDate.date();
    const sheet = await firstValueFrom(
      this.http.put<SheetDto>(
        `/api/sheets/${encodeURIComponent(id)}`,
        {},
        asOf ? { params: { asOf } } : {},
      ),
    );
    if (mine === this.seq) {
      this.current.set(sheet);
      this.addedHere.set(new Set());
      this.shownAsOf.set(asOf);
      this.shownPreview.set(preview);
    }
  }

  /** Change the active sheet's today. Rejects (HTTP 400) when the date is not a real date. */
  async setToday(today: string): Promise<void> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const updated = await firstValueFrom(
      this.http.put<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/today`, { today }),
    );
    if (mine === this.seq) this.current.set(updated);
  }

  /** Archive the active sheet. Rejects (HTTP 400) unless the user is a steward and the sheet is
   *  not archived already. */
  async archive(): Promise<void> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const updated = await firstValueFrom(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/archive`, {}),
    );
    if (mine === this.seq) this.current.set(updated);
  }

  /** Clone the active sheet to the sheet `toSheet`. Rejects (HTTP 400) unless the user is a steward
   *  and that sheet is empty (never used). The active sheet stays loaded. */
  async cloneSheet(toSheet: string): Promise<void> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const updated = await firstValueFrom(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/clone`, { toSheet }),
    );
    if (mine === this.seq) this.current.set(updated);
  }

  /** Add a person to the active sheet. Rejects (HTTP 400) when the name is empty. */
  async addPerson(person: PersonInput): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/people`, person),
    );
    this.noteAdded(sheet);
  }

  /** Change a person on the active sheet. Rejects when refused (empty name, unknown person), and
   *  with HTTP 409 when someone else saved the person since the editor loaded `person.version`. */
  async editPerson(id: number, person: PersonEdit): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.put<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(id)}`,
        person,
      ),
    );
  }

  /** Take a statement of a person: records their due-total and binds their counting claims' figures.
   *  With {@code asOf} (yyyy-MM-dd, on or before the sheet's today) it is taken as of the end of that
   *  date; blank takes it now. */
  async takeStatement(personId: number, asOf = ''): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/statements`,
        { asOf },
      ),
    );
  }

  /** Cancel a person's last statement (a steward only): the claims it bound become live again.
   *  Rejects (HTTP 400) when refused. */
  async cancelStatement(personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/unstate`,
        {},
      ),
    );
  }

  /** Swap a person with the one above (up) or below (down) in the list. Rejects (HTTP 400) when the
   *  top person moves up or the bottom one down. */
  async movePerson(personId: number, direction: 'up' | 'down'): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/move`,
        { direction },
      ),
    );
  }

  /** Retire a person from a date ('' for the sheet's today). Rejects (HTTP 400) when the date is not real. */
  async retire(personId: number, from: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/retire`,
        { from },
      ),
    );
  }

  /** Unretire a retired person on the sheet's today, keeping the retirement as a past one. Rejects
   *  (HTTP 400) when the person is not retired. */
  async unretire(personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/unretire`,
        {},
      ),
    );
  }

  /** Add a hold to a person from a date ('' for the sheet's today) to an optional date ('' for
   *  open-ended). Rejects (HTTP 400) when a date is not real or the to-date is before the from-date. */
  async hold(personId: number, from: string, to: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/hold`,
        { from, to },
      ),
    );
  }

  /** Flag the person with a reason until a date (yyyy-MM-dd); only a steward may. */
  async flag(personId: number, reason: string, until: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/flag`,
        { reason, until },
      ),
    );
  }

  /** Set the person's approver: a user name ('' for none). */
  async setApprover(personId: number, user: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/approver`,
        { user },
      ),
    );
  }

  /** Start the signed-in user watching the person, or stop when they already watch. */
  async toggleWatch(personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/watch`,
        {},
      ),
    );
  }

  /** Name another person on the sheet as a person's patron. Rejects (HTTP 400) for the person
   *  themselves or a patron already named. */
  async addPatron(personId: number, patronId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/patrons`,
        { patronId },
      ),
    );
  }

  /** Merge a person into another. Rejects (HTTP 400) unless the user is a steward, for the same
   *  person, or when either of them is retired. */
  async merge(personId: number, intoId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/merge`,
        { intoId },
      ),
    );
  }

  /** Transfer a person to another sheet by id. Rejects (HTTP 400) unless the user is a steward, for a
   *  retired person, this sheet's own id, or a name, alias or contact already on the other sheet. */
  async transfer(personId: number, toSheet: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/transfer`,
        { toSheet },
      ),
    );
  }

  /** Undo the transfer that brought a person to this sheet, sending them back by the transfer's rules.
   *  Rejects (HTTP 400) unless the user is a steward, on the sheet's today the person arrived, for a
   *  person who arrived by transfer. */
  async transferUndo(personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/transfer-undo`,
        {},
      ),
    );
  }

  /** Undo the last merge into a person: the merged person is back with the claims that came from them
   *  and their own aliases. Rejects (HTTP 400) unless the user is the steward who made it, on the
   *  sheet's today it was made, for a person with a merge to undo. */
  async mergeUndo(personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/merge-undo`,
        {},
      ),
    );
  }

  /** Give a person an alias. Rejects (HTTP 400) for a blank alias or one equal (as names are
   *  compared) to any name or alias on the sheet. */
  async addAlias(personId: number, alias: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/aliases`,
        { alias },
      ),
    );
  }

  /** Add a claim to a person. Rejects (HTTP 400) when the amount or date is not acceptable. */
  async addClaim(personId: number, claim: ClaimInput): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/claims`,
        claim,
      ),
    );
  }

  /** Quick-add a DRAFT claim of `amount`, dated the sheet's today with an empty note, for the person
   *  named `name` (matched ignoring case and surrounding spaces), adding them with grade A when the
   *  name is not on the sheet. One change: rejects (HTTP 400) and writes nothing when either the
   *  person or the claim is refused. */
  async quickAdd(name: string, amount: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/quick-claims`, { name, amount }),
    );
    this.noteAdded(sheet);
  }

  /** Change a claim's amount, date and note. Rejects when refused. */
  async editClaim(claimId: number, claim: ClaimInput): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.put<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}`,
        claim,
      ),
    );
  }

  /** Open a claim's editor: lock the claim for the signed-in user until it is saved or cancelled.
   *  Rejects (HTTP 400) when the claim cannot be edited or another user's editor locks it. */
  async lockClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/lock`,
        {},
      ),
    );
  }

  /** Cancel a claim's editor: release the signed-in user's lock on it. Rejects (HTTP 400) when
   *  another user's editor locks it. */
  async unlockClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/unlock`,
        {},
      ),
    );
  }

  /** Change a claim's status ({@code reason}: why a pending claim is rejected, or the void reason chosen
   *  from the sheet's list; {@code date}: for settle, the date it is settled as of, blank for now).
   *  Rejects (HTTP 400) when its current status does not allow it. */
  async claimAction(claimId: number, action: ClaimAction, reason = '', date = ''): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.put<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/status`,
        { action, reason, date },
      ),
    );
  }

  /** Move a DRAFT, OPEN or PENDING claim to another person on the sheet (a steward only). Rejects
   *  (HTTP 400) when refused. */
  async reassignClaim(claimId: number, toPersonId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/reassign`,
        { toPersonId: String(toPersonId) },
      ),
    );
  }

  /** Set a DRAFT, OPEN or PENDING claim's due-by directly (steward only); it then stays as set.
   *  Rejects (HTTP 400) when refused. */
  async setClaimDueBy(claimId: number, dueBy: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/due-by`,
        { dueBy },
      ),
    );
  }

  /** Defer an OPEN claim until a date after the sheet's today. Rejects (HTTP 400) when refused. */
  async deferClaim(claimId: number, until: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/defer`,
        { until },
      ),
    );
  }

  /** Remind an OPEN or PENDING claim, once per sheet-today. Rejects (HTTP 400) when refused. */
  async remindClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/remind`,
        {},
      ),
    );
  }

  /** Hold or release an OPEN or PENDING claim (a toggle). Rejects (HTTP 400) when refused. */
  async holdClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/hold`,
        {},
      ),
    );
  }

  /** Waive an OPEN or PENDING claim's late charge (steward only, once). Rejects (HTTP 400) when refused. */
  async waiveClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/waive`,
        {},
      ),
    );
  }

  /** Re-date an OPEN or PENDING claim (steward only). Rejects (HTTP 400) when refused. */
  async redateClaim(claimId: number, date: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/redate`,
        { date },
      ),
    );
  }

  /** Share a claim with another person on the sheet. Rejects (HTTP 400) when refused. */
  async shareClaim(claimId: number, personId: number, share: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/share`,
        { personId: String(personId), share },
      ),
    );
  }

  /** Split an amount off an OPEN claim into a new OPEN claim. Rejects (HTTP 400) when refused. */
  async splitClaim(claimId: number, amount: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/split`,
        { amount },
      ),
    );
  }

  /** Part-settle an OPEN claim: split the amount off and settle the new claim at once. Rejects (HTTP 400)
   *  when the split or the settle is refused. */
  async settlePartClaim(claimId: number, amount: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/settle-part`,
        { amount },
      ),
    );
  }

  /** Add a proof to a claim (not a SETTLED or VOID one). Rejects (HTTP 400) when refused. */
  async addProof(claimId: number, kind = ''): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/proof`,
        { kind },
      ),
    );
  }

  /** Assign a REVIEW claim's review to a user (steward only; the user must not be blank). Rejects
   *  (HTTP 400) when refused. */
  async assignReview(claimId: number, user: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/review-assign`,
        { user },
      ),
    );
  }

  /** Comment a claim (the text must not be empty). Rejects (HTTP 400) when refused. */
  async addComment(claimId: number, text: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/comment`,
        { text },
      ),
    );
  }

  /** Add a line (label, quantity, unit amount) to a DRAFT claim: its amount becomes the lines'
   *  amounts added up. Rejects (HTTP 400) when refused. */
  async addClaimLine(claimId: number, line: { label: string; qty: string; unit: string }): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/lines`,
        line,
      ),
    );
  }

  /** Re-settle a SETTLED claim at the figure it would show today as an open claim bound by no
   *  statement (a steward only). Rejects (HTTP 400) when refused. */
  async resettleClaim(claimId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(claimId)}/resettle`,
        {},
      ),
    );
  }

  /** Open the selected claims together: each that can be opened is opened and numbered in list
   *  order; each that cannot is left as it is. Clears the selection once answered. Rejects (HTTP 400)
   *  when nothing is selected. */
  async bulkOpen(claimIds: number[]): Promise<BulkOpenResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & BulkOpenResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-open`,
        { claimIds },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    this.selectedClaims.set(new Set());
    return { opened: answer.opened, refused: answer.refused };
  }

  /** Give the selected people a grade together from a from-date ('' for the sheet's today), each in
   *  list order as the person form would. Clears the selection once answered. Rejects (HTTP 400) when
   *  nothing is selected or the grade or date is not acceptable. */
  async bulkGrade(personIds: number[], grade: Grade, from: string): Promise<BulkGradeResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & BulkGradeResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/bulk-grade`,
        { personIds, grade, from },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    this.selectedPeople.set(new Set());
    return { graded: answer.graded };
  }

  /** Hold the selected people together from a from-date ('' for the sheet's today) to an optional
   *  to-date, each in list order as the row's hold would. Clears the selection once answered. Rejects
   *  (HTTP 400) when nothing is selected or a date is not acceptable. */
  async bulkHold(personIds: number[], from: string, to: string): Promise<BulkHoldResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & BulkHoldResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/bulk-hold`,
        { personIds, from, to },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    this.selectedPeople.set(new Set());
    return { held: answer.held };
  }

  /** Retire the selected people together from a date ('' for the sheet's today), each in list order
   *  as the row's retire would. Clears the selection once answered. Rejects (HTTP 400) when nothing is
   *  selected or the date is not acceptable. */
  async bulkRetire(personIds: number[], from: string): Promise<BulkRetireResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & BulkRetireResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/bulk-retire`,
        { personIds, from },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    this.selectedPeople.set(new Set());
    return { retired: answer.retired };
  }

  /** Import people from lines of name,grade,terms,contact: every line is checked first by the person
   *  form's rules; one bad line refuses the whole import (HTTP 400) and nothing is written. A line naming
   *  a person on the sheet (by name or alias) updates them; any other line adds a person. */
  async importPeople(text: string): Promise<ImportPeopleResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & ImportPeopleResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/import`,
        { text },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    return { added: answer.added, updated: answer.updated };
  }

  /** Paste claims: lines of name,amount,date,note, each opened for the named person in order (added, or
   *  a matching DRAFT updated). Rejects (HTTP 400), writing nothing, when any line is refused. */
  async pasteClaims(text: string): Promise<PasteClaimsResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & PasteClaimsResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/paste`,
        { text },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    return { added: answer.added };
  }

  /** Settle the selected claims together: each in list order by the rules of settling one claim; each
   *  that cannot be settled is left as it is. Clears the selection once answered. Rejects (HTTP 400)
   *  when nothing is selected. */
  async bulkSettle(claimIds: number[]): Promise<BulkSettleResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & BulkSettleResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-settle`,
        { claimIds },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    this.selectedClaims.set(new Set());
    return { settled: answer.settled, refused: answer.refused };
  }

  /** Void the selected claims together with a reason ('' for none): each in list order by the rules of
   *  voiding one claim; each that cannot be voided is left as it is. Clears the selection once answered.
   *  Rejects (HTTP 400) when nothing is selected. */
  async bulkVoid(claimIds: number[], reason: string): Promise<BulkVoidResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & BulkVoidResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-void`,
        { claimIds, reason },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    this.selectedClaims.set(new Set());
    return { voided: answer.voided, refused: answer.refused };
  }

  /** Move the selected claims to another person together: each in list order by the rules of moving
   *  one claim; each that cannot be moved is left as it is. Clears the selection once answered.
   *  Rejects (HTTP 400) when nothing is selected or no person is chosen. */
  async bulkReassign(claimIds: number[], toPersonId: number): Promise<BulkReassignResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & BulkReassignResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-reassign`,
        { claimIds, toPersonId: String(toPersonId) },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    this.selectedClaims.set(new Set());
    return { reassigned: answer.reassigned, refused: answer.refused };
  }

  /** Re-date the selected claims together: each in list order by the rules of re-dating one claim;
   *  each that cannot be re-dated is left as it is. A blank date is the sheet's today. Clears the
   *  selection once answered. Rejects (HTTP 400) when nothing is selected or the date is not real. */
  async bulkRedate(claimIds: number[], date: string): Promise<BulkRedateResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & BulkRedateResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/bulk-redate`,
        { claimIds, date },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    this.selectedClaims.set(new Set());
    return { redated: answer.redated, refused: answer.refused };
  }

  /** Set the rate (a percent) for a grade from a from-date ('' for none) through a to-date ('' for none), replacing the grade's rate
   *  with that from-date. Rejects (HTTP 400) when the percent or the date is not acceptable. */
  /** Preview a candidate rate for a grade: how many OPEN and PENDING claims of people on that grade
   *  (on the claim's date) would show a different due, and the sum of the differences. Saves nothing.
   *  Rejects (HTTP 400) when the grade or percent is not valid. */
  async previewRate(grade: Grade, pct: string): Promise<{ count: number; diff: string }> {
    const sheet = this.requireSheet();
    return firstValueFrom(
      this.http.get<{ count: number; diff: string }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/rate-preview`,
        { params: { grade, pct } },
      ),
    );
  }

  /** A sheet's consolidated figures over itself and all its descendants (the sheets naming it as
   *  their parent, and theirs): people, due-total and overdue-total, each sheet's as it shows them, added up.
   *  With {@code asOf} (yyyy-MM-dd): every sheet of the tree as it stood at the end of that day. */
  async consolidated(id: string, asOf = ''): Promise<ConsolidatedDto> {
    return firstValueFrom(
      this.http.get<ConsolidatedDto>(
        `/api/sheets/${encodeURIComponent(id)}/consolidated`,
        asOf ? { params: { asOf } } : {},
      ),
    );
  }

  /** Each pool member's cut as it stood at the end of every period whose to-date is on or before the
   *  sheet's today (with {@code asOf}, that date instead), periods by from-date. */
  async cutHistory(id: string, asOf = ''): Promise<CutHistoryDto[]> {
    const res = await firstValueFrom(
      this.http.get<{ cuts: CutHistoryDto[] }>(
        `/api/sheets/${encodeURIComponent(id)}/cut-history`,
        asOf ? { params: { asOf } } : {},
      ),
    );
    return res.cuts;
  }

  /** Every person of the sheet's tree whose name or an alias contains the text (case ignored), one
   *  line each as "sheet-id name due-total": this sheet's people first, then the other sheets' by id. */
  /** A sheet's summary due-total per grade, read by id without loading or creating it: exists is
   *  false for a sheet never used. Saves nothing. */
  async gradeTotals(id: string): Promise<{ exists: boolean; totals: Record<string, string> }> {
    return firstValueFrom(
      this.http.get<{ exists: boolean; totals: Record<string, string> }>(
        `/api/sheets/${encodeURIComponent(id)}/grade-totals`,
      ),
    );
  }

  /** The people of the sheet's whole tree (this sheet first in list order, then the other sheets by
   *  sheet id), each row sheet id, name, grade and due-total as that sheet shows them. A read. */
  async treeExport(id: string): Promise<string[][]> {
    const res = await firstValueFrom(
      this.http.get<{ rows: string[][] }>(`/api/sheets/${encodeURIComponent(id)}/tree-export`),
    );
    return res.rows;
  }

  async treeSearch(id: string, text: string): Promise<string[]> {
    const res = await firstValueFrom(
      this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(id)}/search`, { params: { text } }),
    );
    return res.lines;
  }

  /** The active sheet's audit lines as the audit file holds them, newest first; with a name, only the
   *  lines about that person (name=… or person=…). Saves nothing. */
  /** A claim's timeline: the audit lines about it, newest first, as the audit file holds them. A read. */
  async claimTimeline(claimId: number): Promise<string[]> {
    const sheet = this.requireSheet();
    const res = await firstValueFrom(
      this.http.get<{ lines: string[] }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(String(claimId))}/timeline`,
      ),
    );
    return res.lines;
  }

  /** The active sheet's activity: "<user> <EVENT> <count>" per user and event in its audit lines,
   *  sorted by user then event. A read. */
  async activityLines(): Promise<string[]> {
    const sheet = this.requireSheet();
    const res = await firstValueFrom(
      this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/activity`),
    );
    return res.lines;
  }

  async auditLines(name: string): Promise<string[]> {
    const sheet = this.requireSheet();
    const res = await firstValueFrom(
      this.http.get<{ lines: string[] }>(`/api/sheets/${encodeURIComponent(sheet.id)}/audit`, { params: { name } }),
    );
    return res.lines;
  }

  /** Import rates: lines of grade,rate,from,to, each set in order as the rate form sets it. Rejects
   *  (HTTP 400), setting nothing, when any line fails the rate form's rules. */
  async importRates(text: string): Promise<ImportRatesResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & ImportRatesResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/rates/import`,
        { text },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    return { set: answer.set };
  }

  /** Paste opening balances: lines of name,period,amount, each adding its amount to the person's
   *  carried figure for the period. Rejects (HTTP 400), writing nothing, when any line is refused. */
  async importOpenings(text: string): Promise<ImportOpeningsResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & ImportOpeningsResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/openings/import`,
        { text },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    return { set: answer.set };
  }

  async setRate(grade: Grade, pct: string, from: string, to = ''): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.put<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/rates`, { grade, pct, from, to }),
    );
  }

  /** Withdraw the newest version of a grade's rate for a from-date ('' for the one from the start): the
   *  version before it applies again, or with none the rate is gone. Rejects (HTTP 400) for anyone but a
   *  steward. */
  async withdrawRate(grade: Grade, from: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/rates/withdraw`, { grade, from }),
    );
  }

  /** Add a period to the active sheet. Rejects (HTTP 400) when its name is blank or already used,
   *  a date is not real, its from-date is after its to-date, or it overlaps another period. */
  async addPeriod(period: PeriodInput): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/periods`, period),
    );
  }

  /** Generate one period per calendar month from the from-date's month to the to-date's month ('' for
   *  the defaults), leaving out a month already named or overlapping a period. Rejects (HTTP 400) when a
   *  date is not real or the to-date is before the from-date. */
  async generatePeriods(from: string, to: string): Promise<GeneratePeriodsResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & GeneratePeriodsResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/periods/generate`,
        { from, to },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    return { made: answer.made };
  }

  /** Generate the twelve monthly periods of fiscal year FY<year> exactly as {@link generatePeriods}
   *  does. Rejects (HTTP 400) when the year is not yyyy. */
  async generateFiscalYear(year: string): Promise<GeneratePeriodsResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & GeneratePeriodsResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/periods/generate-fy`,
        { year },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    return { made: answer.made };
  }

  /** Roll fiscal year FY<year> over: make the next fiscal year's periods and carry each person's open
   *  figure into its first period. Rejects (HTTP 400) for a bad year, a year with no periods, or a
   *  user who is not a steward. */
  async rollover(year: string): Promise<GeneratePeriodsResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & GeneratePeriodsResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/periods/rollover`,
        { year },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    return { made: answer.made };
  }

  /** Undo the sheet's last rollover: its periods are removed and its openings taken back. Rejects
   *  (HTTP 400) on a later sheet-today, for anyone but the steward who made it, or when a claim belongs
   *  to a period it made. */
  async undoRollover(): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/periods/rollover-undo`, {}),
    );
  }

  /** Generate the four calendar quarters of the year as periods named <yyyy>-Q1 to <yyyy>-Q4, leaving
   *  out a quarter already named or overlapping a period. Rejects (HTTP 400) when the year is not yyyy. */
  async generateQuarters(year: string): Promise<GeneratePeriodsResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & GeneratePeriodsResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/periods/generate-quarters`,
        { year },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    return { made: answer.made };
  }

  /** Add a plan to a person. Rejects (HTTP 400) for a bad amount, date or interval, or an end before the start. */
  async addPlan(personId: number, plan: PlanInput): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/plans`,
        plan,
      ),
    );
  }

  /** Pause (true) or resume (false) a plan from the sheet's today. Rejects (HTTP 400) when the plan is
   *  already paused (pause) or not paused (resume). */
  async setPlanPaused(planId: number, paused: boolean): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/plans/${encodeURIComponent(planId)}/${paused ? 'pause' : 'resume'}`,
        {},
      ),
    );
  }

  /** Change a plan's amount from the sheet's today. Rejects (HTTP 400) for a bad amount. */
  async setPlanAmount(planId: number, amount: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/plans/${encodeURIComponent(planId)}/amount`,
        { amount },
      ),
    );
  }

  /** Make the plans' claims due up to the sheet's today that are not made yet. */
  async generatePlans(): Promise<GeneratePlansResult> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto } & GeneratePlansResult>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/plans/generate`,
        {},
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    return { made: answer.made };
  }

  /** Close a period of the active sheet, fixing its due-total. Rejects when it is already closed. */
  async closePeriod(name: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/close`,
        {},
      ),
    );
  }

  /** Soft-close a period of the active sheet, fixing its figures while claims dated in it can still
   *  be changed. Rejects when it is already closed or soft-closed. */
  async softClosePeriod(name: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/soft-close`,
        {},
      ),
    );
  }

  /** Reopen a closed period of the active sheet, making its due-total live again. Rejects when it
   *  is not closed or the user is not a steward. */
  async reopenPeriod(name: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/reopen`,
        {},
      ),
    );
  }

  /** Lock a period of the active sheet so it cannot be reopened. Rejects when it is already locked
   *  or the user is not a steward. */
  async lockPeriod(name: string): Promise<void> {
    await this.postPeriodAction(name, 'lock');
  }

  /** Unlock a locked period of the active sheet. Rejects when it is not locked or the user is not a
   *  steward. */
  async unlockPeriod(name: string): Promise<void> {
    await this.postPeriodAction(name, 'unlock');
  }

  private async postPeriodAction(name: string, action: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/periods/${encodeURIComponent(name)}/${action}`,
        {},
      ),
    );
  }

  /** Save the sheet's settings given: the clerk limit ('' for no limit), the floor ('' for 1.00)
   *  the terms in days ('' for 14), a grade's own terms ('' for the sheet's)
   *  and/or the late percent ('' for 0.00) and/or the policy date ('' for the sheet's today); a setting left out is kept. Rejects (HTTP 400) when one
   *  is not valid. */
  async saveSettings(settings: SettingsChange): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.put<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/settings`, settings),
    );
  }

  /** Assign a role to a user name. Rejects (HTTP 400) when the name is blank or the role is not
   *  clerk, steward or viewer. */
  async setRole(user: string, role: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.put<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/roles`, { user, role }),
    );
  }

  /** Delegate the steward role to a user from a from-date to a to-date ('' for the sheet's today and
   *  the from-date). Rejects (HTTP 400) when the signed-in user is not a steward or the to-date is
   *  before the from-date. */
  async delegate(user: string, from: string, to: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/delegations`, { user, from, to }),
    );
  }

  /** Add a holiday (yyyy-MM-dd) to the sheet's list. Rejects (HTTP 400) when it is not a real date or
   *  is already on the list. */
  async addHoliday(date: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/holidays`, { date }),
    );
  }

  /** Save a claim template, replacing one of the same name. Rejects (HTTP 400) for a blank name or an
   *  amount the claim form would refuse. */
  async saveTemplate(template: TemplateDto): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/templates`, template),
    );
  }

  /** Add a DRAFT claim to a person from a template, with its amount and note as the store holds them
   *  now, dated like a claim with no date. Rejects (HTTP 400) when the claim form would refuse it. */
  async addClaimFromTemplate(personId: number, template: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(personId)}/template-claims`,
        { template },
      ),
    );
  }

  /** Add a pool to the sheet. Rejects (HTTP 400) when the name is blank or the sheet already has it. */
  async addPool(name: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/pools`, { name }));
  }

  /** Add a person to a pool with a share percent. Rejects (HTTP 400) when the person is already in the
   *  pool or the share is not more than 0.00 and at most 100.00 with up to two decimals, or the to-date
   *  (optional, yyyy-MM-dd; '' when none) is before the from-date (likewise). */
  async addPoolMember(pool: string, personId: number, share: string, from = '', to = ''): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/pool-members`, {
        pool,
        personId,
        share,
        from,
        to,
      }),
    );
  }

  /** Add another pool to a pool with a share percent. Rejects (HTTP 400) when that pool is already a
   *  member of a pool, would contain itself, would make a chain of pools more than three deep, or the
   *  share is not acceptable. */
  async addPoolPoolMember(pool: string, memberPool: string, share: string, from = '', to = ''): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/pool-members`, {
        pool,
        memberPool,
        share,
        from,
        to,
      }),
    );
  }

  /** Add a crew with a lead to the sheet. Rejects (HTTP 400) when the name is blank or the sheet
   *  already has it. */
  async addCrew(name: string, leadId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/crews`, { name, leadId }));
  }

  /** Add a person to a crew. Rejects (HTTP 400) when the person leads the crew or is already in it. */
  async addCrewMember(crew: string, personId: number): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/crew-members`, { crew, personId }),
    );
  }

  /** Add a reason to the sheet's list of void reasons. Rejects (HTTP 400) when it is blank or is
   *  already on the list. */
  async addVoidReason(reason: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/void-reasons`, { reason }),
    );
  }

  /** Add a grade to the sheet (one to three capital letters, not yet a grade). Rejects (HTTP 400) anything else. */
  async addGrade(grade: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/grades`, { grade }));
  }

  /** Retire a grade on the sheet: it can no longer be chosen for a person. */
  async retireGrade(grade: Grade): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/grades/retire`, { grade }),
    );
  }

  /** Merge a grade into another (a steward only): everyone whose grade in force on the sheet's today is
   *  {@code from} is given {@code into} from the sheet's today. Answers how many people were given it.
   *  Rejects (HTTP 400) the same grade twice, or a user who is not a steward. */
  async mergeGrade(from: Grade, into: Grade): Promise<number> {
    const sheet = this.requireSheet();
    const mine = ++this.seq;
    const answer = await firstValueFrom(
      this.http.post<{ sheet: SheetDto; merged: number }>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/grades/merge`,
        { from, into },
      ),
    );
    if (mine === this.seq) this.current.set(answer.sheet);
    return answer.merged;
  }

  /** Add a note to the sheet, by the signed-in user, dated the sheet's today. */
  async addNote(text: string): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/notes`, { text }));
  }

  /** The active sheet, for a change: refused while an as-of date is set (the screen then shows the
   *  past, and nothing is written). */
  private requireSheet(): SheetDto {
    const sheet = this.current();
    if (!sheet) throw new Error('No sheet loaded.');
    if (this.asOf()) throw new Error('Nothing can be changed while the sheet is shown as of a date.');
    return sheet;
  }

  /** Remember the people on the current sheet that were not on {@code before}. */
  private noteAdded(before: SheetDto): void {
    const after = this.current();
    if (!after || after.id !== before.id) return;
    const had = new Set((before.people ?? []).map((p) => p.id));
    const added = (after.people ?? []).filter((p) => !had.has(p.id)).map((p) => p.id);
    if (added.length > 0) this.addedHere.set(new Set([...this.addedHere(), ...added]));
  }

  private async apply(request: Observable<SheetDto>): Promise<void> {
    const mine = ++this.seq;
    const updated = await firstValueFrom(request);
    if (mine === this.seq) this.current.set(updated);
  }
}
