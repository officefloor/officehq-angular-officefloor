import { Component, computed, inject, signal } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Session } from '../../core/session';
import { People } from '../people/people';
import { Delegations } from '../delegations/delegations';
import { Holidays } from '../holidays/holidays';
import { Grades } from '../grades/grades';
import { VoidReasons } from '../void-reasons/void-reasons';
import { Notes } from '../notes/notes';
import { Templates } from '../templates/templates';
import { Pools } from '../pools/pools';
import { Crews } from '../crews/crews';
import { Header } from '../header/header';
import { Periods } from '../periods/periods';
import { Rates } from '../rates/rates';
import { Settings } from '../settings/settings';
import { PolicyVersions } from '../settings/policy-versions';
import { Summary } from '../summary/summary';
import { ClassicSummary } from '../summary/classic-summary';
import { AuditViewer } from '../audit/audit-viewer';
import { ActivityViewer } from '../audit/activity-viewer';
import { TreeSearch } from '../search/tree-search';
import { PlanGenerate } from '../plans/plan-generate';
import { UserLocale } from '../locale/user-locale';
import { Dashboard } from '../dashboard/dashboard';
import { Duplicates } from '../duplicates/duplicates';
import { SnapshotCompare } from '../snapshots/snapshot-compare';
import { SheetCompare } from '../compare/sheet-compare';

