import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, DOCUMENT, computed, effect, inject, signal, untracked, viewChild } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Claim, Claims, addDays, cents, holderCents, ownCents, roundsHalfUp, shareCents, dueBy, claimDueCents, counts, dueText, graceOf, isBound, isDeferred, isOpen, isOverdue, isPendingLate, isReviewLate, money } from '../claims/claims';
import { Period, Periods, periodOf } from '../periods/periods';
import { GradeFrom, Rate, RatePreview, Rates, gradeAt, rateAt } from '../rates/rates';
import { Settings } from '../settings/settings';
import { Dashboard } from '../dashboard/dashboard';
import { Delegation } from '../delegation/delegation';
import { AuditViewer } from '../audit/audit-viewer';
import { Activity } from '../activity/activity';
import { Holidays } from '../holidays/holidays';
import { Grades } from '../grades/grades';
import { TreeSearch } from '../search/tree-search';
import { Header } from '../header/header';
import { ClassicSummary, GradeSummary, PeriodSummary, StatusSummary, SUMMARY_STATUSES, Summary, VoidReasonSummary } from '../summary/summary';
import { VoidReasonsList } from '../void-reasons/void-reasons';
import { Pools } from '../pools/pools';
import { CrewTotal, Crews } from '../crews/crews';
import { ClaimTemplatesList } from '../claim-templates/claim-templates';
import { SheetNotesList } from '../sheet-notes/sheet-notes';
import { VoidReasons } from '../../core/void-reasons';
import { PersonPlans, Plan } from '../plans/plans';

interface Person {
  id: number;
  name: string;
  /** The grade in force on the sheet's today when read. */
  grade: string;
  /** Every grade the person has, each from its date (the first from the beginning of time: null). */
  grades: GradeFrom[];
  /** The version an edit of this person must name; it goes up on every saved edit. */
  version: number;
  /** How many statements were taken for this person. */
  statementCount: number;
  /** The last statement's due-total ("n/a" when it had none); null before the first. */
  statedTotal: string | null;
  /** The last statement's date (the sheet's today then); null before the first. */
  statementDate: string | null;
  /** The date the person is retired from; null when not retired. A date set means retired at once, whatever the date. */
  retiredFrom: string | null;
  /** Whether the person has any hold. */
  held: boolean;
  /** The person's holds, earliest first: their OPEN claims dated within one, unless bound by a statement, count in no live total. */
  holds: Hold[];
  /** The person's own terms in days in force on the sheet's today; null when they have none (their grade's, else the sheet's, apply). */
  terms?: number | null;
  /** The person's contact, trimmed and lower-cased; null when they have none. */
  contact?: string | null;
  /** The person's tags: trimmed, lower-cased, no repeats, sorted; empty: none. */
  tags?: string[];
  /** The person's aliases, sorted as names are compared (ignoring case). */
  aliases?: string[];
  /** Whether the person's name or an alias is used as a name or alias on another sheet of the sheet's tree. */
  clashing?: boolean;
  /** The sheet the person was transferred from; null when they were not transferred here. */
  origin?: string | null;
  /** The person's past retirements: each from its date to the day they were unretired. */
  retirements?: { from: string; to: string }[];
  /** The person's snapshot lines, oldest first: "<the day being left> <due-total>". */
  snapshots?: string[];
  /** Each statement still standing, by date oldest first: "<statement date> <due-total>". */
  statements?: string[];
  /** The reason of the person's flag while the sheet's today is on or before its until-date; "" when none is in force. */
  flagShown?: string;
  /** The user who may approve or reject the person's PENDING claims as a steward may; "" when none. */
  approver?: string;
}

/** The keys the people list can be sorted by on the screen. */
const SORT_KEYS = ['added', 'name', 'grade', 'due-total'] as const;
type SortKey = (typeof SORT_KEYS)[number];

/** A name as names are compared: trimmed, ignoring case. */
function nameKey(name: string): string {
  return name.trim().toLowerCase();
}

/** A hold from a date to an optional date (inclusive; null: open-ended). */
interface Hold {
  from: string;
  to: string | null;
}

/** Whether the person's retirement date is reached: the sheet's today is on or after it. */
function retiredOn(p: Person | undefined, today: string | null): boolean {
  return p?.retiredFrom != null && today !== null && today >= p.retiredFrom;
}

/**
 * Whether an OPEN or PENDING claim unbound by a statement is left out of the live totals: its person's
 * retirement date is reached. A hold (the person's or the claim's own) no longer leaves it out; a hold
 * only pauses the person's pool cut.
 */
function leftOut(_c: Claim, p: Person | undefined, today: string | null): boolean {
  return retiredOn(p, today);
}

/** A person's due (cents) of open claims by age: 0–30 days, 31–60, 61 or more. */
interface Aged {
  d30: number;
  d60: number;
  older: number;
}

/** One person named as another's patron. */
/** A person of the tree as the consolidated figures take them. */
interface ConsolidatedMember {
  names: string[];
  due: string | null;
  overdue: string;
  /** Settled-total, open-total and cut total (two decimals; absent from an older server: 0.00). */
  settled?: string;
  open?: string;
  cut?: string;
}

/** The descendants' figures added up, with this sheet's own figures (see the consolidated endpoint; as of the as-of date while one is set). */
interface Consolidated {
  peopleCount: number;
  dueTotal: string;
  overdueTotal: string;
  selfPeopleCount: number;
  selfDueTotal: string;
  selfOverdueTotal: string;
  /** Each person of the descendants: name and aliases, due-total (null: n/a) and overdue-total. */
  members?: ConsolidatedMember[];
  /** Each person of this sheet (as of the as-of date): as members. */
  selfMembers?: ConsolidatedMember[];
  /** Per grade, the descendants' due-totals of the people on it (retired left out), added up. */
  gradeDueTotals: Record<string, string>;
  /** Per status, how many of the descendants' claims have it. */
  statusCounts: Record<string, number>;
  /** Per grade, this sheet's own (as of the as-of date). */
  selfGradeDueTotals: Record<string, string>;
  /** Per status, this sheet's own (as of the as-of date). */
  selfStatusCounts: Record<string, number>;
  /** How many of the descendants' counting claims are overdue, added up. */
  overdueCount?: number;
  /** This sheet's own overdue count (as of the as-of date). */
  selfOverdueCount?: number;
}

interface Patron {
  personId: number;
  patronId: number;
}

/**
 * Whether a claim counts in the live totals: as {@link counts}, but not an OPEN or PENDING one whose person
 * has reached their retirement date or dated
 * within one of its person's holds, unless a statement binds it; never one deferred on the sheet's today.
 */
function countsLive(c: Claim, p: Person | undefined, today: string | null): boolean {
  return counts(c, today) && !(isOpen(c) && !isBound(c) && leftOut(c, p, today));
}

/**
 * Whether a claim counts toward claimed and the claimed-total: as {@link countsLive} (a hold, the
 * person's or the claim's own, takes nothing out of either).
 */
function countsClaimed(c: Claim, p: Person | undefined, today: string | null): boolean {
  return counts(c, today) && !(isOpen(c) && !isBound(c) && retiredOn(p, today));
}

/**
 * A claim's status at the end of a date (yyyy-mm-dd), as its status log records it: the status of the
 * last line dated on or before it; null when the claim was added after it. A claim with no log read
 * has its status now.
 */
function statusAt(c: Claim, end: string): string | null {
  const log = c.log ?? [];
  if (log.length === 0) return c.status;
  let status: string | null = null;
  for (const line of log) {
    const m = /^(\S+) by .* on (\d{4}-\d{2}-\d{2}) due=/.exec(line);
    if (m !== null && m[2] <= end) status = m[1];
  }
  return status;
}

/**
 * Whether a claim counts in a period's figures: by the status it had at the end of the period's last
 * day (OPEN, PENDING or SETTLED); never one deferred on the sheet's today, nor one open then, dated
 * within one of its person's holds and not bound by a statement.
 */
function countsAtEnd(c: Claim, p: Person | undefined, today: string | null, end: string): boolean {
  const status = statusAt(c, end);
  if (status === null || isDeferred(c, today)) return false;
  const open = status === 'OPEN' || status === 'PENDING';
  if (!open && status !== 'SETTLED') return false;
  // The hold leaves out a claim that is still open (as isBound, by its status now).
  return !((c.status === 'OPEN' || c.status === 'PENDING') && !isBound(c) && leftOut(c, p, today));
}