// The one screen: sign in by name, then load a sheet by id. Everything else is kept per sheet.
@Component({
  selector: 'app-home',
  imports: [FigurePipe, AuditViewer, ActivityViewer, TreeSearch, Delegations, Holidays, Grades, Header, People, Periods, Rates, Settings, PolicyVersions, Summary, ClassicSummary, VoidReasons, Notes, Templates, Pools, Crews, PlanGenerate, UserLocale, Dashboard, Duplicates, SnapshotCompare, SheetCompare],
  template: `
    @if (session.sheet(); as sheet) {
      <app-header [people]="sheet.people" [user]="session.user()" [crews]="sheet.crews ?? []" [dueTotal]="sheet.dueTotal" [overdueTotal]="sheet.overdueTotal" />
    } @else {
      <app-header [people]="[]" [user]="session.user()" dueTotal="0.00" overdueTotal="0.00" />
    }

    @if (session.user(); as user) {
      <section aria-label="Signed in">
        Signed in as <strong data-testid="current-user">{{ user | figure }}</strong>
        <app-user-locale />
      </section>

      <form aria-label="Load sheet" (submit)="load($event)">
        <label for="sheet-id-input">Sheet id</label>
        <input
          id="sheet-id-input"
          data-testid="sheet-id-input"
          [value]="sheetInput()"
          (input)="sheetInput.set(value($event)); sheetError.set(null)"
        />
        <button type="submit" data-testid="sheet-load" [disabled]="loading()">Load</button>
        @if (sheetError(); as err) {
          <p role="alert" data-testid="sheet-load-error">{{ err | figure }}</p>
        }
      </form>

      @if (session.sheet(); as sheet) {
        <section aria-label="Active sheet">
          Sheet <strong data-testid="sheet-current-id">{{ sheet.id | figure }}</strong>
          — today <strong data-testid="sheet-today">{{ sheet.today | figure }}</strong>
          — archived <strong data-testid="sheet-archived">{{ (sheet.archived ? 'yes' : 'no') | figure }}</strong>
          — parent <strong data-testid="sheet-parent">{{ (sheet.parent ?? '') | figure }}</strong>
          <dl class="consolidated" aria-label="Consolidated over this sheet and its descendants">
            <dt>Consolidated people</dt>
            <dd data-testid="consolidated-people-count">{{ sheet.consolidatedPeopleCount | figure }}</dd>
            <dt>Consolidated due-total</dt>
            <dd data-testid="consolidated-due-total">{{ sheet.consolidatedDueTotal | figure }}</dd>
            <dt>Consolidated overdue-total</dt>
            <dd data-testid="consolidated-overdue-total">{{ sheet.consolidatedOverdueTotal | figure }}</dd>
            <dt>Consolidated settled-total</dt>
            <dd data-testid="consolidated-settled-total">{{ sheet.consolidatedSettledTotal | figure }}</dd>
            <dt>Consolidated open-total</dt>
            <dd data-testid="consolidated-open-total">{{ sheet.consolidatedOpenTotal | figure }}</dd>
            <dt>Consolidated cut total</dt>
            <dd data-testid="consolidated-cut-total">{{ sheet.consolidatedCutTotal | figure }}</dd>
            @for (g of consolidatedGrades(); track g) {
              <dt>Consolidated grade {{ g }} due-total</dt>
              <dd [attr.data-testid]="'consolidated-grade-' + g + '-due-total'">{{ (sheet.consolidatedGradeDueTotals?.[g] ?? '0.00') | figure }}</dd>
            }
            @for (st of consolidatedStatuses; track st) {
              <dt>Consolidated {{ st }} claims</dt>
              <dd [attr.data-testid]="'consolidated-status-' + st + '-count'">{{ (sheet.consolidatedStatusCounts?.[st] ?? 0) | figure }}</dd>
            }
          </dl>
          <button type="button" data-testid="sheet-archive" [disabled]="archiving()" (click)="archive()">
            Archive sheet
          </button>
          <span class="clone">
            <label for="sheet-clone-to">Clone to sheet id</label>
            <input
              id="sheet-clone-to"
              data-testid="sheet-clone-to"
              [value]="cloneTo()"
              (input)="cloneTo.set(value($event)); sheetErr.set(null)"
            />
            <button type="button" data-testid="sheet-clone" [disabled]="cloning()" (click)="cloneSheet()">
              Clone sheet
            </button>
            — last clone made <strong data-testid="sheet-cloned-to">{{ clonedTo() | figure }}</strong>
          </span>
        </section>

        <form aria-label="Sheet today" (submit)="saveToday($event)">
          <label for="sheet-today-input">Today</label>
          <input
            id="sheet-today-input"
            type="date"
            data-testid="sheet-today-input"
            [value]="todayInput()"
            (input)="todayInput.set(value($event)); sheetErr.set(null)"
          />
          <button type="submit" data-testid="sheet-today-save" [disabled]="savingToday()">
            Set today
          </button>
          @if (sheetErr(); as err) {
            <p role="alert" data-testid="sheet-error">{{ err | figure }}</p>
          }
        </form>

        <form aria-label="As of" (submit)="setAsOf($event)">
          <label for="asof-date">As of</label>
          <input
            id="asof-date"
            type="date"
            data-testid="asof-date"
            [value]="asOfInput()"
            (input)="asOfInput.set(value($event)); asOfErr.set(null)"
          />
          <button type="submit" data-testid="asof-set" [disabled]="settingAsOf()">Show as of</button>
          <button type="button" data-testid="asof-clear" [disabled]="settingAsOf()" (click)="clearAsOf()">
            Clear as of
          </button>
          — showing as of <strong data-testid="sheet-asof">{{ (session.asOf() ?? '') | figure }}</strong>
          @if (asOfErr(); as err) {
            <p role="alert" data-testid="asof-error">{{ err | figure }}</p>
          }
        </form>

        <form aria-label="Preview date" (submit)="setPreview($event)">
          <label for="preview-date">Preview as if today were</label>
          <input
            id="preview-date"
            type="date"
            data-testid="preview-date"
            [value]="previewInput()"
            (input)="previewInput.set(value($event)); previewErr.set(null)"
          />
          <button type="submit" data-testid="preview-set" [disabled]="settingPreview()">Preview</button>
          <button type="button" data-testid="preview-clear" [disabled]="settingPreview()" (click)="clearPreview()">
            Clear preview
          </button>
          — previewing <strong data-testid="sheet-preview">{{ (session.preview() ?? '') | figure }}</strong>
          @if (previewErr(); as err) {
            <p role="alert" data-testid="preview-error">{{ err | figure }}</p>
          }
        </form>

        <app-rates [sheetId]="sheet.id" [rates]="sheet.rates" [rateList]="sheet.rateList" [today]="session.preview() ?? sheet.today" [rateCalendar]="sheet.rateCalendar ?? []" />

        <app-settings [sheetId]="sheet.id" [roles]="sheet.roles" [clerkLimit]="sheet.clerkLimit" [floor]="sheet.floor" [terms]="sheet.terms" [gradeTerms]="sheet.gradeTerms" [gradeGrace]="sheet.gradeGrace" [gradeProofThreshold]="sheet.gradeProofThreshold ?? {}" [gradeClerkLimit]="sheet.gradeClerkLimit ?? {}" [latePct]="sheet.latePct" [policyDate]="sheet.policyDate" [rounding]="sheet.rounding ?? null" [periodNumberingFrom]="sheet.periodNumberingFrom" [cap]="sheet.cap" [proofThreshold]="sheet.proofThreshold" [noteThreshold]="sheet.noteThreshold" [reviewThreshold]="sheet.reviewThreshold ?? null" [permissions]="sheet.permissions" [graceDays]="sheet.graceDays" [escalateAfter]="sheet.escalateAfter ?? null" [scoreMid]="sheet.scoreMid ?? null" [scoreHigh]="sheet.scoreHigh ?? null" [scoreLog]="sheet.scoreLog ?? ''" [reviewSla]="sheet.reviewSla ?? null" [pendingSla]="sheet.pendingSla ?? null" [maxOpen]="sheet.maxOpen ?? null" [entryDate]="sheet.entryDate" [pot]="sheet.pot" [alertThreshold]="sheet.alertThreshold ?? null" [parent]="sheet.parent" [fiscalStartMonth]="sheet.fiscalStartMonth" [proofKinds]="sheet.proofKinds ?? ''" [defaultGrade]="sheet.defaultGrade ?? ''" [policyVersion]="sheet.policyVersion ?? 0" />
        <app-policy-versions [sheetId]="sheet.id" [versions]="sheet.policyVersions ?? []" />

        <app-delegations [sheetId]="sheet.id" [delegations]="sheet.delegations" />

        <app-holidays [sheetId]="sheet.id" [holidays]="sheet.holidays" />
        <app-grades [sheetId]="sheet.id" [retired]="sheet.retiredGrades ?? []" />

        <app-void-reasons [sheetId]="sheet.id" [reasons]="sheet.voidReasons ?? []" />

        <app-notes [sheetId]="sheet.id" [notes]="sheet.notes ?? []" />

        <app-templates [sheetId]="sheet.id" [templates]="sheet.templates ?? []" />

        <app-pools [sheetId]="sheet.id" [pools]="sheet.pools ?? []" [people]="sheet.people" />

        <app-crews [sheetId]="sheet.id" [crews]="sheet.crews ?? []" [people]="sheet.people" />

        <app-periods [sheetId]="sheet.id" [periods]="sheet.periods" />

        <app-plan-generate [sheetId]="sheet.id" />

        <app-dashboard [sheet]="sheet" [user]="session.user()" />

        <app-summary [people]="sheet.people" [periods]="sheet.periods" [voidReasons]="sheet.voidReasons ?? []" />
        <app-classic-summary [periods]="sheet.periods" [dueTotal]="sheet.classicDueTotal" />

        <app-people
          [sheetId]="sheet.id"
          [people]="sheet.people"
          [claimedTotal]="sheet.claimedTotal"
          [dueTotal]="sheet.dueTotal"
          [overdueCount]="sheet.overdueCount"
          [overdueTotal]="sheet.overdueTotal"
          [settledTotal]="sheet.settledTotal"
          [openTotal]="sheet.openTotal"
          [cutTotal]="sheet.cutTotal"
          [aged0to30]="sheet.aged0to30"
          [aged31to60]="sheet.aged31to60"
          [aged61]="sheet.aged61"
          [tagDues]="sheet.tagDues ?? []"
          [monthDues]="sheet.monthDues ?? []"
        />

        <app-duplicates [people]="sheet.people" />
        <app-snapshot-compare [people]="sheet.people" />
        <app-sheet-compare [sheetId]="sheet.id" />

        <app-tree-search [sheetId]="sheet.id" />

        <app-audit-viewer [sheetId]="sheet.id" />

        <app-activity-viewer [sheetId]="sheet.id" />
      } @else {
        <p data-testid="sheet-none">No sheet loaded.</p>
      }
    } @else {
      <form aria-label="Sign in" (submit)="signIn($event)">
        <label for="signin-name">Name</label>
        <input
          id="signin-name"
          data-testid="signin-name"
          [value]="nameInput()"
          (input)="nameInput.set(value($event)); signinError.set(null)"
        />
        <button type="submit" data-testid="signin-submit">Sign in</button>
        @if (signinError(); as err) {
          <p role="alert" data-testid="signin-error">{{ err | figure }}</p>
        }
      </form>
    }
  `,
})
export class Home {
  /** The sheet's grades, then any other grade the consolidated figures carry. */
  protected readonly consolidatedGrades = computed(() => [
    ...new Set([...this.session.grades(), ...Object.keys(this.session.sheet()?.consolidatedGradeDueTotals ?? {})]),
  ]);
  protected readonly consolidatedStatuses = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'] as const;
  protected readonly session = inject(Session);
  protected readonly nameInput = signal('');
  protected readonly signinError = signal<string | null>(null);
  protected readonly sheetInput = signal('');
  protected readonly sheetError = signal<string | null>(null);
  protected readonly loading = signal(false);
  protected readonly todayInput = signal('');
  protected readonly sheetErr = signal<string | null>(null);
  protected readonly savingToday = signal(false);
  protected readonly archiving = signal(false);
  protected readonly cloneTo = signal('');
  protected readonly clonedTo = signal('');
  protected readonly cloning = signal(false);
  protected readonly asOfInput = signal('');
  protected readonly asOfErr = signal<string | null>(null);
  protected readonly settingAsOf = signal(false);
  protected readonly previewInput = signal('');
  protected readonly previewErr = signal<string | null>(null);
  protected readonly settingPreview = signal(false);

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected signIn(e: Event): void {
    e.preventDefault();
    this.signinError.set(this.session.signIn(this.nameInput()));
  }

  protected async load(e: Event): Promise<void> {
    e.preventDefault();
    this.sheetError.set(null);
    this.loading.set(true);
    try {
      this.sheetError.set(await this.session.loadSheet(this.sheetInput()));
      this.sheetErr.set(null);
    } finally {
      this.loading.set(false);
    }
  }

  protected async saveToday(e: Event): Promise<void> {
    e.preventDefault();
    if (this.savingToday()) return;
    this.sheetErr.set(null);
    this.savingToday.set(true);
    try {
      this.sheetErr.set(await this.session.setToday(this.todayInput()));
    } finally {
      this.savingToday.set(false);
    }
  }

  protected async setAsOf(e: Event): Promise<void> {
    e.preventDefault();
    if (this.settingAsOf()) return;
    this.asOfErr.set(null);
    this.settingAsOf.set(true);
    try {
      this.asOfErr.set(await this.session.setAsOf(this.asOfInput()));
    } finally {
      this.settingAsOf.set(false);
    }
  }

  protected async clearAsOf(): Promise<void> {
    if (this.settingAsOf()) return;
    this.asOfErr.set(null);
    this.settingAsOf.set(true);
    try {
      this.asOfErr.set(await this.session.clearAsOf());
    } finally {
      this.settingAsOf.set(false);
    }
  }