/** A CSV field: wrapped in double quotes (inner quotes doubled) when it holds a comma, a quote or a line break. */
function csvField(v: string): string {
  return /[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
}

// The people on the active sheet: a form to add (or edit) a person, and the list in the order added.
/** The people-list columns that can be switched off, by their cell's data-testid suffix. */
const PERSON_COLUMNS = [
  'claimed', 'due-total', 'statement-count', 'stated-total', 'statement-date', 'overdue-count', 'overdue-total',
  'patrons', 'backing', 'hold', 'retired', 'terms', 'contact', 'aliases', 'excess',
] as const;

@Component({
  selector: 'app-people',
  imports: [Activity, AuditViewer, Claims, ClassicSummary, Dashboard, Delegation, Header, Grades, Holidays, Periods, Rates, Settings, Summary, VoidReasonsList, ClaimTemplatesList, SheetNotesList, Pools, Crews, PersonPlans, TreeSearch],
  template: `
    <app-header
      [peopleCount]="people().length"
      [statuses]="statusSummary()"
      [dueTotal]="dueTotal()"
      [overdueTotal]="overdueTotal()"
      [myDueTotal]="myDueTotal()"
      [myOverdueTotal]="myOverdueTotal()"
      [myCrewDueTotal]="myCrewDueTotal()"
      [myReviewsCount]="myReviewsCount()"
      [watchedDueTotal]="watchedDueTotal()"
    />
    <app-dashboard
      [steward]="steward()"
      [pending]="treeStatusCount('PENDING')"
      [review]="treeStatusCount('REVIEW')"
      [overdue]="treeOverdueCount()"
    />
    <app-rates [rates]="rates()" [previewer]="previewRate" (saved)="rateSaved($event)" (withdrawn)="rates.set($event)" />
    <app-settings />
    <app-delegation />
    <app-grades />
    <app-holidays />
    <app-tree-search />
    <app-audit-viewer />
    <app-activity />
    <app-void-reasons />
    <app-claim-templates />
    <app-sheet-notes />
    <app-pools #poolList [people]="people()" />
    <app-crews [people]="people()" [labels]="namesWithGrade()" [dues]="duesByPerson()" (totals)="crewTotals.set($event)" (changed)="poolList.reload()" />
    <app-periods [periods]="periods()" [dueTotals]="periodDueTotals()" [claimCounts]="periodClaimCounts()" (saved)="periodSaved($event)" (replaced)="periods.set($event)" />
    <app-summary [grades]="gradeSummary()" [periods]="periodSummary()" [statuses]="statusSummary()" [voids]="voidSummary()" [reviewLate]="reviewLateCount()" [pendingLate]="pendingLateCount()" />
    <app-classic-summary [periods]="classicPeriodSummary()" [dueTotal]="classicDueTotal()" />
    <section aria-labelledby="dups-heading">
      <h2 id="dups-heading">Duplicate claims</h2>
      <button type="button" data-testid="dups-show" (click)="dupsShown.set(true)">Show duplicates</button>
      @if (dupsShown()) {
        <ul>
          @for (d of duplicates(); track d) {
            <li data-testid="dup-line">{{ d }}</li>
          }
        </ul>
      }
    </section>
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <form aria-label="Person" (submit)="submit($event)">
        <label for="person-form-name">Name</label>
        <input
          id="person-form-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set(inputValue($event)); error.set(null)"
        />
        <label for="person-form-grade">Grade</label>
        <select
          id="person-form-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set(inputValue($event)); error.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <label for="person-form-grade-from">Grade from</label>
        <input
          id="person-form-grade-from"
          type="date"
          data-testid="person-form-grade-from"
          [value]="gradeFrom()"
          (input)="gradeFrom.set(inputValue($event)); error.set(null)"
        />
        <label for="person-form-terms">Terms (days, blank for none)</label>
        <input
          id="person-form-terms"
          inputmode="numeric"
          data-testid="person-form-terms"
          [value]="terms()"
          (input)="terms.set(inputValue($event)); error.set(null)"
        />
        <label for="person-form-terms-from">Terms from (blank for always)</label>
        <input
          id="person-form-terms-from"
          type="date"
          data-testid="person-form-terms-from"
          [value]="termsFrom()"
          (input)="termsFrom.set(inputValue($event)); error.set(null)"
        />
        <label for="person-form-contact">Contact (blank for none)</label>
        <input
          id="person-form-contact"
          data-testid="person-form-contact"
          [value]="contact()"
          (input)="contact.set(inputValue($event)); error.set(null)"
        />
        <label for="person-form-tags">Tags (comma separated)</label>
        <input
          id="person-form-tags"
          data-testid="person-form-tags"
          [value]="tags()"
          (input)="tags.set(inputValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="person-form-submit" [disabled]="busy()">
          {{ editingId() === null ? 'Add person' : 'Save person' }}
        </button>
        @if (editingId() !== null) {
          <button type="button" data-testid="person-form-cancel" (click)="cancel()">Cancel</button>
        }
        @if (error(); as err) {
          <p role="alert" data-testid="person-form-error">{{ err }}</p>
        }
      </form>
      <section aria-label="Snapshot comparison">
        <label for="snapshot-from">Compare snapshot from</label>
        <input id="snapshot-from" type="date" data-testid="snapshot-from" [value]="snapshotFrom()"
          (input)="snapshotFrom.set(inputValue($event))" />
        <label for="snapshot-to">to</label>
        <input id="snapshot-to" type="date" data-testid="snapshot-to" [value]="snapshotTo()"
          (input)="snapshotTo.set(inputValue($event))" />
        <button type="button" data-testid="snapshot-compare" (click)="compareSnapshots()">Compare snapshots</button>
        <ul aria-label="Snapshot comparison lines">
          @for (l of snapshotLines(); track $index) {
            <li data-testid="snapshot-line">{{ l }}</li>
          }
        </ul>
      </section>
      <section aria-label="Sheet comparison">
        <label for="compare-sheet">Compare with sheet</label>
        <input id="compare-sheet" type="text" data-testid="compare-sheet" [value]="compareOther()"
          (input)="compareOther.set(inputValue($event))" />
        <button type="button" data-testid="compare" (click)="compareSheets()">Compare</button>
        <ul aria-label="Sheet comparison lines">
          @for (l of compareLines(); track $index) {
            <li data-testid="compare-line">{{ l }}</li>
          }
        </ul>
      </section>
      <section aria-label="Consolidated figures">
        <p>Consolidated (this sheet and its descendants): people
          <strong data-testid="consolidated-people-count">{{ consolidatedPeople() }}</strong>,
          due total <strong data-testid="consolidated-due-total">{{ consolidatedDueTotal() }}</strong>,
          overdue total <strong data-testid="consolidated-overdue-total">{{ consolidatedOverdueTotal() }}</strong>,
          settled total <strong data-testid="consolidated-settled-total">{{ consolidatedSettledTotal() }}</strong>,
          open total <strong data-testid="consolidated-open-total">{{ consolidatedOpenTotal() }}</strong>,
          cut total <strong data-testid="consolidated-cut-total">{{ consolidatedCutTotal() }}</strong></p>
        <ul aria-label="Consolidated due total per grade">
          @for (g of consolidatedGrades(); track g.grade) {
            <li>Grade {{ g.grade }}: <strong [attr.data-testid]="'consolidated-grade-' + g.grade + '-due-total'">{{ g.dueTotal }}</strong></li>
          }
        </ul>
        <ul aria-label="Consolidated claims per status">
          @for (s of consolidatedStatuses(); track s.status) {
            <li>{{ s.status }}: <strong [attr.data-testid]="'consolidated-status-' + s.status + '-count'">{{ s.count }}</strong></li>
          }
        </ul>
      </section>
      <p>Claimed total: <strong data-testid="rollup-claimed-total">{{ claimedTotal() }}</strong></p>
      <p>Due total: <strong data-testid="rollup-due-total">{{ dueTotal() }}</strong></p>
      <p>Overdue: <strong data-testid="rollup-overdue-count">{{ overdueCount() }}</strong>
        totalling <strong data-testid="rollup-overdue-total">{{ overdueTotal() }}</strong></p>
      <p>Settled total: <strong data-testid="rollup-settled-total">{{ settledTotal() }}</strong>
        — open total: <strong data-testid="rollup-open-total">{{ openTotal() }}</strong></p>
      <p>Cut total: <strong data-testid="rollup-cut-total">{{ money(cutTotal()) }}</strong></p>
      <p>Due by age: 0–30 <strong data-testid="rollup-aged-0-30">{{ money(agedTotal().d30) }}</strong>
        — 31–60 <strong data-testid="rollup-aged-31-60">{{ money(agedTotal().d60) }}</strong>
        — 61+ <strong data-testid="rollup-aged-61">{{ money(agedTotal().older) }}</strong></p>
      @if (tagDueTotals().length > 0) {
        <ul aria-label="Due total per tag">
          @for (t of tagDueTotals(); track t.tag) {
            <li>Tag {{ t.tag }}: <strong [attr.data-testid]="'tag-' + t.tag + '-due-total'">{{ t.dueTotal }}</strong></li>
          }
        </ul>
      }
      @if (monthDueTotals().length > 0) {
        <ul aria-label="Due total per month">
          @for (m of monthDueTotals(); track m.month) {
            <li>Month {{ m.month }}: <strong [attr.data-testid]="'month-' + m.month + '-due-total'">{{ m.dueTotal }}</strong></li>
          }
        </ul>
      }
      <form aria-label="Quick add a claim" (submit)="quickAdd($event)">
        <label for="quick-name">Quick add: name</label>
        <input
          id="quick-name"
          data-testid="quick-name"
          [value]="quickName()"
          (input)="quickName.set(inputValue($event)); quickError.set(null)"
        />
        <label for="quick-amount">Amount</label>
        <input
          id="quick-amount"
          data-testid="quick-amount"
          inputmode="decimal"
          [value]="quickAmount()"
          (input)="quickAmount.set(inputValue($event)); quickError.set(null)"
        />
        <button type="submit" data-testid="quick-submit" [disabled]="quickBusy()">Quick add</button>
        @if (quickError(); as err) {
          <p role="alert" data-testid="quick-error">{{ err }}</p>
        }
      </form>
      <form aria-label="Import people" (submit)="importPeople($event)">
        <label for="import-people">Import people, one per line: name,grade,terms,contact</label>
        <textarea
          id="import-people"
          data-testid="import-people"
          rows="4"
          [value]="importText()"
          (input)="importText.set(inputValue($event)); importError.set(null)"
        ></textarea>
        <button type="submit" data-testid="import-submit" [disabled]="importing()">Import people</button>
        @if (importAdded(); as n) {
          <p role="status">
            Added <strong data-testid="import-added">{{ n.added }}</strong>,
            updated <strong data-testid="import-updated">{{ n.updated }}</strong>
          </p>
        }
        @if (importError(); as err) {
          <p role="alert" data-testid="import-error">{{ err }}</p>
        }
      </form>
      <form aria-label="Paste claims" (submit)="pasteClaims($event)">
        <label for="paste-claims">Paste claims, one per line: name,amount,date,note</label>
        <textarea
          id="paste-claims"
          data-testid="paste-claims"
          rows="4"
          [value]="pasteText()"
          (input)="pasteText.set(inputValue($event)); pasteError.set(null)"
        ></textarea>
        <button type="submit" data-testid="paste-submit" [disabled]="pasting()">Open pasted claims</button>
        @if (pasteAdded(); as n) {
          <p role="status">Lines opened <strong data-testid="paste-added">{{ n.added }}</strong></p>
        }
        @if (pasteError(); as err) {
          <p role="alert" data-testid="paste-error">{{ err }}</p>
        }
      </form>
      <form aria-label="Paste opening balances" (submit)="importOpenings($event)">
        <label for="opening-import">Paste opening balances, one per line: name,period,amount</label>
        <textarea
          id="opening-import"
          data-testid="opening-import"
          rows="3"
          [value]="openingText()"
          (input)="openingText.set(inputValue($event)); openingError.set(null)"
        ></textarea>
        <button type="submit" data-testid="opening-import-submit" [disabled]="openingBusy()">Add opening balances</button>
        @if (openingDone() !== null) {
          <p role="status">Lines added <strong data-testid="opening-import-done">{{ openingDone() }}</strong></p>
        }
        @if (openingError(); as err) {
          <p role="alert" data-testid="opening-error">{{ err }}</p>
        }
      </form>
      <form aria-label="Generate plan claims" (submit)="generatePlans($event)">
        <button type="submit" data-testid="plan-generate" [disabled]="generatingPlans()">Generate plan claims</button>
        @if (plansGenerated() !== null) {
          <p role="status">Made <strong data-testid="plan-generated-count">{{ plansGenerated() }}</strong></p>
        }
        @if (plansGenerateError(); as err) {
          <p role="alert" data-testid="plan-generate-error">{{ err }}</p>
        }
      </form>
      <p>
        <input
          id="show-retired"
          type="checkbox"
          data-testid="show-retired"
          [checked]="session.showRetired()"
          (change)="session.showRetired.set(checkedValue($event))"
        />
        <label for="show-retired">Show retired</label>
        <label for="sort-by">Sort by</label>
        <select
          id="sort-by"
          data-testid="sort-by"
          [value]="session.sortBy()"
          (change)="session.sortBy.set(sortValue($event))"
        >
          @for (k of sortKeys; track k) {
            <option [value]="k">{{ k }}</option>
          }
        </select>
      </p>
      <fieldset>
        <legend>Columns shown</legend>
        @for (c of columns; track c) {
          <input
            type="checkbox"
            [id]="'column-' + c"
            [attr.data-testid]="'column-' + c"
            [checked]="shows(c)"
            (change)="showColumn(c, checkedValue($event))"
          />
          <label [attr.for]="'column-' + c">{{ c }}</label>
        }
      </fieldset>
      <p>
        <button type="button" data-testid="export-people" (click)="exportCsv()">Export people (CSV)</button>
        <button type="button" data-testid="export-claims" (click)="exportClaims()">Export claims (CSV)</button>
        <button type="button" data-testid="export-periods" (click)="exportPeriods()">Export period figures (CSV)</button>
        <button type="button" data-testid="export-tree" (click)="exportTree()">Export people of the tree (CSV)</button>
        <button type="button" data-testid="export-policy" (click)="exportPolicy()">Export policy versions (CSV)</button>
      </p>
      <section aria-label="Selected claims">
        <button type="button" data-testid="bulk-open" [disabled]="bulkOpening()" (click)="bulkOpen()">
          Open selected claims
        </button>
        @if (bulkOpenResult(); as r) {
          <p role="status">
            Opened <strong data-testid="bulk-opened">{{ r.opened }}</strong>,
            refused <strong data-testid="bulk-refused">{{ r.refused }}</strong>
          </p>
        }
        @if (bulkOpenError(); as err) {
          <p role="alert" data-testid="bulk-open-error">{{ err }}</p>
        }
        <button type="button" data-testid="bulk-settle" [disabled]="bulkSettling()" (click)="bulkSettle()">
          Settle selected claims
        </button>
        Last batch <strong data-testid="bulk-settle-batch">{{ lastBatch() ?? '' }}</strong>
        @if (bulkSettleResult(); as r) {
          <p role="status">
            Settled <strong data-testid="bulk-settled">{{ r.settled }}</strong>,
            refused <strong data-testid="bulk-settle-refused">{{ r.refused }}</strong>
          </p>
        }
        @if (bulkSettleError(); as err) {
          <p role="alert" data-testid="bulk-settle-error">{{ err }}</p>
        }
        @if (voidReasons.reasons().length > 0) {
          <label for="bulk-void-reason">Void reason for the selected claims</label>
          <select
            id="bulk-void-reason"
            data-testid="bulk-void-reason"
            (change)="setBulkVoidReason(inputValue($event))"
          >
            <option value="" [selected]="bulkVoidReason() === ''">Choose a reason</option>
            @for (r of voidReasons.reasons(); track r) {
              <option [value]="r" [selected]="bulkVoidReason() === r">{{ r }}</option>
            }
          </select>
        }
        <button type="button" data-testid="bulk-void" [disabled]="bulkVoiding()" (click)="bulkVoid()">
          Void selected claims
        </button>
        @if (bulkVoidResult(); as r) {
          <p role="status">
            Voided <strong data-testid="bulk-voided">{{ r.voided }}</strong>,
            refused <strong data-testid="bulk-void-refused">{{ r.refused }}</strong>
          </p>
        }
        @if (bulkVoidError(); as err) {
          <p role="alert" data-testid="bulk-void-error">{{ err }}</p>
        }
        <label for="bulk-reassign-to">Move the selected claims to</label>
        <select
          id="bulk-reassign-to"
          data-testid="bulk-reassign-to"
          (change)="bulkReassignTo.set(inputValue($event)); bulkReassignError.set(null)"
        >
          <option value="" [selected]="bulkReassignTo() === ''">Choose a person</option>
          @for (o of people(); track o.id) {
            <option [value]="o.id" [selected]="bulkReassignTo() === '' + o.id">{{ o.name }}</option>
          }
        </select>
        <button type="button" data-testid="bulk-reassign" [disabled]="bulkReassigning()" (click)="bulkReassign()">
          Move selected claims
        </button>
        @if (bulkReassignResult(); as r) {
          <p role="status">
            Moved <strong data-testid="bulk-reassigned">{{ r.reassigned }}</strong>,
            refused <strong data-testid="bulk-reassign-refused">{{ r.refused }}</strong>
          </p>
        }
        @if (bulkReassignError(); as err) {
          <p role="alert" data-testid="bulk-reassign-error">{{ err }}</p>
        }
        <label for="bulk-redate-date">Re-date the selected claims to</label>
        <input
          id="bulk-redate-date"
          data-testid="bulk-redate-date"
          type="date"
          [value]="bulkRedateDate()"
          (input)="bulkRedateDate.set(inputValue($event)); bulkRedateError.set(null)"
        />
        <button type="button" data-testid="bulk-redate" [disabled]="bulkRedating()" (click)="bulkRedate()">
          Re-date selected claims
        </button>
        @if (bulkRedateResult(); as r) {
          <p role="status">
            Re-dated <strong data-testid="bulk-redated">{{ r.redated }}</strong>,
            refused <strong data-testid="bulk-redate-refused">{{ r.refused }}</strong>
          </p>
        }
        @if (bulkRedateError(); as err) {
          <p role="alert" data-testid="bulk-redate-error">{{ err }}</p>
        }
      </section>
      <section aria-label="Selected people">
        <label for="bulk-grade">Grade the selected people</label>
        <select
          id="bulk-grade"
          data-testid="bulk-grade"
          [value]="bulkGradeValue()"
          (change)="bulkGradeValue.set(inputValue($event)); bulkGradeError.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === bulkGradeValue()">{{ g }}</option>
          }
        </select>
        <label for="bulk-grade-from">from</label>
        <input
          id="bulk-grade-from"
          type="date"
          data-testid="bulk-grade-from"
          [value]="bulkGradeFrom()"
          (input)="bulkGradeFrom.set(inputValue($event)); bulkGradeError.set(null)"
        />
        <button type="button" data-testid="bulk-grade-apply" [disabled]="bulkGrading()" (click)="bulkGrade()">
          Grade selected people
        </button>
        @if (bulkGradeResult(); as r) {
          <p role="status">Changed <strong data-testid="bulk-graded">{{ r.graded }}</strong></p>
        }
        @if (bulkGradeError(); as err) {
          <p role="alert" data-testid="person-error">{{ err }}</p>
        }
        <label for="bulk-retire-date">Retire the selected people from</label>
        <input
          id="bulk-retire-date"
          type="date"
          data-testid="bulk-retire-date"
          [value]="bulkRetireFrom()"
          (input)="bulkRetireFrom.set(inputValue($event)); bulkRetireError.set(null)"
        />
        <button type="button" data-testid="bulk-retire" [disabled]="bulkRetiring()" (click)="bulkRetire()">
          Retire selected people
        </button>
        @if (bulkRetireResult(); as r) {
          <p role="status">Retired <strong data-testid="bulk-retired">{{ r.retired }}</strong></p>
        }
        @if (bulkRetireError(); as err) {
          <p role="alert" data-testid="person-error">{{ err }}</p>
        }
        <label for="bulk-hold-from">Hold the selected people from</label>
        <input
          id="bulk-hold-from"
          type="date"
          data-testid="bulk-hold-from"
          [value]="bulkHoldFrom()"
          (input)="bulkHoldFrom.set(inputValue($event)); bulkHoldError.set(null)"
        />
        <label for="bulk-hold-to">to</label>
        <input
          id="bulk-hold-to"
          type="date"
          data-testid="bulk-hold-to"
          [value]="bulkHoldTo()"
          (input)="bulkHoldTo.set(inputValue($event)); bulkHoldError.set(null)"
        />
        <button type="button" data-testid="bulk-hold" [disabled]="bulkHolding()" (click)="bulkHold()">
          Hold selected people
        </button>
        @if (bulkHoldResult(); as r) {
          <p role="status">Held <strong data-testid="bulk-held">{{ r.held }}</strong></p>
        }
        @if (bulkHoldError(); as err) {
          <p role="alert" data-testid="person-error">{{ err }}</p>
        }
      </section>
      <ul data-testid="people-list">
        @for (p of listed(); track p.id) {
          <li [attr.data-testid]="'person-row-' + p.id">
            <input
              type="checkbox"
              [id]="'person-select-' + p.id"
              data-testid="person-select"
              [attr.aria-label]="'Select ' + p.name"
              [checked]="selectedPeople().has(p.id)"
              (change)="selectPerson(p.id, checkedValue($event))"
            />
            <span data-testid="person-name">{{ nameWithGrade(p) }}</span>
            <button
              type="button"
              data-testid="person-export"
              [attr.aria-label]="'Download ' + p.name + ' as CSV'"
              (click)="exportRow(p, $event)"
            >
              Export
            </button>
            <button
              type="button"
              data-testid="person-move-up"
              [attr.aria-label]="'Move ' + p.name + ' up'"
              [disabled]="moving() === p.id"
              (click)="move(p, 'up')"
            >
              Up
            </button>
            <button
              type="button"
              data-testid="person-move-down"
              [attr.aria-label]="'Move ' + p.name + ' down'"
              [disabled]="moving() === p.id"
              (click)="move(p, 'down')"
            >
              Down
            </button>
            — from <span data-testid="person-origin">{{ p.origin ?? '' }}</span>
            — clashing <span data-testid="person-clashing">{{ p.clashing ? 'yes' : 'no' }}</span>
            — grade <span data-testid="person-grade">{{ gradeToday(p) }}</span>
            <label [attr.for]="'person-inline-grade-' + p.id">Grade from today</label>
            <select
              [id]="'person-inline-grade-' + p.id"
              data-testid="person-inline-grade"
              (change)="setInlineGrade(p.id, inputValue($event))"
            >
              @for (g of grades; track g) {
                <option [value]="g" [selected]="g === (inlineGrades().get(p.id) ?? gradeToday(p))">{{ g }}</option>
              }
            </select>
            <button
              type="button"
              data-testid="person-inline-grade-save"
              [attr.aria-label]="'Save the grade of ' + p.name"
              [disabled]="inlineGrading() === p.id"
              (click)="inlineGrade(p)"
            >
              Save grade
            </button>
            @if (shows('terms')) {
            — terms <span data-testid="person-terms">{{ p.terms ?? '' }}</span>
            }
            @if (shows('contact')) {
            — contact <span data-testid="person-contact">{{ p.contact ?? '' }}</span>
            }
            — tags <span data-testid="person-tags">{{ (p.tags ?? []).join(', ') }}</span>
            <button
              type="button"
              [attr.data-testid]="'person-edit-' + p.id"
              [attr.aria-label]="'Edit ' + p.name"
              (click)="edit(p)"
            >
              Edit
            </button>
            @if (shows('claimed')) {
            — claimed <span data-testid="person-claimed">{{ claimedOf(p.id) }}</span>
            }
            @if (shows('due-total')) {
            — due <span data-testid="person-due-total">{{ dueText(dueOf(p)) }}</span>
            }
            — settled <span data-testid="person-settled-total">{{ money(splitOf(p).settled) }}</span>
            — open <span data-testid="person-open-total">{{ money(splitOf(p).open) }}</span>
            — <span data-testid="person-claims-OPEN-count">{{ claimCountOf(p.id, 'OPEN') }}</span> open claims,
            <span data-testid="person-claims-SETTLED-count">{{ claimCountOf(p.id, 'SETTLED') }}</span> settled
            — cut total <span data-testid="person-cut-total">{{ money(cutTotalOf(p.id)) }}</span>
            @for (period of periods(); track period.name) {
              — {{ period.name }}
              <span [attr.data-testid]="'person-period-' + period.name + '-due-total'">{{
                periodFigure(p.id, period.name)
              }}</span>
              carried <span [attr.data-testid]="'person-period-' + period.name + '-carried'">{{
                carriedFigure(p.id, period.name)
              }}</span>
            }
            — aged 0–30 <span data-testid="person-aged-0-30">{{ money(agedOf(p.id).d30) }}</span>
            — 31–60 <span data-testid="person-aged-31-60">{{ money(agedOf(p.id).d60) }}</span>
            — 61+ <span data-testid="person-aged-61">{{ money(agedOf(p.id).older) }}</span>
            @if (shows('overdue-count')) {
            — overdue <span data-testid="person-overdue-count">{{ overdueOf(p.id).count }}</span>
            }
            — score <span data-testid="person-score">{{ scoreOf(p) }}</span>
            <span data-testid="person-band">{{ bandOf(p) }}</span>
            @if (shows('overdue-total')) {
            totalling <span data-testid="person-overdue-total">{{ money(overdueOf(p.id).cents) }}</span>
            }
            @if (shows('statement-count')) {
            — statements <span data-testid="person-statement-count">{{ p.statementCount }}</span>
            }
            @if (shows('stated-total')) {
            — last stated <span data-testid="person-stated-total">{{ p.statedTotal ?? '' }}</span>
            }
            @if (shows('statement-date')) {
            on <span data-testid="person-statement-date">{{ p.statementDate ?? '' }}</span>
            }
            <ul [attr.aria-label]="'Statements of ' + p.name">
              @for (s of p.statements ?? []; track $index) {
                <li data-testid="person-statement-line-line">{{ s }}</li>
              }
            </ul>
            <label [attr.for]="'person-statement-asof-' + p.id">Statement as of</label>
            <input
              [id]="'person-statement-asof-' + p.id"
              type="date"
              data-testid="person-statement-asof"
              [value]="statementAsOfs().get(p.id) ?? ''"
              (input)="setHoldDate(statementAsOfs, p.id, inputValue($event))"
            />
            <button
              type="button"
              data-testid="person-statement"
              [attr.aria-label]="'Take statement for ' + p.name"
              [disabled]="stating() === p.id"
              (click)="statement(p)"
            >
              Statement
            </button>
            <button
              type="button"
              data-testid="person-unstate"
              [attr.aria-label]="'Cancel last statement for ' + p.name"
              [disabled]="stating() === p.id"
              (click)="unstate(p)"
            >
              Cancel statement
            </button>
            <button
              type="button"
              data-testid="person-export-statement"
              [attr.aria-label]="'Download statement of ' + p.name + ' (CSV)'"
              (click)="exportStatement(p)"
            >
              Statement (CSV)
            </button>
            @if (shows('retired')) {
            — retired <span data-testid="person-retired">{{ p.retiredFrom !== null ? 'yes' : 'no' }}</span>
            from <span data-testid="person-retired-from">{{ p.retiredFrom ?? '' }}</span>
            }
            <label [attr.for]="'person-retire-date-' + p.id">Retire from</label>
            <input
              [id]="'person-retire-date-' + p.id"
              type="date"
              data-testid="person-retire-date"
              [value]="retireDates().get(p.id) ?? ''"
              (input)="setRetireDate(p.id, inputValue($event))"
            />
            <button
              type="button"
              data-testid="person-retire"
              [attr.aria-label]="'Retire ' + p.name"
              [disabled]="retiring() === p.id"
              (click)="retire(p)"
            >
              Retire
            </button>
            <button
              type="button"
              data-testid="person-unretire"
              [attr.aria-label]="'Unretire ' + p.name"
              [disabled]="retiring() === p.id"
              (click)="unretire(p)"
            >
              Unretire
            </button>
            <ul [attr.aria-label]="'Past retirements of ' + p.name">
              @for (r of p.retirements ?? []; track $index) {
                <li data-testid="person-retirement-line">{{ r.from }} to {{ r.to }}</li>
              }
            </ul>
            <ul [attr.aria-label]="'Timeline of ' + p.name">
              @for (t of timelineOf(p); track $index) {
                <li data-testid="person-timeline-line">{{ t }}</li>
              }
            </ul>
            <ul [attr.aria-label]="'Snapshots of ' + p.name">
              @for (s of p.snapshots ?? []; track $index) {
                <li data-testid="person-snapshot-line">{{ s }}</li>
              }
            </ul>
            @if (shows('hold')) {
            — on hold <span data-testid="person-hold">{{ p.held ? 'yes' : 'no' }}</span>
            }
            <ul [attr.aria-label]="'Holds of ' + p.name">
              @for (h of p.holds; track $index) {
                <li data-testid="person-hold-line">{{ h.from }} – {{ h.to ?? 'open' }}</li>
              }
            </ul>
            <label [attr.for]="'person-hold-from-' + p.id">Hold from</label>
            <input
              [id]="'person-hold-from-' + p.id"
              type="date"
              data-testid="person-hold-from"
              [value]="holdFroms().get(p.id) ?? ''"
              (input)="setHoldDate(holdFroms, p.id, inputValue($event))"
            />
            <label [attr.for]="'person-hold-to-' + p.id">to</label>
            <input
              [id]="'person-hold-to-' + p.id"
              type="date"
              data-testid="person-hold-to"
              [value]="holdTos().get(p.id) ?? ''"
              (input)="setHoldDate(holdTos, p.id, inputValue($event))"
            />
            <button
              type="button"
              data-testid="person-hold-toggle"
              [attr.aria-label]="'Hold ' + p.name"
              [disabled]="holding() === p.id"
              (click)="hold(p)"
            >
              Hold
            </button>
            — flag <span data-testid="person-flag-shown">{{ p.flagShown ?? '' }}</span>
            <label [attr.for]="'person-flag-reason-' + p.id">Flag reason</label>
            <input
              [id]="'person-flag-reason-' + p.id"
              type="text"
              data-testid="person-flag-reason"
              [value]="flagReasons().get(p.id) ?? ''"
              (input)="setHoldDate(flagReasons, p.id, inputValue($event))"
            />
            <label [attr.for]="'person-flag-until-' + p.id">until</label>
            <input
              [id]="'person-flag-until-' + p.id"
              type="date"
              data-testid="person-flag-until"
              [value]="flagUntils().get(p.id) ?? ''"
              (input)="setHoldDate(flagUntils, p.id, inputValue($event))"
            />
            <button
              type="button"
              data-testid="person-flag"
              [attr.aria-label]="'Flag ' + p.name"
              [disabled]="flagging() === p.id"
              (click)="flag(p)"
            >
              Flag
            </button>
            — active <span data-testid="person-active">{{ activeIds().has(p.id) ? 'yes' : 'no' }}</span>
            — watched <span data-testid="person-watched">{{ watched().has(p.id) ? 'yes' : 'no' }}</span>
            <button
              type="button"
              data-testid="person-watch"
              [attr.aria-label]="(watched().has(p.id) ? 'Stop watching ' : 'Watch ') + p.name"
              [attr.aria-pressed]="watched().has(p.id)"
              [disabled]="watching() === p.id"
              (click)="watch(p)"
            >
              {{ watched().has(p.id) ? 'Unwatch' : 'Watch' }}
            </button>
            @if (shows('aliases')) {
            — aliases <span data-testid="person-aliases">{{ (p.aliases ?? []).join(', ') }}</span>
            }
            — approver <span data-testid="person-approver">{{ p.approver ?? '' }}</span>
            <label [attr.for]="'person-approver-input-' + p.id">Approver</label>
            <input
              [id]="'person-approver-input-' + p.id"
              data-testid="person-approver-input"
              [value]="approverInputs().get(p.id) ?? ''"
              (input)="setApproverInput(p.id, inputValue($event))"
            />
            <button
              type="button"
              data-testid="person-approver-save"
              [attr.aria-label]="'Set approver for ' + p.name"
              [disabled]="approverSaving() === p.id"
              (click)="setApprover(p)"
            >
              Set approver
            </button>
            <label [attr.for]="'person-alias-input-' + p.id">Add alias</label>
            <input
              [id]="'person-alias-input-' + p.id"
              data-testid="person-alias-input"
              [value]="aliasInputs().get(p.id) ?? ''"
              (input)="setAliasInput(p.id, inputValue($event))"
            />
            <button
              type="button"
              data-testid="person-alias-add"
              [attr.aria-label]="'Add alias for ' + p.name"
              [disabled]="aliasAdding() === p.id"
              (click)="addAlias(p)"
            >
              Add alias
            </button>
            <label [attr.for]="'person-merge-into-' + p.id">Merge into</label>
            <select
              [id]="'person-merge-into-' + p.id"
              data-testid="person-merge-into"
              [value]="mergeChoices().get(p.id) ?? ''"
              (change)="setMergeChoice(p.id, inputValue($event))"
            >
              <option value="" [selected]="(mergeChoices().get(p.id) ?? '') === ''">Choose…</option>
              @for (o of people(); track o.id) {
                <option [value]="'' + o.id" [selected]="mergeChoices().get(p.id) === '' + o.id">{{ o.name }}</option>
              }
            </select>
            <button
              type="button"
              data-testid="person-merge"
              [attr.aria-label]="'Merge ' + p.name"
              [disabled]="merging() !== null"
              (click)="merge(p)"
            >
              Merge
            </button>
            <button
              type="button"
              data-testid="person-merge-undo"
              [attr.aria-label]="'Undo the last merge into ' + p.name"
              [disabled]="merging() !== null"
              (click)="undoMerge(p)"
            >
              Undo merge
            </button>
            <label [attr.for]="'person-transfer-to-' + p.id">Transfer to sheet</label>
            <input
              [id]="'person-transfer-to-' + p.id"
              data-testid="person-transfer-to"
              [value]="transferInputs().get(p.id) ?? ''"
              (input)="setTransferInput(p.id, inputValue($event))"
            />
            <button
              type="button"
              data-testid="person-transfer"
              [attr.aria-label]="'Transfer ' + p.name"
              [disabled]="transferring() !== null"
              (click)="transfer(p)"
            >
              Transfer
            </button>
            <button
              type="button"
              data-testid="person-transfer-undo"
              [attr.aria-label]="'Undo the transfer of ' + p.name"
              [disabled]="transferring() !== null"
              (click)="undoTransfer(p)"
            >
              Undo transfer
            </button>
            @if (shows('patrons')) {
            — patrons <span data-testid="person-patrons">{{ patronNamesOf(p.id) }}</span>
            }
            @if (shows('backing')) {
            backing <span data-testid="person-backing">{{ money(backingOf(p.id)) }}</span>
            }
            @if (shows('excess')) {
            — excess over the cap <span data-testid="person-excess">{{ money(excessOf(p)) }}</span>
            }
            <label [attr.for]="'person-patron-select-' + p.id">Add patron</label>
            <select
              [id]="'person-patron-select-' + p.id"
              data-testid="person-patron-select"
              [value]="patronChoices().get(p.id) ?? ''"
              (change)="setPatronChoice(p.id, inputValue($event))"
            >
              <option value="" [selected]="(patronChoices().get(p.id) ?? '') === ''">Choose…</option>
              @for (o of patronOptionsOf(p.id); track o.id) {
                <option [value]="'' + o.id" [selected]="patronChoices().get(p.id) === '' + o.id">{{ o.name }}</option>
              }
            </select>
            <button
              type="button"
              data-testid="person-patron-add"
              [attr.aria-label]="'Add patron for ' + p.name"
              [disabled]="patronAdding() === p.id"
              (click)="addPatron(p)"
            >
              Add patron
            </button>
            @if (patronError()?.id === p.id) {
              <p role="alert" data-testid="person-patron-error">{{ patronError()?.message }}</p>
            }
            @if (rowError()?.id === p.id) {
              <p role="alert" data-testid="person-error">{{ rowError()?.message }}</p>
            }
            <app-person-plans
              [personId]="p.id"
              [personName]="p.name"
              [plans]="plansByPerson().get(p.id) ?? []"
              (added)="plansChanged($event)"
            />
            <app-claims
              [personId]="p.id"
              [personName]="p.name"
              [grades]="gradesOf(p)"
              [rates]="rates()"
              [periods]="periods()"
              [claims]="claimsByPerson().get(p.id) ?? []"
              [selected]="selectedClaims()"
              (selectedChange)="selectClaim($event.id, $event.selected)"
              [people]="people()"
              (saved)="claimSaved($event)"
              (reassigned)="claimReassigned($event)"
            />
          </li>
        }
      </ul>
    </section>
  `,
})
export class People {
  private readonly http = inject(HttpClient);
  private readonly document = inject(DOCUMENT);
  protected readonly session = inject(Session);

  private static readonly EXPORT_CELLS = [
    'person-name',
    'person-grade',
    'person-claimed',
    'person-due-total',
    'person-statement-count',
    'person-overdue-total',
    'person-hold',
    'person-retired',
    'person-aliases',
    'person-score',
  ] as const;

  /** Downloads the person's row, as the row shows it, as a cell,value CSV. */
  protected async exportRow(p: Person, event: Event): Promise<void> {
    const button = event.currentTarget as HTMLElement | null;
    // Wait for the sheet's reads, so the export carries the figures now in force.
    await this.session.settled();
    // ...and for the row to render them.
    await new Promise((resolve) => setTimeout(resolve));
    const rowEl =
      button?.closest('[data-testid^="person-row-"]') ??
      this.document.querySelector(`[data-testid="person-row-${p.id}"]`);
    if (!rowEl) return;
    const csvField = (v: string): string => (/[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v);
    const lines = ['cell,value'];
    for (const cell of People.EXPORT_CELLS) {
      const el = Array.from(rowEl.querySelectorAll(`[data-testid="${cell}"]`)).find(
        (e) => e.closest('[data-testid^="person-row-"]') === rowEl,
      );
      const value = (el?.textContent ?? '').replace(/\s+/g, ' ').trim();
      lines.push(cell + ',' + csvField(value));
    }
    const blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv' });
    const url = URL.createObjectURL(blob);
    const a = this.document.createElement('a');
    a.href = url;
    a.download = `person-${p.id}.csv`;
    this.document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }
  /** The sheet's grades, for every grade select. */
  protected get grades(): readonly string[] {
    return this.session.grades();
  }
  protected readonly people = signal<Person[]>([]);
  /** The people listed: retired people (anyone with a retirement date) only when "show retired" is on. */
  /** Whether the duplicate claims are shown. */
  protected readonly dupsShown = signal(false);
  /** Per person, date and amount with two or more claims (VOID and DELETED left out): "<name> <date> <amount> x<count>",
   *  people in list order, then by date, then by amount. */
  protected readonly duplicates = computed(() => {
    const byPerson = this.claimsByPerson();
    const lines: string[] = [];
    for (const p of this.sorted(this.people(), this.session.sortBy())) {
      const counts = new Map<string, { date: string; amount: string; count: number }>();
      for (const c of byPerson.get(p.id) ?? []) {
        if (c.status === 'VOID' || c.status === 'DELETED') continue;
        const key = `${c.date} ${c.amount}`;
        const e = counts.get(key);
        if (e) e.count++;
        else counts.set(key, { date: c.date, amount: c.amount, count: 1 });
      }
      [...counts.values()]
        .filter((e) => e.count >= 2)
        .sort((a, b) => a.date.localeCompare(b.date) || Number(a.amount) - Number(b.amount))
        .forEach((e) => lines.push(`${p.name} ${e.date} ${e.amount} x${e.count}`));
    }
    return lines;
  });
  /** The snapshot comparison: its from-date, to-date (blank: now) and its lines. */
  protected readonly snapshotFrom = signal('');
  protected readonly snapshotTo = signal('');
  protected readonly snapshotLines = signal<string[]>([]);
  /** The sheet comparison: the other sheet's id and its lines. */
  protected readonly compareOther = signal('');
  protected readonly compareLines = signal<string[]>([]);
  /**
   * Per grade of this sheet: "<grade> <this sheet's summary due-total> <the other sheet's>" (0.00 for a grade
   * the other sheet has no one on); no lines when the other sheet does not exist.
   */
  protected async compareSheets(): Promise<void> {
    const other = this.compareOther().trim();
    this.compareLines.set([]);
    if (other === '') return;
    try {
      const res = await firstValueFrom(
        this.http.get<{ exists: boolean; gradeDueTotals: Record<string, string> }>(
          `/api/sheets/${encodeURIComponent(other)}/grade-dues`,
        ),
      );
      if (!res.exists) return;
      this.compareLines.set(
        this.gradeSummary().map((g) => `${g.grade} ${g.dueTotal} ${res.gradeDueTotals?.[g.grade] ?? money(0)}`),
      );
    } catch {
      // no lines
    }
  }
  /** The due-total a person's latest snapshot taken when leaving the given day shows ('' when none). */
  private snapshotOn(p: Person, day: string): string {
    let found = '';
    for (const s of p.snapshots ?? []) if (s.startsWith(day + ' ')) found = s.slice(day.length + 1);
    return found;
  }
  /** Per person in list order, retired people included: "<name> <then> <now>", trimmed. */
  protected async compareSnapshots(): Promise<void> {
    const from = this.snapshotFrom().trim();
    const to = this.snapshotTo().trim();
    this.snapshotLines.set([]);
    // The snapshots are re-read from the store: another change may have written some since the list loaded.
    const sheet = this.session.sheet();
    if (sheet) {
      try {
        const list = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
        if (this.session.sheet() === sheet) this.people.set(list);
      } catch {
        // compare with the list as it is
      }
    }
    this.snapshotLines.set(
      this.visible(this.people()).map((p) => {
        const then = from === '' ? '' : this.snapshotOn(p, from);
        const now = to === '' ? dueText(this.dueOf(p)) : this.snapshotOn(p, to);
        return [p.name, then, now].join(' ').trimEnd();
      }),
    );
  }
  protected readonly listed = computed(() =>
    this.visible(this.session.showRetired() ? this.people() : this.people().filter((p) => p.retiredFrom === null)),
  );
  /** The given people the user may see (a restricted user: only theirs), in list order. */
  private visible(people: Person[]): Person[] {
    let shown = people;
    const visible = this.restrictedTo();
    const own = this.addedHere();
    if (visible !== null) shown = shown.filter((p) => visible.has(p.id) || own.has(p.id));
    return this.sorted(shown, this.session.sortBy());
  }
  protected readonly sortKeys = SORT_KEYS;
  /** The people-list columns each user may switch off on their own screen. */
  protected readonly columns = PERSON_COLUMNS;
  /** Whether this screen shows the given people-list column. */
  protected shows(column: string): boolean {
    return !this.session.hiddenColumns().has(column);
  }
  /** Switch a people-list column on or off for this screen only. */
  protected showColumn(column: string, on: boolean): void {
    this.session.hiddenColumns.update((hidden) => {
      const next = new Set(hidden);
      if (on) next.delete(column);
      else next.add(column);
      return next;
    });
  }
  /** The retire-from date typed on each row (blank: the sheet's today). */
  protected readonly retireDates = signal<Map<number, string>>(new Map());
  /** The person being moved up or down the list. */
  protected readonly moving = signal<number | null>(null);
  /** The person being retired. */
  protected readonly retiring = signal<number | null>(null);
  /** The grade chosen in each row's inline grade select (unset: the grade shown). */
  protected readonly inlineGrades = signal<Map<number, string>>(new Map());
  /** The person whose inline grade is being saved. */
  protected readonly inlineGrading = signal<number | null>(null);
  /** The person a hold is being added for. */
  protected readonly holding = signal<number | null>(null);
  /** The hold from-date typed on each row (blank: the sheet's today). */
  protected readonly holdFroms = signal<Map<number, string>>(new Map());
  /** The hold to-date typed on each row (blank: open-ended). */
  protected readonly holdTos = signal<Map<number, string>>(new Map());
  /** The person a flag is being set for. */
  protected readonly flagging = signal<number | null>(null);
  /** The flag reason typed on each row. */
  protected readonly flagReasons = signal<Map<number, string>>(new Map());
  /** The flag until-date typed on each row. */
  protected readonly flagUntils = signal<Map<number, string>>(new Map());
  /** The statement as-of date typed on each row (blank: the statement is taken now). */
  protected readonly statementAsOfs = signal<Map<number, string>>(new Map());
  /** The ids of the people the signed-in user watches. */
  protected readonly watched = signal<Set<number>>(new Set());
  /** The person whose watch is being toggled. */
  protected readonly watching = signal<number | null>(null);
  /** The people by id. */
  private readonly peopleById = computed(() => new Map(this.people().map((p) => [p.id, p])));
  /** The person (by id; blank: none chosen) each row's person is to be merged into. */
  protected readonly mergeChoices = signal<Map<number, string>>(new Map());
  /** The sheet id typed on each row to transfer its person to. */
  protected readonly transferInputs = signal<Map<number, string>>(new Map());
  /** The person being transferred. */
  protected readonly transferring = signal<number | null>(null);
  /** The person being merged. */
  protected readonly merging = signal<number | null>(null);
  /** The approver typed on each row. */
  protected readonly approverInputs = signal<Map<number, string>>(new Map());
  /** The person an approver is being set for. */
  protected readonly approverSaving = signal<number | null>(null);
  /** The alias typed on each row. */
  protected readonly aliasInputs = signal<Map<number, string>>(new Map());
  /** The person an alias is being added for. */
  protected readonly aliasAdding = signal<number | null>(null);
  /** The sheet's patron links, in the order they were added. */
  protected readonly patrons = signal<Patron[]>([]);
  /** The patron chosen on each row, by id (blank: none chosen). */
  protected readonly patronChoices = signal<Map<number, string>>(new Map());
  /** The person a patron is being added for. */
  protected readonly patronAdding = signal<number | null>(null);
  /** The refusal of the last patron added on a row, shown on that row. */
  protected readonly patronError = signal<{ id: number; message: string } | null>(null);
  /** Each person's patron ids. */
  private readonly patronIdsByPerson = computed(() => {
    const by = new Map<number, number[]>();
    for (const l of this.patrons()) by.set(l.personId, [...(by.get(l.personId) ?? []), l.patronId]);
    return by;
  });
  /** The sheet's claims, newest first. */
  protected readonly claims = signal<Claim[]>([]);
  /** Tags once carried by claims that have since left the sheet. */
  protected readonly tagsLeft = signal<string[]>([]);
  /**
   * A person's timeline: one line per dated thing about them, by date, and on a date their grade
   * changes, then claims, then holds, then retirements, then unretirements (alike lines by text).
   */
  protected timelineOf(p: Person): string[] {
    const items: { date: string; rank: number; text: string }[] = [];
    for (const g of p.grades ?? []) if (g.from) items.push({ date: g.from, rank: 0, text: `grade ${g.grade}` });
    for (const c of this.claimsByPerson().get(p.id) ?? []) items.push({ date: c.date, rank: 1, text: `claim ${c.amount} ${c.status}` });
    for (const h of p.holds ?? []) items.push({ date: h.from, rank: 2, text: h.to ? `hold to ${h.to}` : 'hold' });
    for (const r of p.retirements ?? []) {
      items.push({ date: r.from, rank: 3, text: 'retired' });
      items.push({ date: r.to, rank: 4, text: 'unretired' });
    }
    if (p.retiredFrom) items.push({ date: p.retiredFrom, rank: 3, text: 'retired' });
    items.sort((a, b) => (a.date < b.date ? -1 : a.date > b.date ? 1 : a.rank - b.rank || (a.text < b.text ? -1 : a.text > b.text ? 1 : 0)));
    return items.map((i) => `${i.date} ${i.text}`);
  }
  protected readonly claimsByPerson = computed(() => {
    const by = new Map<number, Claim[]>();
    for (const c of this.claims()) by.set(c.personId, [...(by.get(c.personId) ?? []), c]);
    return by;
  });
  /**
   * Each person's claimed cents: only OPEN, PENDING and SETTLED claims count (a held one still counts),
   * leaving out corrections (claims that correct another).
   */
  private readonly claimedCents = computed(() => {
    const people = this.peopleById();
    const by = new Map<number, number>();
    for (const c of this.claims()) if (c.corrects == null && countsClaimed(c, people.get(c.personId), this.session.today())) by.set(c.personId, (by.get(c.personId) ?? 0) + cents(c.amount));
    return by;
  });
  /**
   * The ids of the active people: those with an OPEN or PENDING claim that counts, dated within the
   * 30 days up to and including the sheet's today.
   */
  protected readonly activeIds = computed(() => {
    const today = this.session.today();
    const ids = new Set<number>();
    if (today === null) return ids;
    const from = addDays(today, -29);
    const people = this.peopleById();
    for (const c of this.claims()) {
      if (!isOpen(c) || c.date < from || c.date > today) continue;
      if (countsLive(c, people.get(c.personId), today)) ids.add(c.personId);
    }
    return ids;
  });
  protected readonly claimedTotal = computed(() =>
    money(this.people().reduce((sum, p) => sum + (this.claimedCents().get(p.id) ?? 0), 0)),
  );
  /** The sheet's rates, per grade and from-date; a grade missing here has no rate. */
  protected readonly rates = signal<Rate[]>([]);
  /** Everyone's due-total added up, skipping those with n/a; trimmed of the highest and lowest when three or more. */
  protected readonly dueTotal = computed(() =>
    money(trimmedSum(this.people().map((p) => this.dueOf(p)).filter((d): d is number => d !== null && d !== undefined))),
  );
  /**
   * Each person's overdue claims that count (OPEN or PENDING, person not retired, due-by before the sheet's today):
   * how many, and the sum of their figures (a claim with no figure adds nothing).
   */
  private readonly overdueByPerson = computed(() => {
    const people = new Map(this.people().map((p) => [p.id, p]));
    const terms = this.session.terms();
    const today = this.session.today();
    const by = new Map<number, { count: number; cents: number }>();
    for (const c of this.claims()) {
      const p = people.get(c.personId);
      if (p === undefined || !countsLive(c, p, this.session.today()) || !isOverdue(c, terms, today, graceOf(c, this.session.late(), this.gradeOn(p, c.date)))) continue;
      const o = by.get(p.id) ?? { count: 0, cents: 0 };
      const d = claimDueCents(c, rateAt(this.rates(), this.gradeOn(p, c.date), c.date, c.id), this.session.floorOn(), this.session.late(), this.claims(), this.gradeOn(p, c.date));
      by.set(p.id, { count: o.count + 1, cents: o.cents + (d ?? 0) });
    }
    return by;
  });
  /**
   * Each person's due (cents) of their OPEN and PENDING claims that count, split by the claim's age on the
   * sheet's today (days from its date): 0 to 30 (also a claim dated after today), 31 to 60, and 61 or more.
   */
  private readonly agedByPerson = computed(() => {
    const people = new Map(this.people().map((p) => [p.id, p]));
    const today = this.session.today();
    const by = new Map<number, Aged>();
    for (const c of this.claims()) {
      const p = people.get(c.personId);
      if (p === undefined || !isOpen(c) || !countsLive(c, p, today)) continue;
      const d = claimDueCents(c, rateAt(this.rates(), this.gradeOn(p, c.date), c.date, c.id), this.session.floorOn(), this.session.late(), this.claims(), this.gradeOn(p, c.date)) ?? 0;
      const a = by.get(p.id) ?? { d30: 0, d60: 0, older: 0 };
      if (today === null || c.date >= addDays(today, -30)) a.d30 += d;
      else if (c.date >= addDays(today, -60)) a.d60 += d;
      else a.older += d;
      by.set(p.id, a);
    }
    return by;
  });
  /** The sheet's due by age: the people's age buckets added up (not trimmed). */
  protected readonly agedTotal = computed(() => {
    const t: Aged = { d30: 0, d60: 0, older: 0 };
    for (const a of this.agedByPerson().values()) {
      t.d30 += a.d30;
      t.d60 += a.d60;
      t.older += a.older;
    }
    return t;
  });
  protected readonly overdueCount = computed(() =>
    this.people().reduce((sum, p) => sum + this.overdueOf(p.id).count, 0),
  );
  protected readonly overdueTotal = computed(() =>
    money(trimmedSum(this.people().map((p) => this.overdueOf(p.id).cents))),
  );
  /** The person with the signed-in user's name (by name or alias, as names are compared: trimmed, ignoring case); null when none. */
  private readonly me = computed(() => {
    const user = this.session.user();
    if (user === null) return null;
    const key = nameKey(user);
    return this.people().find((p) => nameKey(p.name) === key || (p.aliases ?? []).some((a) => nameKey(a) === key)) ?? null;
  });
  /** The signed-in user's own due-total (as their row shows it); blank when no person has their name. */
  protected readonly myDueTotal = computed(() => {
    const p = this.me();
    return p === null ? '' : dueText(this.dueOf(p));
  });
  /** The signed-in user's own overdue-total (as their row shows it); blank when no person has their name. */
  protected readonly myOverdueTotal = computed(() => {
    const p = this.me();
    return p === null ? '' : money(this.overdueOf(p.id).cents);
  });
  /** Whether the signed-in user holds the restricted role on the sheet. */
  private readonly restricted = signal(false);
  /** The people added on this screen since the sheet was last read: listed here until the next read. */
  private readonly addedHere = signal<ReadonlySet<number>>(new Set());
  /** The sheet's crews (lead and members by person id), as read with the people list. */
  private readonly crewLinks = signal<{ leadId: number; memberIds: number[] }[]>([]);
  /**
   * For a restricted user, the ids of the only people their list shows: the person with their name and
   * everyone in the crews that person leads or belongs to; null when the user is not restricted.
   */
  private readonly restrictedTo = computed<Set<number> | null>(() => {
    if (!this.restricted()) return null;
    const ids = new Set<number>();
    const p = this.me();
    if (p === null) return ids;
    ids.add(p.id);
    for (const c of this.crewLinks()) {
      if (c.leadId !== p.id && !c.memberIds.includes(p.id)) continue;
      ids.add(c.leadId);
      for (const m of c.memberIds) ids.add(m);
    }
    return ids;
  });
  /** Each crew's lead and due-total, as the crews show them. */
  protected readonly crewTotals = signal<CrewTotal[]>([]);
  /** The due-totals of the crews the signed-in user's person leads, added up; blank when they lead none. */
  protected readonly myCrewDueTotal = computed(() => {
    const p = this.me();
    if (p === null) return '';
    const led = this.crewTotals().filter((t) => t.leadId === p.id);
    return led.length === 0 ? '' : money(led.reduce((sum, t) => sum + t.cents, 0));
  });
  /** The due-totals of the people the signed-in user watches, added up (n/a adds nothing); 0.00 when watching no one. */
  protected readonly watchedDueTotal = computed(() => {
    const watched = this.watched();
    return money(this.people().filter((p) => watched.has(p.id)).reduce((sum, p) => sum + (this.dueOf(p) ?? 0), 0));
  });
  /** How many of the sheet's REVIEW claims have their review assigned to the signed-in user. */
  protected readonly myReviewsCount = computed(() => {
    const user = this.session.user();
    return this.claims().filter((c) => c.status === 'REVIEW' && user !== null && c.reviewAssigned === user).length;
  });
  protected readonly money = money;
  /** The descendants' figures added up (the sheet itself not included), as the server reports them. */
  protected readonly descendants = signal<Consolidated>({
    peopleCount: 0,
    dueTotal: '0.00',
    overdueTotal: '0.00',
    selfPeopleCount: 0,
    selfDueTotal: '0.00',
    selfOverdueTotal: '0.00',
    gradeDueTotals: {},
    statusCounts: {},
    selfGradeDueTotals: {},
    selfStatusCounts: {},
  });
  /** Whether an as-of date is set: the consolidated figures then use this sheet's figures as of that date from the server. */
  private readonly asOfSet = computed(() => this.session.asOf() !== null);
  /**
   * Every person of the tree (this sheet and its descendants): names (name and aliases), due-total in
   * cents (null: n/a) and overdue-total in cents. This sheet's people are as shown now (as of the as-of
   * date from the server while one is set).
   */
  private readonly treeMembers = computed(() => {
    const d = this.descendants();
    const own = this.asOfSet()
      ? (d.selfMembers ?? []).map(memberCents)
      : this.people().map((p) => ({
          names: [p.name, ...(p.aliases ?? [])],
          due: this.dueOf(p) ?? null,
          overdue: this.overdueOf(p.id).cents,
          settled: this.splitOf(p).settled,
          open: this.splitOf(p).open,
          cut: this.cutTotalOf(p.id),
        }));
    return [...own, ...(d.members ?? []).map(memberCents)];
  });
  /** People of the tree, each counted once: people whose names or aliases match (as names are compared) are one. */
  protected readonly consolidatedPeople = computed(() => countDistinct(this.treeMembers().map((m) => m.names)));
  /** The due-totals of everyone in the tree (n/a skipped), trimmed once of the highest and lowest when three or more. */
  protected readonly consolidatedDueTotal = computed(() =>
    money(trimmedSum(this.treeMembers().map((m) => m.due).filter((v): v is number => v !== null))),
  );
  /** The overdue-totals of everyone in the tree, trimmed once of the highest and lowest when three or more. */
  protected readonly consolidatedOverdueTotal = computed(() =>
    money(trimmedSum(this.treeMembers().map((m) => m.overdue))),
  );
  /** The settled-totals of everyone in the tree, trimmed once of the highest and lowest when three or more. */
  protected readonly consolidatedSettledTotal = computed(() =>
    money(trimmedSum(this.treeMembers().map((m) => m.settled))),
  );
  /** The open-totals of everyone in the tree, trimmed once of the highest and lowest when three or more. */
  protected readonly consolidatedOpenTotal = computed(() =>
    money(trimmedSum(this.treeMembers().map((m) => m.open))),
  );
  /** The cut totals of everyone in the tree, trimmed once of the highest and lowest when three or more. */
  protected readonly consolidatedCutTotal = computed(() =>
    money(trimmedSum(this.treeMembers().map((m) => m.cut))),
  );
  /** Per grade: this sheet's due-total on it as the summary shows it, plus each descendant's. */
  protected readonly consolidatedGrades = computed(() => {
    const d = this.descendants();
    const own = new Map(this.gradeSummary().map((g) => [g.grade, g.dueTotal]));
    return this.session.grades().map((grade) => ({
      grade,
      dueTotal: money(
        cents(this.asOfSet() ? (d.selfGradeDueTotals?.[grade] ?? '0.00') : (own.get(grade) ?? '0.00')) +
          cents(d.gradeDueTotals?.[grade] ?? '0.00'),
      ),
    }));
  });
  /** How many claims on this sheet and its descendants have a status (the steward's dashboard). */
  protected treeStatusCount(status: string): number {
    const d = this.descendants();
    return (this.asOfSet() ? (d.selfStatusCounts?.[status] ?? 0) : this.statusCount(status)) + (d.statusCounts?.[status] ?? 0);
  }
  /** How many overdue claims count on this sheet and its descendants (the steward's dashboard). */
  protected readonly treeOverdueCount = computed(() => {
    const d = this.descendants();
    return (this.asOfSet() ? (d.selfOverdueCount ?? 0) : this.overdueCount()) + (d.overdueCount ?? 0);
  });
  /** Per status: how many claims on this sheet and its descendants have it. */
  protected readonly consolidatedStatuses = computed(() => {
    const d = this.descendants();
    return SUMMARY_STATUSES.map((status) => ({
      status,
      count:
        (this.asOfSet() ? (d.selfStatusCounts?.[status] ?? 0) : this.statusCount(status)) +
        (d.statusCounts?.[status] ?? 0),
    }));
  });
  /** The sheet's periods, earliest first. */
  protected readonly periods = signal<Period[]>([]);
  /**
   * Each person's live due-total per period (cents), by person id then period name: the figures (as
   * shown now) of their claims dated in it that counted by their status at the period's end (each already rounded; a claim with no figure adds nothing).
   */
  private readonly livePeriodCents = computed(() => {
    const by = new Map<number, Map<string, number>>();
    for (const p of this.people()) {
      const grades = this.gradesOf(p);
      const sums = new Map<string, number>();
      for (const period of this.periods()) {
        let sum = 0;
        for (const c of this.claimsByPerson().get(p.id) ?? []) {
          if (dueBy(c, this.session.terms()) < period.from || dueBy(c, this.session.terms()) > period.to || !countsAtEnd(c, p, this.session.today(), period.to)) continue;
          sum += claimDueCents(c, rateAt(this.rates(), gradeAt(grades, c.date) ?? '', c.date, c.id), this.session.floorOn(), this.session.late(), this.claims(), gradeAt(grades, c.date)) ?? 0;
        }
        sums.set(period.name, sum);
      }
      by.set(p.id, sums);
    }
    return by;
  });
  /**
   * Each person's due-total per period (cents), by person id then period name: live for an open period;
   * for a closed or soft-closed one the figure fixed when it was closed (0 for a person added since).
   */
  private readonly personPeriodCents = computed(() => {
    const live = this.livePeriodCents();
    const by = new Map<number, Map<string, number>>();
    for (const p of this.people()) {
      const sums = new Map<string, number>();
      for (const period of this.periods()) {
        const fixed = period.personTotals?.[String(p.id)];
        sums.set(period.name, period.closed || period.soft ? (fixed === undefined ? 0 : cents(fixed)) : (live.get(p.id)?.get(period.name) ?? 0));
      }
      by.set(p.id, sums);
    }
    return by;
  });
  /**
   * Each person's carried figure per period (cents), by person id then period name: the figures (as shown
   * now) of their claims that count which belong to a period ending before this one starts and were still
   * OPEN or PENDING at the end of this one, by the status log. For a closed or soft-closed period, the
   * figure fixed when it was closed (0 for a person added since).
   */
  private readonly carriedCents = computed(() => {
    const terms = this.session.terms();
    const today = this.session.today();
    const periods = this.periods();
    const by = new Map<number, Map<string, number>>();
    for (const p of this.people()) {
      const grades = this.gradesOf(p);
      const sums = new Map<string, number>();
      for (const period of periods) {
        if (period.closed || period.soft) {
          const fixed = period.personCarried?.[String(p.id)];
          if (fixed !== undefined) {
            sums.set(period.name, cents(fixed));
            continue;
          }
          if (period.personTotals?.[String(p.id)] === undefined) {
            sums.set(period.name, 0);
            continue;
          }
        }
        const earlier = periods.filter((q) => q.to < period.from);
        const opening = period.personOpening?.[String(p.id)];
        let sum = opening === undefined ? 0 : cents(opening);
        for (const c of this.claimsByPerson().get(p.id) ?? []) {
          const due = dueBy(c, terms);
          if (!earlier.some((q) => due >= q.from && due <= q.to)) continue;
          const status = statusAt(c, period.to);
          if ((status !== 'OPEN' && status !== 'PENDING') || !countsAtEnd(c, p, today, period.to)) continue;
          sum += claimDueCents(c, rateAt(this.rates(), gradeAt(grades, c.date) ?? '', c.date, c.id), this.session.floorOn(), this.session.late(), this.claims(), gradeAt(grades, c.date)) ?? 0;
        }
        sums.set(period.name, sum);
      }
      by.set(p.id, sums);
    }
    return by;
  });
  /** A person's carried figure for a period (two decimals). */
  protected carriedFigure(personId: number, period: string): string {
    return money(this.carriedCents().get(personId)?.get(period) ?? 0);
  }
  /** A person's due-total for a period (two decimals). */
  protected periodFigure(personId: number, period: string): string {
    return money(this.personPeriodCents().get(personId)?.get(period) ?? 0);
  }
  /** Each period's due-total: the sum of the people's figures for it. */
  protected readonly periodDueTotals = computed(() => {
    const figures = this.personPeriodCents();
    const totals = new Map<string, string>();
    for (const period of this.periods()) {
      let sum = 0;
      for (const p of this.people()) sum += figures.get(p.id)?.get(period.name) ?? 0;
      totals.set(period.name, money(sum));
    }
    return totals;
  });
  /** Each period's claim count: the sheet's claims whose due-by falls inside it, VOID and DELETED ones left out. */
  protected readonly periodClaimCounts = computed(() => {
    const terms = this.session.terms();
    const counted = this.claims().filter((c) => c.status !== 'VOID' && c.status !== 'DELETED');
    const result = new Map<string, number>();
    for (const period of this.periods()) {
      result.set(period.name, counted.filter((c) => {
        const due = dueBy(c, terms);
        return due >= period.from && due <= period.to;
      }).length);
    }
    return result;
  });
  protected readonly dueText = dueText;
  /** Per grade: the people on it today (retired people excluded), their due-totals added up (n/a adds nothing), and how many are active. */
  protected readonly gradeSummary = computed<GradeSummary[]>(() => {
    const active = this.people().filter((p) => p.retiredFrom === null);
    return this.session.grades().map((grade) => {
      const on = active.filter((p) => this.gradeToday(p) === grade);
      return {
        grade,
        count: on.length,
        dueTotal: money(on.reduce((sum, p) => sum + (this.dueOf(p) ?? 0), 0)),
        active: on.filter((p) => this.activeIds().has(p.id)).length,
      };
    });
  });
  /**
   * Per period: its due-total, as the periods list shows it, and its change from the period before it by start
   * date (this one's due-total minus that one's; empty for the earliest).
   */
  protected readonly periodSummary = computed<PeriodSummary[]>(() => {
    const totals = this.periodDueTotals();
    const totalOf = (name: string) => totals.get(name) ?? money(0);
    const byStart = [...this.periods()].sort((a, b) => a.from.localeCompare(b.from) || a.name.localeCompare(b.name));
    const change = new Map<string, string>();
    byStart.forEach((p, i) => {
      change.set(p.name, i === 0 ? '' : money(cents(totalOf(p.name)) - cents(totalOf(byStart[i - 1].name))));
    });
    return this.periods().map((p) => ({ name: p.name, dueTotal: totalOf(p.name), change: change.get(p.name) ?? '' }));
  });
  /**
   * The classic summary per period: its due-total counting each claim (by its due date in the period) by
   * its status now (OPEN, PENDING or SETTLED, as the live totals count it); for a closed or soft-closed
   * period the figures fixed when it was closed.
   */
  protected readonly classicPeriodSummary = computed<{ name: string; dueTotal: string }[]>(() => {
    const today = this.session.today();
    const terms = this.session.terms();
    return this.periods().map((period) => {
      let sum = 0;
      for (const p of this.people()) {
        if (period.closed || period.soft) {
          const fixed = period.personTotals?.[String(p.id)];
          sum += fixed === undefined ? 0 : cents(fixed);
          continue;
        }
        const grades = this.gradesOf(p);
        for (const c of this.claimsByPerson().get(p.id) ?? []) {
          const due = dueBy(c, terms);
          if (due < period.from || due > period.to || !countsLive(c, p, today)) continue;
          sum += claimDueCents(c, rateAt(this.rates(), gradeAt(grades, c.date) ?? '', c.date, c.id), this.session.floorOn(), this.session.late(), this.claims(), gradeAt(grades, c.date)) ?? 0;
        }
      }
      return { name: period.name, dueTotal: money(sum) };
    });
  });
  /** The classic sheet due-total: everyone's due-total added up, skipping n/a, with no trimming. */
  protected readonly classicDueTotal = computed(() =>
    money(this.people().reduce((sum, p) => sum + (this.dueOf(p) ?? 0), 0)),
  );
  /** Per status: how many of the sheet's claims have it. */
  /** Whether the signed-in user is a steward on the sheet (by their role, or a delegation in force), as of the as-of date when set. */
  protected readonly steward = signal(false);
  /** How many of the sheet's claims have a status. */
  protected statusCount(status: string): number {
    return this.statusSummary().find((s) => s.status === status)?.count ?? 0;
  }
  protected readonly statusSummary = computed<StatusSummary[]>(() => {
    const claims = this.claims();
    return SUMMARY_STATUSES.map((status) => ({ status, count: claims.filter((c) => c.status === status).length }));
  });
  /** How many of the sheet's REVIEW claims are review-late (review day plus the review SLA before the sheet's today). */
  protected readonly reviewLateCount = computed(() => {
    const sla = this.session.reviewSla();
    const today = this.session.today();
    return this.claims().filter((c) => isReviewLate(c, sla, today)).length;
  });
  /** How many of the sheet's PENDING claims are pending-late (pending day plus the pending SLA before the sheet's today). */
  protected readonly pendingLateCount = computed(() => {
    const sla = this.session.pendingSla();
    const today = this.session.today();
    return this.claims().filter((c) => isPendingLate(c, sla, today)).length;
  });
  protected readonly voidReasons = inject(VoidReasons);
  /** Per void reason on the list: how many of the sheet's VOID claims were voided with it. */
  protected readonly voidSummary = computed<VoidReasonSummary[]>(() => {
    const claims = this.claims();
    return this.voidReasons.reasons().map((reason) => ({
      reason,
      count: claims.filter((c) => c.status === 'VOID' && c.voidReason === reason).length,
    }));
  });
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  /** The date the form's grade applies from (blank: the sheet's today). */
  protected readonly gradeFrom = signal('');
  /** The form's own terms in days (blank: none). */
  protected readonly terms = signal('');
  /** The date the form's terms apply from (blank: from the beginning of time). */
  protected readonly termsFrom = signal('');
  /** The form's contact (blank: none). */
  protected readonly contact = signal('');
  /** The form's tags (comma separated; blank: none). */
  protected readonly tags = signal('');
  protected readonly editingId = signal<number | null>(null);
  /** The version of the person the editor loaded. */
  private readonly editingVersion = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  /** The refusal of the last action on a person's row, shown on that row. */
  protected readonly rowError = signal<{ id: number; message: string } | null>(null);
  /** The person whose statement is being taken. */
  protected readonly stating = signal<number | null>(null);
  private fetches = 0;
  /** The claims ticked for a bulk action. */
  protected readonly selectedClaims = signal<ReadonlySet<number>>(new Set());
  /** What the last bulk open reported; cleared while the next one runs. */
  protected readonly bulkOpenResult = signal<{ opened: number; refused: number } | null>(null);
  protected readonly bulkOpenError = signal<string | null>(null);
  protected readonly bulkOpening = signal(false);
  /** What the last bulk settle reported; cleared while the next one runs. */
  protected readonly bulkSettleResult = signal<{ settled: number; refused: number } | null>(null);
  protected readonly bulkSettleError = signal<string | null>(null);
  protected readonly bulkSettling = signal(false);
  /** What the last bulk void reported; cleared while the next one runs. */
  protected readonly bulkVoidResult = signal<{ voided: number; refused: number } | null>(null);
  protected readonly bulkVoidError = signal<string | null>(null);
  protected readonly bulkVoiding = signal(false);
  /** The void reason chosen for the selected claims (blank: none). */
  protected readonly bulkVoidReason = signal('');
  /** The number of the sheet's last settle batch; null when there has been none. */
  protected readonly lastBatch = signal<number | null>(null);
  /** The person (by id; blank: none chosen) to move the selected claims to. */
  protected readonly bulkReassignTo = signal('');
  /** What the last bulk move reported; cleared while the next one runs. */
  protected readonly bulkReassignResult = signal<{ reassigned: number; refused: number } | null>(null);
  protected readonly bulkReassignError = signal<string | null>(null);
  protected readonly bulkReassigning = signal(false);
  /** The new date (yyyy-mm-dd) to give the selected claims. */
  protected readonly bulkRedateDate = signal('');
  /** What the last bulk re-date reported; cleared while the next one runs. */
  protected readonly bulkRedateResult = signal<{ redated: number; refused: number } | null>(null);
  protected readonly bulkRedateError = signal<string | null>(null);
  protected readonly bulkRedating = signal(false);
  /** The people ticked for a bulk action. */
  protected readonly selectedPeople = signal<ReadonlySet<number>>(new Set());
  /** The grade, and its from-date (blank: the sheet's today), to give the selected people. */
  protected readonly bulkGradeValue = signal<string>('A');
  protected readonly bulkGradeFrom = signal('');
  /** What the last bulk grade reported; cleared while the next one runs. */
  protected readonly bulkGradeResult = signal<{ graded: number } | null>(null);
  protected readonly bulkGradeError = signal<string | null>(null);
  protected readonly bulkGrading = signal(false);
  /** The date (blank: the sheet's today) to retire the selected people from. */
  protected readonly bulkRetireFrom = signal('');
  /** What the last bulk retire reported; cleared while the next one runs. */
  protected readonly bulkRetireResult = signal<{ retired: number } | null>(null);
  protected readonly bulkRetireError = signal<string | null>(null);
  protected readonly bulkRetiring = signal(false);
  /** The from-date (blank: the sheet's today) and to-date (blank: open-ended) to hold the selected people. */
  protected readonly bulkHoldFrom = signal('');
  protected readonly bulkHoldTo = signal('');
  /** What the last bulk hold reported; cleared while the next one runs. */
  protected readonly bulkHoldResult = signal<{ held: number } | null>(null);
  protected readonly bulkHoldError = signal<string | null>(null);
  protected readonly bulkHolding = signal(false);
  protected readonly quickName = signal('');
  protected readonly quickAmount = signal('');
  protected readonly quickError = signal<string | null>(null);
  protected readonly quickBusy = signal(false);
  protected readonly importText = signal('');
  /** What the last import added and updated; cleared while the next one runs. */
  protected readonly importAdded = signal<{ added: number; updated: number } | null>(null);
  protected readonly importError = signal<string | null>(null);
  protected readonly importing = signal(false);
  protected readonly pasteText = signal('');
  /** How many lines the last paste put through; cleared while the next one runs. */
  protected readonly pasteAdded = signal<{ added: number } | null>(null);
  protected readonly pasteError = signal<string | null>(null);
  protected readonly pasting = signal(false);
  protected readonly openingText = signal('');
  /** How many lines the last opening-balance paste put through; cleared while the next one runs. */
  protected readonly openingDone = signal<number | null>(null);
  protected readonly openingError = signal<string | null>(null);
  protected readonly openingBusy = signal(false);
  /** The sheet's plans in the order added. */
  protected readonly plans = signal<Plan[]>([]);
  /** Each person's plans, in the order added. */
  protected readonly plansByPerson = computed(() => {
    const m = new Map<number, Plan[]>();
    for (const pl of this.plans()) m.set(pl.personId, [...(m.get(pl.personId) ?? []), pl]);
    return m;
  });
  /** How many claims the last plan generate made; cleared while the next one runs. */
  protected readonly plansGenerated = signal<number | null>(null);
  protected readonly plansGenerateError = signal<string | null>(null);
  protected readonly generatingPlans = signal(false);

  constructor() {
    // A change of the parent sheet changes which ancestors' rates apply: re-read the rates then.
    effect(() => {
      this.session.parent();
      const sheet = untracked(() => this.session.sheet());
      if (!sheet) return;
      firstValueFrom(this.http.get<Rate[]>(`/api/sheets/${encodeURIComponent(sheet)}/rates`))
        .then((rates) => {
          if (this.session.sheet() === sheet) this.rates.set(rates);
        })
        .catch(() => {
          // the rates stay as they are; the next load re-reads them
        });
    });
    // Re-read the people whenever a sheet is (re-)loaded.
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.people.set([]);
        this.addedHere.set(new Set());
        this.claims.set([]);
        this.tagsLeft.set([]);
        this.rates.set([]);
        this.periods.set([]);
        this.patrons.set([]);
        this.watched.set(new Set());
        this.patronChoices.set(new Map());
        this.aliasInputs.set(new Map());
        this.approverInputs.set(new Map());
        this.mergeChoices.set(new Map());
        this.transferInputs.set(new Map());
        this.patronError.set(null);
        this.rowError.set(null);
        this.quickError.set(null);
        this.pasteAdded.set(null);
        this.pasteError.set(null);
        this.openingDone.set(null);
        this.openingError.set(null);
        this.plans.set([]);
        this.plansGenerated.set(null);
        this.plansGenerateError.set(null);
        this.importAdded.set(null);
        this.importError.set(null);
        this.retireDates.set(new Map());
        this.inlineGrades.set(new Map());
        this.holdFroms.set(new Map());
        this.holdTos.set(new Map());
        this.flagReasons.set(new Map());
        this.flagUntils.set(new Map());
        this.statementAsOfs.set(new Map());
        this.selectedClaims.set(new Set());
        this.bulkOpenResult.set(null);
        this.bulkOpenError.set(null);
        this.bulkSettleResult.set(null);
        this.bulkSettleError.set(null);
        this.lastBatch.set(null);
        this.bulkVoidResult.set(null);
        this.bulkVoidError.set(null);
        this.bulkVoidReason.set('');
        this.bulkReassignTo.set('');
        this.bulkReassignResult.set(null);
        this.bulkReassignError.set(null);
        this.bulkRedateDate.set('');
        this.bulkRedateResult.set(null);
        this.bulkRedateError.set(null);
        this.selectedPeople.set(new Set());
        this.bulkGradeResult.set(null);
        this.bulkGradeError.set(null);
        this.bulkRetireResult.set(null);
        this.bulkRetireError.set(null);
        this.bulkHoldResult.set(null);
        this.bulkHoldError.set(null);
        this.reset();
        if (sheet !== null) void this.session.track(this.fetch(sheet));
      });
    });
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected checkedValue(e: Event): boolean {
    return (e.target as HTMLInputElement).checked;
  }

  protected setRetireDate(id: number, value: string): void {
    this.retireDates.update((m) => new Map(m).set(id, value));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  protected setInlineGrade(id: number, value: string): void {
    this.inlineGrades.update((m) => new Map(m).set(id, value));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Save the row's chosen grade from the sheet's today, as the person form would. */
  protected async inlineGrade(p: Person): Promise<void> {
    if (this.inlineGrading() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.inlineGrading.set(p.id);
    try {
      const grade = this.inlineGrades().get(p.id) ?? this.gradeToday(p);
      await firstValueFrom(
        this.http.post<Person>(`${this.url(sheet)}/${p.id}/grade`, { by, grade, version: p.version }),
      );
      const list = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
      if (this.session.sheet() === sheet) {
        this.people.set(list);
        this.inlineGrades.update((m) => {
          const next = new Map(m);
          next.delete(p.id);
          return next;
        });
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The grade could not be saved.',
      });
    } finally {
      this.inlineGrading.set(null);
    }
  }

  /** Retire the person from the typed date (the sheet's today when blank). */
  protected async retire(p: Person): Promise<void> {
    if (this.retiring() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.retiring.set(p.id);
    try {
      const from = (this.retireDates().get(p.id) ?? '').trim();
      const saved = await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/retire`, { by, from }));
      if (this.session.sheet() === sheet) {
        this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
        this.retireDates.update((m) => {
          const next = new Map(m);
          next.delete(p.id);
          return next;
        });
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The person could not be retired.',
      });
    } finally {
      this.retiring.set(null);
    }
  }

  /** Unretire the person on the sheet's today; anyone not retired is refused. */
  protected async unretire(p: Person): Promise<void> {
    if (this.retiring() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.retiring.set(p.id);
    try {
      const saved = await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/unretire`, { by }));
      if (this.session.sheet() === sheet) {
        this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The person could not be unretired.',
      });
    } finally {
      this.retiring.set(null);
    }
  }

  protected setHoldDate(field: typeof this.holdFroms, id: number, value: string): void {
    field.update((m) => new Map(m).set(id, value));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Add a hold on the person from the typed date (the sheet's today when blank) to the typed to-date (open-ended when blank). */
  protected async hold(p: Person): Promise<void> {
    if (this.holding() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.holding.set(p.id);
    try {
      const from = (this.holdFroms().get(p.id) ?? '').trim();
      const to = (this.holdTos().get(p.id) ?? '').trim();
      const saved = await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/hold`, { by, from, to }));
      if (this.session.sheet() === sheet) {
        this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
        for (const field of [this.holdFroms, this.holdTos]) {
          field.update((m) => {
            const next = new Map(m);
            next.delete(p.id);
            return next;
          });
        }
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The hold could not be added.',
      });
    } finally {
      this.holding.set(null);
    }
  }

  /** Flag the person with the typed reason until the typed date (a steward only). */
  protected async flag(p: Person): Promise<void> {
    if (this.flagging() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.flagging.set(p.id);
    try {
      const reason = (this.flagReasons().get(p.id) ?? '').trim();
      const until = (this.flagUntils().get(p.id) ?? '').trim();
      const saved = await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/flag`, { by, reason, until }));
      if (this.session.sheet() === sheet) {
        this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
        for (const field of [this.flagReasons, this.flagUntils]) {
          field.update((m) => {
            const next = new Map(m);
            next.delete(p.id);
            return next;
          });
        }
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The flag could not be set.',
      });
    } finally {
      this.flagging.set(null);
    }
  }

  /**
   * Move the person up or down the list, swapping them with the person listed next to them; the list
   * is re-read in its new order.
   */
  protected async move(p: Person, direction: 'up' | 'down'): Promise<void> {
    if (this.moving() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.moving.set(p.id);
    try {
      await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/move`, { by, direction }));
      const list = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
      if (this.session.sheet() === sheet) this.people.set(list);
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The person could not be moved.',
      });
    } finally {
      this.moving.set(null);
    }
  }

  /** Start or stop watching the person, for the signed-in user only. */
  protected async watch(p: Person): Promise<void> {
    if (this.watching() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.watching.set(p.id);
    try {
      const on = !this.watched().has(p.id);
      const res = await firstValueFrom(
        this.http.post<{ personId: number; watched: boolean }>(`${this.url(sheet)}/${p.id}/watch`, { by, on }),
      );
      if (this.session.sheet() === sheet) {
        this.watched.update((s) => {
          const next = new Set(s);
          if (res.watched) next.add(p.id);
          else next.delete(p.id);
          return next;
        });
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The watch could not be changed.',
      });
    } finally {
      this.watching.set(null);
    }
  }

  /**
   * A person's patrons with their shares in hundredths: 100.00 split equally in the order they were named,
   * each share rounded half to even, the remainder going to the first-named patron.
   */
  private patronSharesOf(personId: number): { id: number; share: number }[] {
    const ids = this.patronIdsByPerson().get(personId) ?? [];
    if (ids.length === 0) return [];
    const each = divHalfEven(10000, ids.length);
    const shares = ids.map((id) => ({ id, share: each }));
    shares[0].share += 10000 - each * ids.length;
    return shares;
  }

  /** A person's patrons as "<name> (<grade today>) <share>", sorted by name, comma and space separated. */
  protected patronNamesOf(personId: number): string {
    const people = new Map(this.people().map((p) => [p.id, p]));
    return this.patronSharesOf(personId)
      .filter((s) => people.has(s.id))
      .map((s) => ({ name: people.get(s.id)!.name, label: this.nameWithGrade(people.get(s.id)!), share: s.share }))
      .sort((a, b) => (a.name < b.name ? -1 : a.name > b.name ? 1 : 0))
      .map((s) => `${s.label} ${money(s.share)}`)
      .join(', ');
  }

  /**
   * A person's backing in cents: over their patrons, each patron's settled figure (their SETTLED claims
   * dated within the 90 days up to and including the sheet's today, each at its frozen figure) times the
   * patron's share divided by 100, summed and rounded half to even (0 with none).
   */
  protected backingOf(personId: number): number {
    const today = this.session.today();
    if (today === null) return 0;
    const from = addDays(today, -89);
    const shares = this.patronSharesOf(personId);
    if (shares.length === 0) return 0;
    const figures = new Map<number, number>(shares.map((s) => [s.id, 0]));
    for (const c of this.claims()) {
      if (!figures.has(c.personId) || c.status !== 'SETTLED' || c.date < from || c.date > today) continue;
      if (c.settledDue !== null) figures.set(c.personId, figures.get(c.personId)! + cents(c.settledDue));
    }
    let scaled = 0;
    for (const s of shares) scaled += figures.get(s.id)! * s.share;
    return divHalfEven(scaled, 10000);
  }

  /** The people a person may still name as a patron: anyone else on the sheet not already named. */
  protected patronOptionsOf(personId: number): Person[] {
    const named = new Set(this.patronIdsByPerson().get(personId) ?? []);
    return this.people().filter((p) => p.id !== personId && !named.has(p.id));
  }

  protected setPatronChoice(id: number, value: string): void {
    this.patronChoices.update((m) => new Map(m).set(id, value));
    if (this.patronError()?.id === id) this.patronError.set(null);
  }

  protected setMergeChoice(id: number, value: string): void {
    this.mergeChoices.update((m) => new Map(m).set(id, value));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Merge the person into the chosen one; the sheet's people and claims are re-read, as nearly every figure moves. */
  protected async merge(p: Person): Promise<void> {
    if (this.merging() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const choice = this.mergeChoices().get(p.id) ?? '';
    if (choice === '') {
      this.rowError.set({ id: p.id, message: 'Choose the person to merge into.' });
      return;
    }
    this.merging.set(p.id);
    try {
      await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/merge`, { by, intoId: Number(choice) }));
      if (this.session.sheet() === sheet) {
        // Re-read everything at once, so the merged row goes only when the moved claims and figures are shown.
        await this.fetch(sheet);
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The person could not be merged.',
      });
    } finally {
      this.merging.set(null);
    }
  }

  protected setTransferInput(id: number, value: string): void {
    this.transferInputs.update((m) => new Map(m).set(id, value));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Transfer the person to another sheet; this sheet's people and claims are re-read, as the totals move. */
  protected async transfer(p: Person): Promise<void> {
    if (this.transferring() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const to = (this.transferInputs().get(p.id) ?? '').trim();
    if (to === '') {
      this.rowError.set({ id: p.id, message: 'Enter the sheet id to transfer to.' });
      return;
    }
    this.transferring.set(p.id);
    try {
      await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/transfer`, { by, to }));
      if (this.session.sheet() === sheet) {
        await this.fetch(sheet);
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The person could not be transferred.',
      });
    } finally {
      this.transferring.set(null);
    }
  }

  /** Undo the last merge into the person: the merged person is back with the claims and aliases that were theirs. */
  protected async undoMerge(p: Person): Promise<void> {
    if (this.merging() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.merging.set(p.id);
    try {
      await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/merge-undo`, { by }));
      if (this.session.sheet() === sheet) {
        await this.fetch(sheet);
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The merge could not be undone.',
      });
    } finally {
      this.merging.set(null);
    }
  }

  /** Undo the transfer that brought the person here: they go back to the sheet they came from. */
  protected async undoTransfer(p: Person): Promise<void> {
    if (this.transferring() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.transferring.set(p.id);
    try {
      await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/transfer-undo`, { by }));
      if (this.session.sheet() === sheet) {
        await this.fetch(sheet);
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The transfer could not be undone.',
      });
    } finally {
      this.transferring.set(null);
    }
  }

  protected setApproverInput(id: number, value: string): void {
    this.approverInputs.update((m) => new Map(m).set(id, value));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Set the typed user as the person's approver (blank: none). */
  protected async setApprover(p: Person): Promise<void> {
    if (this.approverSaving() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const user = (this.approverInputs().get(p.id) ?? '').trim();
    this.approverSaving.set(p.id);
    try {
      const saved = await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/approver`, { by, user }));
      if (this.session.sheet() === sheet) {
        this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
        this.approverInputs.update((m) => {
          const next = new Map(m);
          next.delete(p.id);
          return next;
        });
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The approver could not be set.',
      });
    } finally {
      this.approverSaving.set(null);
    }
  }

  protected setAliasInput(id: number, value: string): void {
    this.aliasInputs.update((m) => new Map(m).set(id, value));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Add the typed alias to the person. */
  protected async addAlias(p: Person): Promise<void> {
    if (this.aliasAdding() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const alias = (this.aliasInputs().get(p.id) ?? '').trim();
    if (alias === '') {
      this.rowError.set({ id: p.id, message: 'Enter an alias.' });
      return;
    }
    this.aliasAdding.set(p.id);
    try {
      const saved = await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/aliases`, { by, alias }));
      if (this.session.sheet() === sheet) {
        this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
        this.aliasInputs.update((m) => {
          const next = new Map(m);
          next.delete(p.id);
          return next;
        });
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The alias could not be added.',
      });
    } finally {
      this.aliasAdding.set(null);
    }
  }

  /** Name the chosen person as a patron of this one. */
  protected async addPatron(p: Person): Promise<void> {
    if (this.patronAdding() !== null) return;
    this.patronError.set(null);
    this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.patronError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    const choice = this.patronChoices().get(p.id) ?? '';
    if (choice === '') {
      this.patronError.set({ id: p.id, message: 'Choose a patron.' });
      return;
    }
    this.patronAdding.set(p.id);
    try {
      const saved = await firstValueFrom(
        this.http.post<Patron>(`${this.url(sheet)}/${p.id}/patrons`, { by, patronId: Number(choice) }),
      );
      if (this.session.sheet() === sheet) {
        this.patrons.update((list) => [...list, saved]);
        this.patronChoices.update((m) => {
          const next = new Map(m);
          next.delete(p.id);
          return next;
        });
      }
    } catch (err) {
      this.patronError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The patron could not be added.',
      });
    } finally {
      this.patronAdding.set(null);
    }
  }

  /**
   * Download the people as CSV: a header line, then one line per person in list order (retired
   * people included) with the grade in force today, the retired-from date (or nothing) and the
   * due-total as shown. Lines end with a line feed. While an as-of date is set it carries the as-of figures.
   */
  protected async exportCsv(): Promise<void> {
    // Wait for the sheet's reads, so the export carries the figures now in force (the as-of figures while set, else the preview figures while a preview date is set).
    await this.session.settled();
    const lines = [['name', 'grade', 'retired-from', 'due-total']];
    for (const p of this.people()) {
      lines.push([p.name, this.gradeToday(p), p.retiredFrom ?? '', dueText(this.dueOf(p))]);
    }
    this.download(lines, `people-${this.session.sheet() ?? 'sheet'}.csv`);
  }

  /**
   * Download the policy versions as CSV: a header line, then one line per version, oldest first, with
   * its claim count and the due of its claims that count, added up, as the store works them out now.
   */
  protected async exportPolicy(): Promise<void> {
    await this.session.settled();
    const sheet = this.session.sheet();
    if (sheet === null) return;
    const versions = await firstValueFrom(
      this.http.get<{ version: number; from: string | null; key: string; value: string; claims: number; dueTotal: string }[]>(
        `/api/sheets/${encodeURIComponent(sheet)}/policy-export`,
      ),
    );
    const lines = [['version', 'from', 'key', 'value', 'claims', 'due-total']];
    for (const v of versions) lines.push([String(v.version), v.from ?? '', v.key, v.value, String(v.claims), v.dueTotal]);
    this.download(lines, `policy-${sheet}.csv`);
  }

  /**
   * Download the claims as CSV: a header line, then one line per claim, people in list order (retired
   * people included) and each person's claims oldest first, with the figures as the claim rows show
   * them. Quoting and line ends as the people export.
   */
  protected async exportClaims(): Promise<void> {
    await this.session.settled();
    const lines = [['person', 'number', 'date', 'amount', 'due', 'status', 'period']];
    const terms = this.session.terms();
    for (const p of this.people()) {
      const all = this.claimsByPerson().get(p.id) ?? [];
      const grades = this.gradesOf(p);
      for (const c of [...all].reverse()) {
        const grade = gradeAt(grades, c.date);
        const due = dueText(claimDueCents(c, rateAt(this.rates(), grade ?? '', c.date, c.id), this.session.floorOn(), this.session.late(), all, grade));
        const period = periodOf(this.periods(), dueBy(c, terms))?.name ?? '';
        lines.push([p.name, c.number ?? '', c.date, c.amount, due, c.status, period]);
      }
    }
    this.download(lines, `claims-${this.session.sheet() ?? 'sheet'}.csv`);
  }

  /**
   * Download the period figures as CSV: a header line, then one line per person and period, people in
   * list order (retired people included) and periods in the order added, with each figure and carried
   * figure as the person rows show them. Quoting and line ends as the people export.
   */
  protected async exportPeriods(): Promise<void> {
    await this.session.settled();
    const sheet = this.session.sheet();
    if (sheet === null) return;
    // The store keeps the order the periods were added in; a period it does not know (yet) goes last.
    let order = new Map<string, number>();
    try {
      const stored = await firstValueFrom(this.http.get<Period[]>(`/api/sheets/${encodeURIComponent(sheet)}/periods`));
      order = new Map(stored.map((p, i) => [p.name, p.added ?? i] as const));
    } catch {
      // Fall back to the periods as listed.
    }
    const periods = [...this.periods()].sort(
      (a, b) => (order.get(a.name) ?? Number.MAX_SAFE_INTEGER) - (order.get(b.name) ?? Number.MAX_SAFE_INTEGER),
    );
    const lines = [['person', 'period', 'figure', 'carried']];
    for (const p of this.people()) {
      for (const period of periods) {
        lines.push([p.name, period.name, this.periodFigure(p.id, period.name), this.carriedFigure(p.id, period.name)]);
      }
    }
    this.download(lines, `periods-${this.session.sheet() ?? 'sheet'}.csv`);
  }

  /**
   * Download a person's statement as CSV: a header line, then one line per claim of theirs bound by their
   * last statement, oldest first, with the bound figure as the claim row shows it. Quoting and line ends as
   * the people export.
   */
  protected async exportStatement(p: Person): Promise<void> {
    await this.session.settled();
    const lines = [['number', 'date', 'amount', 'figure', 'status']];
    const all = this.claimsByPerson().get(p.id) ?? [];
    const grades = this.gradesOf(p);
    for (const c of [...all].reverse()) {
      if (!isBound(c)) continue;
      const grade = gradeAt(grades, c.date);
      const figure = dueText(claimDueCents(c, rateAt(this.rates(), grade ?? '', c.date, c.id), this.session.floorOn(), this.session.late(), all, grade));
      lines.push([c.number ?? '', c.date, c.amount, figure, c.status]);
    }
    this.download(lines, `statement-${p.id}-${this.session.sheet() ?? 'sheet'}.csv`);
  }

  /**
   * Download the people of the whole sheet tree as CSV: a header line, then one line per person, this
   * sheet's people first in list order, then the other sheets' of the tree by sheet id, as the store holds
   * them. Quoting and line ends as the people export.
   */
  protected async exportTree(): Promise<void> {
    await this.session.settled();
    const sheet = this.session.sheet();
    if (sheet === null) return;
    const rows = await firstValueFrom(this.http.get<string[][]>(`/api/sheets/${encodeURIComponent(sheet)}/tree-people`));
    this.download([['sheet', 'name', 'grade', 'due-total'], ...rows], `tree-${sheet}.csv`);
  }

  private download(lines: string[][], name: string): void {
    const text = lines.map((l) => l.map(csvField).join(',') + '\n').join('');
    const url = URL.createObjectURL(new Blob([text], { type: 'text/csv;charset=utf-8' }));
    const a = this.document.createElement('a');
    a.href = url;
    a.download = name;
    this.document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected agedOf(personId: number): Aged {
    return this.agedByPerson().get(personId) ?? { d30: 0, d60: 0, older: 0 };
  }

  protected overdueOf(personId: number): { count: number; cents: number } {
    return this.overdueByPerson().get(personId) ?? { count: 0, cents: 0 };
  }

  /**
   * A person's score: their settled figures (the due of their SETTLED claims that count and correct nothing) divided by 100,
   * minus 5 for every overdue claim of theirs that counts, rounded half to even to a whole number.
   */
  protected scoreOf(p: Person): string {
    const scaled = (this.splitByPerson().get(p.id)?.scored ?? 0) - 5 * 10000 * this.overdueOf(p.id).count;
    return String(divHalfEven(scaled, 10000) + 0);
  }

  /**
   * A person's band while both score thresholds are set: HIGH at or above the high one, MID at or above
   * the mid one, else LOW; '' while either is blank.
   */
  protected bandOf(p: Person): string {
    const mid = this.session.scoreMid();
    const high = this.session.scoreHigh();
    if (mid === null || high === null) return '';
    const score = Number(this.scoreOf(p));
    return score >= high ? 'HIGH' : score >= mid ? 'MID' : 'LOW';
  }

  protected claimedOf(personId: number): string {
    return money(this.claimedCents().get(personId) ?? 0);
  }

  /**
   * A preview of a candidate rate for a grade on every date: how many OPEN and PENDING claims of people on
   * that grade (on the claim's date) would show a different due, and the sum of new minus current due (cents).
   * A claim bound by a statement keeps its figure; a settled claim is not counted. Nothing is saved.
   */
  protected readonly previewRate = (grade: string, pct: string): RatePreview => {
    const people = new Map(this.people().map((p) => [p.id, p]));
    const floor = this.session.floorOn();
    const late = this.session.late();
    const all = this.claims();
    let count = 0;
    let diff = 0;
    for (const c of all) {
      const p = people.get(c.personId);
      if (p === undefined || !isOpen(c) || c.settledDue !== null) continue;
      const g = this.gradeOn(p, c.date);
      if (g !== grade) continue;
      const now = claimDueCents(c, rateAt(this.rates(), g, c.date, c.id), floor, late, all, g);
      const next = claimDueCents(c, pct, floor, late, all, g);
      if (now === next) continue;
      count++;
      diff += (next ?? 0) - (now ?? 0);
    }
    return { count, diff };
  };

  /** A person's grades, each from its date. */
  protected gradesOf(p: Person): GradeFrom[] {
    return p.grades ?? [{ from: null, grade: p.grade }];
  }

  /** The grade in force for a person on a date. */
  private gradeOn(p: Person, date: string | null): string {
    return gradeAt(this.gradesOf(p), date) ?? p.grade;
  }

  /** The grade in force for a person on the sheet's today. */
  /** The people in the screen's order: list order, or stably by the key (due-total: n/a last). */
  private sorted(list: Person[], key: SortKey): Person[] {
    if (key === 'added') return list;
    const keyed = list.map((p, i) => ({ p, i, k: this.sortKeyOf(p, key) }));
    keyed.sort((a, b) => {
      if (a.k === b.k) return a.i - b.i;
      if (a.k === null) return 1;
      if (b.k === null) return -1;
      if (typeof a.k === 'number' && typeof b.k === 'number') return a.k - b.k;
      return a.k < b.k ? -1 : a.k > b.k ? 1 : a.i - b.i;
    });
    return keyed.map((x) => x.p);
  }

  private sortKeyOf(p: Person, key: SortKey): string | number | null {
    switch (key) {
      case 'name':
        return nameKey(p.name);
      case 'grade':
        return this.gradeToday(p);
      default:
        return this.dueOf(p);
    }
  }

  protected sortValue(event: Event): SortKey {
    const v = (event.target as HTMLSelectElement).value;
    return (SORT_KEYS as readonly string[]).includes(v) ? (v as SortKey) : 'added';
  }

  protected gradeToday(p: Person): string {
    return this.gradeOn(p, this.session.today());
  }

  /** A person's name as the screen shows it: "<name> (<grade in force on the sheet's today>)". */
  protected nameWithGrade(p: Person): string {
    return `${p.name} (${this.gradeToday(p)})`;
  }

  /** Each person's name as the screen shows it, by person id. */
  protected readonly namesWithGrade = computed(() => new Map(this.people().map((p) => [p.id, this.nameWithGrade(p)])));

  /** The grade's rate in force on the sheet's today, or null when none applies. */
  protected rateOf(grade: string): string | null {
    return rateAt(this.rates(), grade, this.session.today());
  }

  /**
   * A person's due-total in cents, held to their cap (see {@link capCentsOf}) less their cut total, not below 0 (n/a is not capped): the sum of the figures of their claims that count (each already
   * rounded; a claim with no figure adds nothing). Null ("n/a") when the grade in force today has no
   * rate, unless a claim that counts has a figure (fixed, or live at the grade in force on its date).
   */
  protected dueOf(p: Person): number | null {
    const raw = this.rawDueOf(p);
    const cap = this.capCentsOf(p);
    if (raw === null || cap === null) return raw;
    const room = Math.max(0, cap - this.cutTotalOf(p.id));
    return raw <= room ? raw : room;
  }

  /** Each person's due-total in cents (null: n/a), by person id, for the crews. */
  protected readonly duesByPerson = computed(() => new Map(this.people().map((p) => [p.id, this.dueOf(p)] as const)));

  /**
   * A person's excess in cents: how far the sum of their figures plus their cut total is above the cap,
   * at most their figures (what the cap cuts off them); 0 otherwise (and for n/a).
   */
  protected excessOf(p: Person): number {
    const raw = this.rawDueOf(p);
    const cap = this.capCentsOf(p);
    if (raw === null || cap === null) return 0;
    const over = raw + this.cutTotalOf(p.id) - cap;
    // Only the person's own figures can be cut off by the cap: the excess is never more than they are.
    return over > 0 ? Math.min(over, raw) : 0;
  }

  /**
   * A person's cap in cents, or null when there is none: the one in force on the date of their latest
   * claim that counts, else on the sheet's today.
   */
  private capCentsOf(p: Person): number | null {
    const cap = this.session.capOn()(this.latestCountingDates().get(p.id) ?? this.session.today());
    return cap === null || cap === '' ? null : cents(cap);
  }

  /** The date (yyyy-mm-dd) of each person's latest claim that counts, by person id; absent when none. */
  private readonly latestCountingDates = computed(() => {
    const today = this.session.today();
    const people = this.peopleById();
    const by = new Map<number, string>();
    for (const c of this.claims()) {
      const p = people.get(c.personId);
      if (p === undefined || !countsLive(c, p, today)) continue;
      const seen = by.get(p.id);
      if (seen === undefined || c.date > seen) by.set(p.id, c.date);
    }
    return by;
  });

  /**
   * A person's due-total before the cap split in two (cents): settled, the figures of their SETTLED claims
   * that count (frozen); open, those of their OPEN and PENDING claims that count. The two add up to it.
   */
  protected splitOf(p: Person): { settled: number; open: number } {
    return this.splitByPerson().get(p.id) ?? { settled: 0, open: 0 };
  }

  /** How many of a person's claims have a status. */
  protected claimCountOf(personId: number, status: string): number {
    return this.claimCountsByPerson().get(personId)?.[status] ?? 0;
  }

  private readonly claimCountsByPerson = computed(() => {
    const by = new Map<number, Record<string, number>>();
    for (const c of this.claims()) {
      const counts = by.get(c.personId) ?? {};
      counts[c.status] = (counts[c.status] ?? 0) + 1;
      by.set(c.personId, counts);
    }
    return by;
  });

  private readonly splitByPerson = computed(() => {
    const today = this.session.today();
    const by = new Map<number, { settled: number; open: number; scored: number }>();
    for (const p of this.people()) {
      const s = { settled: 0, open: 0, scored: 0 };
      for (const c of this.claims()) {
        const d = this.partOf(c, p);
        if (d === null) continue;
        if (c.status === 'SETTLED') {
          s.settled += d;
          // the score leaves out corrections
          if (c.corrects == null) s.scored += d;
        } else s.open += d;
      }
      by.set(p.id, s);
    }
    return by;
  });

  /**
   * For every tag ever used on the sheet (sorted), the due of the claims that count which carry it, added
   * up (not capped nor trimmed); a claim counts once in each tag it or its person carries.
   */
  protected readonly tagDueTotals = computed(() => {
    const today = this.session.today();
    const people = this.peopleById();
    const totals = new Map<string, number>();
    for (const c of this.claims()) for (const t of [...(c.tagsUsed ?? []), ...(c.tags ?? [])]) if (!totals.has(t)) totals.set(t, 0);
    for (const p of this.people()) for (const t of p.tags ?? []) if (!totals.has(t)) totals.set(t, 0);
    for (const t of this.tagsLeft()) if (!totals.has(t)) totals.set(t, 0);
    for (const c of this.claims()) {
      const p = people.get(c.personId);
      if (p === undefined) continue;
      const tags = new Set([...(c.tags ?? []), ...(p.tags ?? [])]);
      if (tags.size === 0 || !countsLive(c, p, today)) continue;
      const d = claimDueCents(c, rateAt(this.rates(), this.gradeOn(p, c.date), c.date, c.id), this.session.floorOn(), this.session.late(), this.claims(), this.gradeOn(p, c.date));
      if (d === null) continue;
      for (const t of tags) totals.set(t, (totals.get(t) ?? 0) + d);
    }
    return [...totals.keys()].sort().map((tag) => ({ tag, dueTotal: money(totals.get(tag) ?? 0) }));
  });

  /**
   * For every calendar month (yyyy-mm, sorted) that any claim on the sheet is dated in, the due of the
   * claims dated in it that count, added up (not capped nor trimmed).
   */
  protected readonly monthDueTotals = computed(() => {
    const today = this.session.today();
    const people = this.peopleById();
    const totals = new Map<string, number>();
    for (const c of this.claims()) {
      const month = c.date.slice(0, 7);
      if (!totals.has(month)) totals.set(month, 0);
      const p = people.get(c.personId);
      if (p === undefined || !countsLive(c, p, today)) continue;
      const d = claimDueCents(c, rateAt(this.rates(), this.gradeOn(p, c.date), c.date, c.id), this.session.floorOn(), this.session.late(), this.claims(), this.gradeOn(p, c.date));
      if (d !== null) totals.set(month, (totals.get(month) ?? 0) + d);
    }
    return [...totals.keys()].sort().map((month) => ({ month, dueTotal: money(totals.get(month) ?? 0) }));
  });

  private readonly poolsView = viewChild(Pools);
  /** Each person's cut total in cents across every pool they are a member of, by person id. */
  private readonly personCutTotals = computed(() => this.poolsView()?.personCutTotals() ?? new Map<number, number>());
  /** The sheet's cut total in cents: everyone's cut totals added up, trimmed of the highest and lowest when three or more. */
  protected readonly cutTotal = computed(() => {
    const totals = this.personCutTotals();
    return trimmedSum(this.people().map((p) => totals.get(p.id) ?? 0));
  });

  protected cutTotalOf(id: number): number {
    return this.personCutTotals().get(id) ?? 0;
  }

  /** Everyone's settled-total added up, trimmed of the highest and lowest when three or more. */
  protected readonly settledTotal = computed(() =>
    money(trimmedSum([...this.splitByPerson().values()].map((s) => s.settled))),
  );

  /** Everyone's open-total added up, trimmed of the highest and lowest when three or more. */
  protected readonly openTotal = computed(() =>
    money(trimmedSum([...this.splitByPerson().values()].map((s) => s.open))),
  );

  /** A person's due-total before the cap (see {@link dueOf}). */
  private rawDueOf(p: Person): number | null {
    let sum = 0;
    let anyFigure = false;
    for (const c of this.claims()) {
      const d = this.partOf(c, p);
      if (d !== null) {
        sum += d;
        anyFigure = true;
      }
    }
    return this.rateOf(this.gradeToday(p)) === null && !anyFigure ? null : sum;
  }

  /**
   * A person's part of a claim's due (cents) when it counts: for its own person, its due less the parts of
   * its share holders; for a holder, the claim's amount times their share divided by 100 times the rate of
   * their own grade in force on its date divided by 100, rounded like the claim (a settled claim's parts
   * frozen: its settled due times the share); null when the claim does not count, has no figure (a holder
   * whose grade has no rate), or is neither theirs nor shared with them.
   */
  private partOf(c: Claim, p: Person): number | null {
    const holding = c.personId === p.id ? null : (c.shares ?? []).find((s) => s.personId === p.id);
    if (c.personId !== p.id && holding === undefined) return null;
    const owner = c.personId === p.id ? p : this.peopleById().get(c.personId);
    if (owner === undefined || !countsLive(c, owner, this.session.today())) return null;
    const late = this.session.late();
    const halfUp = roundsHalfUp(c, this.claims(), late.policy, late.rounding);
    const holderPct = (h: Person | undefined) => (h === undefined ? null : rateAt(this.rates(), this.gradeOn(h, c.date), c.date, c.id));
    if (holding != null) {
      // a settled claim keeps its parts as frozen; else the holder's part at their own grade's rate
      if (c.settledDue !== null) return shareCents(cents(c.settledDue), holding.share);
      const pct = holderPct(p);
      return pct === null ? null : holderCents(c.amount, holding.share, pct, halfUp);
    }
    const d = claimDueCents(c, rateAt(this.rates(), this.gradeOn(owner, c.date), c.date, c.id), this.session.floorOn(), this.session.late(), this.claims(), this.gradeOn(owner, c.date));
    if (d === null) return null;
    return ownCents(c, d, (id) => holderPct(this.peopleById().get(id)), halfUp);
  }

  protected rateSaved(r: Rate): void {
    this.rates.update((list) => [...list.filter((x) => (x.level ?? 0) !== 0 || x.grade !== r.grade || x.from !== r.from), r]);
  }

  protected periodSaved(p: Period): void {
    this.periods.update((list) =>
      [...list.filter((x) => x.name !== p.name), p].sort((a, b) => a.from.localeCompare(b.from)),
    );
  }

  protected selectPerson(id: number, selected: boolean): void {
    this.selectedPeople.update((s) => {
      const next = new Set(s);
      if (selected) next.add(id);
      else next.delete(id);
      return next;
    });
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /**
   * Retire the selected people from the chosen date (blank: the sheet's today): the server retires
   * each in list order as the row's retire would. Shows how many were retired.
   */
  protected async bulkRetire(): Promise<void> {
    if (this.bulkRetiring()) return;
    this.bulkRetireResult.set(null);
    this.bulkRetireError.set(null);
    this.bulkGradeError.set(null);
    this.bulkHoldError.set(null);
    const stale = this.rowError();
    if (stale !== null && this.selectedPeople().has(stale.id)) this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.bulkRetireError.set('Load a sheet first.');
      return;
    }
    const personIds = [...this.selectedPeople()];
    if (personIds.length === 0) {
      this.bulkRetireError.set('Select the people to retire first.');
      return;
    }
    this.bulkRetiring.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ retired: number }>(`${base}/bulk-retire`, {
          by,
          personIds,
          from: this.bulkRetireFrom().trim(),
        }),
      );
      const list = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
      if (this.session.sheet() === sheet) {
        this.people.set(list);
        this.selectedPeople.set(new Set());
        this.bulkRetireResult.set(r);
      }
    } catch (err) {
      this.bulkRetireError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The selected people could not be retired.',
      );
    } finally {
      this.bulkRetiring.set(false);
    }
  }

  /**
   * Hold the selected people from the chosen from-date (blank: the sheet's today) to the chosen
   * to-date (blank: open-ended): the server holds each in list order as the row's hold would.
   * Shows how many were held.
   */
  protected async bulkHold(): Promise<void> {
    if (this.bulkHolding()) return;
    this.bulkHoldResult.set(null);
    this.bulkHoldError.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    const stale = this.rowError();
    if (stale !== null && this.selectedPeople().has(stale.id)) this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.bulkHoldError.set('Load a sheet first.');
      return;
    }
    const personIds = [...this.selectedPeople()];
    if (personIds.length === 0) {
      this.bulkHoldError.set('Select the people to hold first.');
      return;
    }
    this.bulkHolding.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ held: number }>(`${base}/bulk-hold`, {
          by,
          personIds,
          from: this.bulkHoldFrom().trim(),
          to: this.bulkHoldTo().trim(),
        }),
      );
      const list = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
      if (this.session.sheet() === sheet) {
        this.people.set(list);
        this.selectedPeople.set(new Set());
        this.bulkHoldResult.set(r);
      }
    } catch (err) {
      this.bulkHoldError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The selected people could not be held.',
      );
    } finally {
      this.bulkHolding.set(false);
    }
  }

  /**
   * Give the selected people the chosen grade from the chosen date (blank: the sheet's today): the
   * server changes each in list order as the person form would. Shows how many were changed.
   */
  protected async bulkGrade(): Promise<void> {
    if (this.bulkGrading()) return;
    this.bulkGradeResult.set(null);
    this.bulkGradeError.set(null);
    this.bulkRetireError.set(null);
    this.bulkHoldError.set(null);
    const stale = this.rowError();
    if (stale !== null && this.selectedPeople().has(stale.id)) this.rowError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.bulkGradeError.set('Load a sheet first.');
      return;
    }
    const personIds = [...this.selectedPeople()];
    if (personIds.length === 0) {
      this.bulkGradeError.set('Select the people to grade first.');
      return;
    }
    this.bulkGrading.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ graded: number }>(`${base}/bulk-grade`, {
          by,
          personIds,
          grade: this.bulkGradeValue(),
          from: this.bulkGradeFrom().trim(),
        }),
      );
      const list = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
      if (this.session.sheet() === sheet) {
        this.people.set(list);
        this.selectedPeople.set(new Set());
        this.bulkGradeResult.set(r);
      }
    } catch (err) {
      this.bulkGradeError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The selected people could not be graded.',
      );
    } finally {
      this.bulkGrading.set(false);
    }
  }

  protected selectClaim(id: number, selected: boolean): void {
    this.selectedClaims.update((s) => {
      const next = new Set(s);
      if (selected) next.add(id);
      else next.delete(id);
      return next;
    });
    this.bulkOpenError.set(null);
    this.bulkSettleError.set(null);
    this.bulkVoidError.set(null);
    this.bulkReassignError.set(null);
    this.bulkRedateError.set(null);
  }

  protected setBulkVoidReason(reason: string): void {
    this.bulkVoidReason.set(reason);
    this.bulkVoidError.set(null);
  }

  /**
   * Void the selected claims together with the chosen reason: the server voids each that can be voided in
   * list order, exactly as voiding it alone would, and leaves each that cannot as it is. Shows how many were
   * voided and how many refused.
   */
  protected async bulkVoid(): Promise<void> {
    if (this.bulkVoiding()) return;
    this.bulkVoidResult.set(null);
    this.bulkVoidError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.bulkVoidError.set('Load a sheet first.');
      return;
    }
    const claimIds = [...this.selectedClaims()];
    const reason = this.bulkVoidReason();
    this.bulkVoiding.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ voided: number; refused: number }>(`${base}/bulk-void`, {
          by,
          claimIds,
          reason: reason === '' ? null : reason,
        }),
      );
      const claims = await firstValueFrom(this.http.get<Claim[]>(`${base}/claims`));
      if (this.session.sheet() === sheet) {
        this.claims.set(claims);
        this.selectedClaims.set(new Set());
        this.bulkVoidReason.set('');
        this.bulkVoidResult.set(r);
      }
    } catch (err) {
      this.bulkVoidError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The selected claims could not be voided.',
      );
    } finally {
      this.bulkVoiding.set(false);
    }
  }

  /**
   * Re-date the selected claims together: the server re-dates each that can be re-dated in list order,
   * by the rules of re-dating one claim, and leaves each that cannot as it is. Shows how many were
   * re-dated and how many refused.
   */
  protected async bulkRedate(): Promise<void> {
    if (this.bulkRedating()) return;
    this.bulkRedateResult.set(null);
    this.bulkRedateError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.bulkRedateError.set('Load a sheet first.');
      return;
    }
    const date = this.bulkRedateDate().trim();
    if (date === '') {
      this.bulkRedateError.set('Enter the new date for the claims.');
      return;
    }
    const claimIds = [...this.selectedClaims()];
    this.bulkRedating.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ redated: number; refused: number }>(`${base}/bulk-redate`, { by, claimIds, date }),
      );
      const claims = await firstValueFrom(this.http.get<Claim[]>(`${base}/claims`));
      if (this.session.sheet() === sheet) {
        this.claims.set(claims);
        this.selectedClaims.set(new Set());
        this.bulkRedateResult.set(r);
      }
    } catch (err) {
      this.bulkRedateError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The selected claims could not be re-dated.',
      );
    } finally {
      this.bulkRedating.set(false);
    }
  }

  /**
   * Move the selected claims to the chosen person together: the server moves each that can be moved in
   * list order, by the rules of moving one claim, and leaves each that cannot as it is. Shows how many
   * were moved and how many refused.
   */
  protected async bulkReassign(): Promise<void> {
    if (this.bulkReassigning()) return;
    this.bulkReassignResult.set(null);
    this.bulkReassignError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.bulkReassignError.set('Load a sheet first.');
      return;
    }
    const to = this.bulkReassignTo();
    if (to === '') {
      this.bulkReassignError.set('Choose the person to move the claims to.');
      return;
    }
    const claimIds = [...this.selectedClaims()];
    this.bulkReassigning.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ reassigned: number; refused: number }>(`${base}/bulk-reassign`, {
          by,
          claimIds,
          personId: Number(to),
        }),
      );
      const claims = await firstValueFrom(this.http.get<Claim[]>(`${base}/claims`));
      if (this.session.sheet() === sheet) {
        this.claims.set(claims);
        this.selectedClaims.set(new Set());
        this.bulkReassignResult.set(r);
      }
    } catch (err) {
      this.bulkReassignError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The selected claims could not be moved.',
      );
    } finally {
      this.bulkReassigning.set(false);
    }
  }

  /**
   * Settle the selected claims together: the server settles each that can be settled in list order
   * (one going to PENDING counts as settled) and leaves each that cannot as it is. Shows how many were
   * settled and how many refused.
   */
  protected async bulkSettle(): Promise<void> {
    if (this.bulkSettling()) return;
    this.bulkSettleResult.set(null);
    this.bulkSettleError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.bulkSettleError.set('Load a sheet first.');
      return;
    }
    const claimIds = [...this.selectedClaims()];
    this.bulkSettling.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ settled: number; refused: number; lastBatch: number | null }>(`${base}/bulk-settle`, {
          by,
          claimIds,
        }),
      );
      const claims = await firstValueFrom(this.http.get<Claim[]>(`${base}/claims`));
      if (this.session.sheet() === sheet) {
        this.claims.set(claims);
        this.selectedClaims.set(new Set());
        this.lastBatch.set(r.lastBatch ?? null);
        this.bulkSettleResult.set({ settled: r.settled, refused: r.refused });
      }
    } catch (err) {
      this.bulkSettleError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The selected claims could not be settled.',
      );
    } finally {
      this.bulkSettling.set(false);
    }
  }

  /**
   * Open the selected claims together: the server opens and numbers each that can be opened in list
   * order, and leaves each that cannot as it is. Shows how many were opened and how many refused.
   */
  protected async bulkOpen(): Promise<void> {
    if (this.bulkOpening()) return;
    this.bulkOpenResult.set(null);
    this.bulkOpenError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.bulkOpenError.set('Load a sheet first.');
      return;
    }
    const claimIds = [...this.selectedClaims()];
    this.bulkOpening.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ opened: number; refused: number }>(`${base}/bulk-open`, { by, claimIds }),
      );
      const claims = await firstValueFrom(this.http.get<Claim[]>(`${base}/claims`));
      if (this.session.sheet() === sheet) {
        this.claims.set(claims);
        this.selectedClaims.set(new Set());
        this.bulkOpenResult.set(r);
      }
    } catch (err) {
      this.bulkOpenError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The selected claims could not be opened.',
      );
    } finally {
      this.bulkOpening.set(false);
    }
  }

  protected claimSaved(c: Claim): void {
    this.claims.update((list) =>
      list.some((x) => x.id === c.id) ? list.map((x) => (x.id === c.id ? c : x)) : [c, ...list],
    );
  }

  /** A claim moved to another person: it is listed as its new person's newest claim. */
  protected claimReassigned(c: Claim): void {
    this.claims.update((list) => [c, ...list.filter((x) => x.id !== c.id)]);
  }

  /** Take the person's statement, then re-read the sheet so their claims show what it bound. */
  protected async statement(p: Person): Promise<void> {
    if (this.stating() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.stating.set(p.id);
    try {
      const asof = (this.statementAsOfs().get(p.id) ?? '').trim();
      const saved = await firstValueFrom(
        this.http.post<Person>(`${this.url(sheet)}/${p.id}/statement`, { by, asof }),
      );
      const claims = await firstValueFrom(this.http.get<Claim[]>(`/api/sheets/${encodeURIComponent(sheet)}/claims`));
      if (this.session.sheet() === sheet) {
        this.claims.set(claims);
        this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The statement could not be taken.',
      });
    } finally {
      // The typed date belongs to this statement only: a later one is taken now unless a date is typed again.
      this.statementAsOfs.update((m) => {
        const next = new Map(m);
        next.delete(p.id);
        return next;
      });
      this.stating.set(null);
    }
  }

  /** Cancel the person's last statement, then re-read the claims so the ones it bound show live again. */
  protected async unstate(p: Person): Promise<void> {
    if (this.stating() !== null) return;
    this.rowError.set(null);
    this.patronError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.rowError.set({ id: p.id, message: 'Load a sheet first.' });
      return;
    }
    this.stating.set(p.id);
    try {
      const saved = await firstValueFrom(this.http.post<Person>(`${this.url(sheet)}/${p.id}/unstate`, { by }));
      const claims = await firstValueFrom(this.http.get<Claim[]>(`/api/sheets/${encodeURIComponent(sheet)}/claims`));
      if (this.session.sheet() === sheet) {
        this.claims.set(claims);
        this.people.update((list) => list.map((x) => (x.id === saved.id ? saved : x)));
      }
    } catch (err) {
      this.rowError.set({
        id: p.id,
        message:
          err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
            ? err.error
            : 'The statement could not be cancelled.',
      });
    } finally {
      this.stating.set(null);
    }
  }

  protected edit(p: Person): void {
    this.rowError.set(null);
    this.patronError.set(null);
    this.error.set(null);
    this.editingId.set(p.id);
    this.editingVersion.set(p.version);
    this.name.set(p.name);
    this.grade.set(this.gradeToday(p));
    this.gradeFrom.set('');
    this.terms.set(p.terms == null ? '' : String(p.terms));
    this.termsFrom.set('');
    this.contact.set(p.contact ?? '');
    this.tags.set((p.tags ?? []).join(', '));
  }

  protected cancel(): void {
    this.reset();
  }

  private reset(): void {
    this.editingId.set(null);
    this.editingVersion.set(null);
    this.name.set('');
    this.grade.set('A');
    this.gradeFrom.set('');
    this.terms.set('');
    this.termsFrom.set('');
    this.contact.set('');
    this.tags.set('');
    this.error.set(null);
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/people`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const by = this.session.user() ?? '';
      const [list, claims, rates, periods, patrons, watched, batch, descendants, plans, tagsLeft] = await Promise.all([
        firstValueFrom(this.http.get<Person[]>(this.url(sheet))),
        firstValueFrom(this.http.get<Claim[]>(`/api/sheets/${encodeURIComponent(sheet)}/claims`)),
        firstValueFrom(this.http.get<Rate[]>(`/api/sheets/${encodeURIComponent(sheet)}/rates`)),
        firstValueFrom(this.http.get<Period[]>(`/api/sheets/${encodeURIComponent(sheet)}/periods`)),
        firstValueFrom(this.http.get<Patron[]>(`/api/sheets/${encodeURIComponent(sheet)}/patrons`)),
        firstValueFrom(
          this.http.get<number[]>(`/api/sheets/${encodeURIComponent(sheet)}/watches`, { params: { by } }),
        ),
        firstValueFrom(
          this.http.get<{ last: number | null }>(`/api/sheets/${encodeURIComponent(sheet)}/settle-batch`),
        ),
        firstValueFrom(
          this.http.get<Consolidated>(
            `/api/sheets/${encodeURIComponent(sheet)}/consolidated`,
          ),
        ),
        firstValueFrom(this.http.get<Plan[]>(`/api/sheets/${encodeURIComponent(sheet)}/plans`)),
        firstValueFrom(this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheet)}/tags-left`)),
      ]);
      const [role, crews] = await Promise.all([
        firstValueFrom(
          this.http.get<{ role: string }>(`/api/sheets/${encodeURIComponent(sheet)}/role`, { params: { by } }),
        ).catch(() => null),
        firstValueFrom(
          this.http.get<{ leadId: number; memberIds: number[] }[]>(`/api/sheets/${encodeURIComponent(sheet)}/crews`),
        ).catch(() => null),
      ]);
      if (n === this.fetches && this.session.sheet() === sheet) {
        this.watched.set(new Set(watched));
        this.lastBatch.set(batch.last ?? null);
        this.descendants.set(descendants);
        this.claims.set(claims);
        this.tagsLeft.set(tagsLeft);
        this.steward.set(role?.role === 'steward');
        this.restricted.set(role?.role === 'restricted');
        if (crews !== null) this.crewLinks.set(crews);
        this.rates.set(rates);
        this.periods.set(periods);
        this.patrons.set(patrons);
        this.plans.set(plans);
        this.addedHere.set(new Set());
        this.people.set(list);
      }
    } catch {
      // the list stays as it is; the next load re-reads it
    }
  }

  /** Someone else saved the person being edited: show its current values (and version) in the form. */
  private async reloadEditing(sheet: string, id: number): Promise<void> {
    try {
      const list = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
      const p = list.find((x) => x.id === id);
      if (this.session.sheet() !== sheet || this.editingId() !== id) return;
      this.people.set(list);
      if (p === undefined) {
        this.reset();
        return;
      }
      this.editingVersion.set(p.version);
      this.name.set(p.name);
      this.grade.set(this.gradeToday(p));
      this.terms.set(p.terms == null ? '' : String(p.terms));
      this.contact.set(p.contact ?? '');
      this.tags.set((p.tags ?? []).join(', '));
    } catch {
      // the form keeps what it has; opening the editor again re-reads the person
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    // A second submit while the first is unanswered is dropped, so it never stores a second record.
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name();
    if (name.trim() === '') {
      this.error.set('Enter a name.');
      return;
    }
    const id = this.editingId();
    const body = { by, name: name.trim(), grade: this.grade(),
      version: id === null ? null : this.editingVersion(),
      gradeFrom: id === null ? null : this.gradeFrom(),
      terms: this.terms().trim(),
      termsFrom: this.termsFrom().trim(),
      contact: this.contact().trim(),
      tags: this.tags(),
    };
    this.busy.set(true);
    try {
      if (id === null) {
        const p = await firstValueFrom(this.http.post<Person>(this.url(sheet), body));
        this.people.update((list) => [...list.filter((x) => x.id !== p.id), p]);
        this.addedHere.update((ids) => new Set(ids).add(p.id));
      } else {
        const p = await firstValueFrom(this.http.put<Person>(`${this.url(sheet)}/${id}`, body));
        this.people.update((list) => list.map((x) => (x.id === p.id ? p : x)));
      }
      this.reset();
    } catch (err) {
      if (id !== null && err instanceof HttpErrorResponse && err.status === 409) await this.reloadEditing(sheet, id);
      // A refused edit writes nothing and closes the editor, so the form is free for the next add.
      else if (id !== null) this.reset();
      this.error.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The person could not be saved.',
      );
    } finally {
      this.busy.set(false);
    }
  }

  /** Quick-add a DRAFT claim for the named person, adding them (grade A) when not on the sheet. */
  protected async quickAdd(e: Event): Promise<void> {
    e.preventDefault();
    if (this.quickBusy()) return;
    this.quickError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.quickError.set('Load a sheet first.');
      return;
    }
    const name = this.quickName().trim();
    if (name === '') {
      this.quickError.set('Enter a name.');
      return;
    }
    this.quickBusy.set(true);
    try {
      const r = await firstValueFrom(
        this.http.post<{ person: Person; personAdded: boolean; claim: Claim }>(
          `/api/sheets/${encodeURIComponent(sheet)}/quick-add`,
          { by, name, amount: this.quickAmount().trim() },
        ),
      );
      if (this.session.sheet() !== sheet) return;
      if (!this.people().some((x) => x.id === r.person.id)) this.people.update((list) => [...list, r.person]);
      if (r.personAdded) this.addedHere.update((ids) => new Set(ids).add(r.person.id));
      this.claimSaved(r.claim);
      this.quickName.set('');
      this.quickAmount.set('');
    } catch (err) {
      this.quickError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The claim could not be added.',
      );
    } finally {
      this.quickBusy.set(false);
    }
  }

  /** Add or update a person per pasted line; any failing line refuses the whole import. */
  protected async importPeople(e: Event): Promise<void> {
    e.preventDefault();
    if (this.importing()) return;
    this.importAdded.set(null);
    this.importError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.importError.set('Load a sheet first.');
      return;
    }
    this.importing.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ added: number; updated: number }>(`${base}/import-people`, { by, text: this.importText() }),
      );
      const list = await firstValueFrom(this.http.get<Person[]>(this.url(sheet)));
      if (this.session.sheet() !== sheet) return;
      this.people.set(list);
      this.importText.set('');
      this.importAdded.set(r);
    } catch (err) {
      this.importError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The people could not be imported.',
      );
    } finally {
      this.importing.set(false);
    }
  }

  /** Make the plans' DRAFT claims due so far; shows how many were made. */
  /** A plan was added or changed: show the sheet's plans, and re-read the claims (a plan's new amount reaches its drafts). */
  protected async plansChanged(plans: Plan[]): Promise<void> {
    this.plans.set(plans);
    const sheet = this.session.sheet();
    if (sheet === null) return;
    try {
      const claims = await firstValueFrom(this.http.get<Claim[]>(`/api/sheets/${encodeURIComponent(sheet)}/claims`));
      if (this.session.sheet() === sheet) this.claims.set(claims);
    } catch {
      // the claims shown stay as they were until the sheet is re-loaded
    }
  }

  protected async generatePlans(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generatingPlans()) return;
    this.plansGenerated.set(null);
    this.plansGenerateError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.plansGenerateError.set('Load a sheet first.');
      return;
    }
    this.generatingPlans.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(this.http.post<{ made: number }>(`${base}/plans/generate`, { by }));
      const [claims, plans] = await Promise.all([
        firstValueFrom(this.http.get<Claim[]>(`${base}/claims`)),
        firstValueFrom(this.http.get<Plan[]>(`${base}/plans`)),
      ]);
      if (this.session.sheet() !== sheet) return;
      this.claims.set(claims);
      this.plans.set(plans);
      this.plansGenerated.set(r.made);
    } catch (err) {
      this.plansGenerateError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The plan claims could not be generated.',
      );
    } finally {
      this.generatingPlans.set(false);
    }
  }

  /** Add each pasted opening balance to its person's carried figure for the period; any failing line refuses the whole paste. */
  protected async importOpenings(e: Event): Promise<void> {
    e.preventDefault();
    if (this.openingBusy()) return;
    this.openingDone.set(null);
    this.openingError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.openingError.set('Load a sheet first.');
      return;
    }
    this.openingBusy.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ added: number }>(`${base}/paste-openings`, { by, text: this.openingText() }),
      );
      const periods = await firstValueFrom(this.http.get<Period[]>(`${base}/periods`));
      if (this.session.sheet() !== sheet) return;
      this.periods.set(periods);
      this.openingText.set('');
      this.openingDone.set(r.added);
    } catch (err) {
      this.openingError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The opening balances could not be added.',
      );
    } finally {
      this.openingBusy.set(false);
    }
  }

  /** Add (or update a matching DRAFT) and open a claim per pasted line; any failing line refuses the whole paste. */
  protected async pasteClaims(e: Event): Promise<void> {
    e.preventDefault();
    if (this.pasting()) return;
    this.pasteAdded.set(null);
    this.pasteError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.pasteError.set('Load a sheet first.');
      return;
    }
    this.pasting.set(true);
    try {
      const base = `/api/sheets/${encodeURIComponent(sheet)}`;
      const r = await firstValueFrom(
        this.http.post<{ added: number }>(`${base}/paste-claims`, { by, text: this.pasteText() }),
      );
      const claims = await firstValueFrom(this.http.get<Claim[]>(`${base}/claims`));
      if (this.session.sheet() !== sheet) return;
      this.claims.set(claims);
      this.pasteText.set('');
      this.pasteAdded.set(r);
    } catch (err) {
      this.pasteError.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The claims could not be added.',
      );
    } finally {
      this.pasting.set(false);
    }
  }
}

/** n / d (d > 0) rounded half to even to a whole number. */
function divHalfEven(n: number, d: number): number {
  const q = Math.floor(n / d);
  const r = n - q * d;
  if (r * 2 > d || (r * 2 === d && q % 2 !== 0)) return q + 1;
  return q;
}

/** The sum of the figures, leaving out the single highest and the single lowest when there are three or more. */
/** A consolidated member's figures in cents. */
function memberCents(m: ConsolidatedMember): {
  names: string[];
  due: number | null;
  overdue: number;
  settled: number;
  open: number;
  cut: number;
} {
  return {
    names: m.names,
    due: m.due === null ? null : cents(m.due),
    overdue: cents(m.overdue),
    settled: cents(m.settled ?? '0.00'),
    open: cents(m.open ?? '0.00'),
    cut: cents(m.cut ?? '0.00'),
  };
}

/** How many people there are when those sharing a name or alias (as names are compared) are one. */
function countDistinct(people: string[][]): number {
  const parent = people.map((_, i) => i);
  const find = (i: number): number => (parent[i] === i ? i : (parent[i] = find(parent[i])));
  const byKey = new Map<string, number>();
  people.forEach((names, i) => {
    for (const n of names) {
      const k = nameKey(n);
      if (k === '') continue;
      const j = byKey.get(k);
      if (j === undefined) byKey.set(k, i);
      else parent[find(i)] = find(j);
    }
  });
  return people.filter((_, i) => find(i) === i).length;
}

function trimmedSum(figures: number[]): number {
  const sum = figures.reduce((a, b) => a + b, 0);
  return figures.length >= 3 ? sum - Math.max(...figures) - Math.min(...figures) : sum;
}