  protected async setPreview(e: Event): Promise<void> {
    e.preventDefault();
    if (this.settingPreview()) return;
    this.previewErr.set(null);
    this.settingPreview.set(true);
    try {
      this.previewErr.set(await this.session.setPreview(this.previewInput()));
    } finally {
      this.settingPreview.set(false);
    }
  }

  protected async clearPreview(): Promise<void> {
    if (this.settingPreview()) return;
    this.previewErr.set(null);
    this.settingPreview.set(true);
    try {
      this.previewErr.set(await this.session.clearPreview());
    } finally {
      this.settingPreview.set(false);
    }
  }

  protected async archive(): Promise<void> {
    if (this.archiving()) return;
    this.sheetErr.set(null);
    this.archiving.set(true);
    try {
      this.sheetErr.set(await this.session.archive());
    } finally {
      this.archiving.set(false);
    }
  }

  protected async cloneSheet(): Promise<void> {
    if (this.cloning()) return;
    this.sheetErr.set(null);
    this.clonedTo.set('');
    this.cloning.set(true);
    try {
      const to = this.cloneTo().trim();
      const err = await this.session.cloneSheet(to);
      this.sheetErr.set(err);
      if (!err) this.clonedTo.set(to);
    } finally {
      this.cloning.set(false);
    }
  }
}
