import { HttpErrorResponse } from '@angular/common/http';
import { Component, ElementRef, WritableSignal, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { UserColumns } from '../../core/columns';
import { FigurePipe } from '../../core/locale';
import { Claim, ClaimAction, Claims, tagsOf } from './claims.service';
import { Periods } from '../periods/periods.service';
import { CLAIM_AMOUNT_PATTERN, RATE_PATTERN, toCents } from './money';
import { GradeHistory } from '../people/grades';
import { People } from '../people/people.service';
import { Settings } from '../settings/settings.service';
import { ClaimTimeline } from './claim-timeline';

// A person's claims: their claimed total, a form that adds a claim or edits the one opened, and
// the claims, newest first.
@Component({
  selector: 'app-person-claims',
  imports: [FigurePipe, ClaimTimeline],
  host: { '(document:pointerdown)': 'onPagePress($event)' },
  template: `
    @if (show()('claimed')) {<p>Claimed <strong data-testid="person-claimed">{{ claims.claimed(personId()) | fig }}</strong></p>}
    @if (show()('due-total')) {<p>Due total <strong data-testid="person-due-total">{{ claims.dueTotal(personId(), personGrades()) | fig }}</strong></p>}
    <p>
      Settled total <strong data-testid="person-settled-total">{{ claims.settledTotal(personId(), personGrades()) | fig }}</strong>,
      open total <strong data-testid="person-open-total">{{ claims.openTotal(personId(), personGrades()) | fig }}</strong>
    </p>
    <p>
      Open claims <strong data-testid="person-claims-OPEN-count">{{ claims.statusCount(personId(), 'OPEN') }}</strong>,
      settled claims <strong data-testid="person-claims-SETTLED-count">{{ claims.statusCount(personId(), 'SETTLED') }}</strong>
    </p>
    <ul aria-label="Due total by period">
      @for (period of periods.list(); track period.name) {
        <li>
          {{ period.name }}:
          <strong [attr.data-testid]="'person-period-' + period.name + '-due-total'">{{
            claims.shownPersonPeriodDueTotal(period, { id: personId(), grades: personGrades() }) | fig
          }}</strong>, carried
          <strong [attr.data-testid]="'person-period-' + period.name + '-carried'">{{
            claims.personPeriodCarried(period, periods.list(), { id: personId(), grades: personGrades() }) | fig
          }}</strong>
        </li>
      }
    </ul>
    @if (show()('excess')) {<p>Excess over the cap <strong data-testid="person-excess">{{ claims.excess(personId(), personGrades()) | fig }}</strong></p>}
    <p>Score <strong data-testid="person-score">{{ claims.score(personId(), personGrades()) }}</strong>,
      band <strong data-testid="person-band">{{ band() }}</strong></p>
    <p>
      Overdue @if (show()('overdue-count')) {<strong data-testid="person-overdue-count">{{ claims.overdueCount(personId(), personGrades()) }}</strong>}
      totalling @if (show()('overdue-total')) {<strong data-testid="person-overdue-total">{{ claims.overdueTotal(personId(), personGrades()) | fig }}</strong>}
    </p>
    @let ages = claims.aged(personId(), personGrades());
    <p>
      Open due by age: 0–30 days <strong data-testid="person-aged-0-30">{{ ages.d0to30 | fig }}</strong>,
      31–60 days <strong data-testid="person-aged-31-60">{{ ages.d31to60 | fig }}</strong>,
      61+ days <strong data-testid="person-aged-61">{{ ages.d61 | fig }}</strong>
    </p>
    <form (submit)="submit($event)" [attr.aria-label]="formLabel()">
      <label [for]="fid('amount')">Amount</label>
      <input
        [id]="fid('amount')"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="onField($event, amount)"
      />
      <label [for]="fid('date')">Date</label>
      <input
        [id]="fid('date')"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="onField($event, date)"
      />
      <label [for]="fid('note')">Note</label>
      <input [id]="fid('note')" data-testid="claim-form-note" [value]="note()" (input)="onField($event, note)" />
      <label [for]="fid('ref')">Reference</label>
      <input [id]="fid('ref')" data-testid="claim-form-ref" [value]="ref()" (input)="onField($event, ref)" />
      <label [for]="fid('tags')">Tags (comma separated)</label>
      <input [id]="fid('tags')" data-testid="claim-form-tags" [value]="tags()" (input)="onField($event, tags)" />
      <label [for]="fid('corrects')">Corrects claim number</label>
      <input
        [id]="fid('corrects')"
        data-testid="claim-form-corrects"
        inputmode="numeric"
        [value]="corrects()"
        (input)="onField($event, corrects)"
      />
      <button type="submit" data-testid="claim-form-submit" [disabled]="busy()">
        {{ editingId() === null ? 'Add claim' : 'Save claim' }}
      </button>
      @if (error(); as err) {
        <p role="alert" data-testid="claim-form-error">{{ err }}</p>
      }
    </form>
    <div role="group" [attr.aria-label]="'Add a claim from a template for ' + personName()">
      <label [for]="fid('template')">Template</label>
      <select [id]="fid('template')" data-testid="claim-template-select" (change)="onTemplate($event)">
        <option value="" [selected]="template() === ''">(choose a template)</option>
        @for (t of settings.templates(); track t.name) {
          <option [value]="t.name" [selected]="template() === t.name">{{ t.name }}</option>
        }
      </select>
      <button type="button" data-testid="claim-template-add" [disabled]="busy()" (click)="addFromTemplate()">
        Add claim from template
      </button>
    </div>
    <ul [attr.aria-label]="'Claims of ' + personName()">
      @for (c of list(); track c.id) {
        <li [attr.data-testid]="'claim-row-' + c.id">
          <input
            type="checkbox"
            data-testid="claim-select"
            [checked]="claims.selected().has(c.id)"
            (change)="onSelect($event, c)"
            [attr.aria-label]="'Select claim ' + c.amount + ' on ' + c.date + ' of ' + personName()"
          />
          <span class="claim-number" aria-label="Claim number" data-testid="claim-number">{{ c.number ?? '' }}</span>
          <span data-testid="claim-amount">{{ c.amount | fig }}</span>
          on <span data-testid="claim-date">{{ c.date }}</span>
          — policy <span data-testid="claim-policy">{{ settings.policyVersionOn(c.date) }}</span>
          — period <span data-testid="claim-period">{{ periods.of(c.dueBy)?.name ?? '' }}</span>
          <span data-testid="claim-note">{{ c.note }}</span>
          — ref <span data-testid="claim-ref">{{ c.ref ?? '' }}</span>
          — tags <span data-testid="claim-tags">{{ shownTags(c) }}</span>
          — corrects <span data-testid="claim-corrects">{{ c.corrects ?? '' }}</span>
          — due <span data-testid="claim-due">{{ claims.due(c, personGrades()) | fig }}</span>
          — due by <span data-testid="claim-due-by">{{ claims.dueBy(c) }}</span>
          — overdue <span data-testid="claim-overdue">{{ claims.overdue(c, personGrades()) ? 'yes' : 'no' }}</span>
          — deferred <span data-testid="claim-deferred">{{ claims.deferred(c) ? 'yes' : 'no' }}</span>
          until <span data-testid="claim-deferred-until">{{ claims.deferredUntil(c) }}</span>
          — stated <span data-testid="claim-stated">{{ c.stated ? 'yes' : 'no' }}</span>
          — proofs <span data-testid="claim-proofs">{{ c.proofs ?? 0 }}</span>
          (receipts <span data-testid="claim-proofs-receipt">{{ (c.proofs ?? 0) - (c.photoProofs ?? 0) }}</span>,
          photos <span data-testid="claim-proofs-photo">{{ c.photoProofs ?? 0 }}</span>)
          — <span data-testid="claim-status">{{ c.status }}</span>
          — batch <span data-testid="claim-batch">{{ c.batch ?? '' }}</span>
          — opened by <span data-testid="claim-opened-by">{{ c.openedBy ?? '' }}</span>
          — late entry <span data-testid="claim-late-entry">{{ c.lateEntry ? 'yes' : 'no' }}</span>
          — review late <span data-testid="claim-review-late">{{ claims.reviewLate(c) ? 'yes' : 'no' }}</span>
          — pending late <span data-testid="claim-pending-late">{{ claims.pendingLate(c) ? 'yes' : 'no' }}</span>
          — split from <span data-testid="claim-split-from">{{ c.splitFrom ?? '' }}</span>
          — reminded <span data-testid="claim-reminded">{{ c.reminded ?? '' }}</span>
          — waived <span data-testid="claim-waived">{{ c.waived ? 'yes' : 'no' }}</span>
          — held <span data-testid="claim-held">{{ c.held ? 'yes' : 'no' }}</span>
          — shared with <span data-testid="claim-shares">{{ shownShares(c) }}</span>
          — review assigned to <span data-testid="claim-review-assigned">{{ c.reviewAssigned ?? '' }}</span>
          <ol class="claim-log" aria-label="Status log">
            @for (line of c.log ?? []; track $index) {
              <li data-testid="claim-log-line">{{ line }}</li>
            }
          </ol>
          <ol class="claim-comments" aria-label="Comments">
            @for (line of c.comments ?? []; track $index) {
              <li data-testid="claim-comments-line">{{ line }}</li>
            }
          </ol>
          <ol class="claim-lines" aria-label="Lines">
            @for (line of c.lines ?? []; track $index) {
              <li data-testid="claim-lines-line">{{ line }}</li>
            }
          </ol>
          <app-claim-timeline [claimId]="c.id" [label]="'claim ' + c.amount + ' on ' + c.date" />
          <label [for]="'claim-line-label-' + c.id">Line label</label>
          <input
            [id]="'claim-line-label-' + c.id"
            data-testid="claim-line-label"
            [value]="lineFields()[c.id]?.label ?? ''"
            (input)="onLineField($event, c, 'label')"
          />
          <label [for]="'claim-line-qty-' + c.id">Quantity</label>
          <input
            [id]="'claim-line-qty-' + c.id"
            data-testid="claim-line-qty"
            inputmode="numeric"
            [value]="lineFields()[c.id]?.qty ?? ''"
            (input)="onLineField($event, c, 'qty')"
          />
          <label [for]="'claim-line-unit-' + c.id">Unit amount</label>
          <input
            [id]="'claim-line-unit-' + c.id"
            data-testid="claim-line-unit"
            inputmode="decimal"
            [value]="lineFields()[c.id]?.unit ?? ''"
            (input)="onLineField($event, c, 'unit')"
          />
          <button type="button" data-testid="claim-line-add" (click)="addLine(c)">
            Add line<span class="visually-hidden"> to claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-share-select-' + c.id">Share with<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span></label>
          <select
            [id]="'claim-share-select-' + c.id"
            data-testid="claim-share-select"
            (change)="onShareWith($event, c)"
          >
            <option value="" [selected]="!shareWith()[c.id]">Pick a person</option>
            @for (p of people.list(); track p.id) {
              <option [value]="p.id" [selected]="shareWith()[c.id] === p.id">{{ p.name }}</option>
            }
          </select>
          <label [for]="'claim-share-pct-' + c.id">Share percent<span class="visually-hidden"> of claim {{ c.amount }} on {{ c.date }}</span></label>
          <input
            [id]="'claim-share-pct-' + c.id"
            data-testid="claim-share-pct"
            inputmode="decimal"
            [value]="sharePcts()[c.id] ?? ''"
            (input)="onSharePct($event, c)"
          />
          <button type="button" data-testid="claim-share-add" (click)="share(c)">
            Share<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-comment-text-' + c.id">Comment</label>
          <input
            [id]="'claim-comment-text-' + c.id"
            data-testid="claim-comment-text"
            [value]="commentTexts()[c.id] ?? ''"
            (input)="onCommentText($event, c)"
          />
          <button type="button" data-testid="claim-comment-add" (click)="addComment(c)">
            Add comment<span class="visually-hidden"> to claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-settle-date-' + c.id">Settle as of<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span></label>
          <input
            [id]="'claim-settle-date-' + c.id"
            type="date"
            data-testid="claim-settle-date"
            [value]="settleDates()[c.id] ?? ''"
            (input)="onSettleDate($event, c)"
          />
          @for (a of actions; track a.action) {
            <button type="button" [attr.data-testid]="'claim-' + a.action" (click)="act(c, a.action)">
              {{ a.label }}<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span>
            </button>
          }
          <button type="button" data-testid="claim-hold" (click)="hold(c)" [attr.aria-pressed]="!!c.held">
            {{ c.held ? 'Release' : 'Hold' }}<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-review-user-' + c.id">Assign review to<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span></label>
          <input
            [id]="'claim-review-user-' + c.id"
            data-testid="claim-review-user"
            [value]="reviewUsers()[c.id] ?? ''"
            (input)="onReviewUser($event, c)"
          />
          <button type="button" data-testid="claim-review-assign" (click)="assignReview(c)">
            Assign review<span class="visually-hidden"> of claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <button type="button" data-testid="claim-waive" (click)="waive(c)">
            Waive late charge<span class="visually-hidden"> of claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <button type="button" data-testid="claim-remind" (click)="remind(c)">
            Remind<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-proof-kind-' + c.id">Proof kind<span class="visually-hidden"> for claim {{ c.amount }} on {{ c.date }}</span></label>
          <select
            [id]="'claim-proof-kind-' + c.id"
            data-testid="claim-proof-kind"
            [value]="proofKinds()[c.id] ?? ''"
            (change)="onProofKind(c, $event)"
          >
            <option value="">(receipt)</option>
            <option value="receipt">receipt</option>
            <option value="photo">photo</option>
          </select>
          <button type="button" data-testid="claim-proof" (click)="addProof(c)">
            Add proof<span class="visually-hidden"> to claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <button type="button" data-testid="claim-resettle" (click)="resettle(c)">
            Re-settle<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          @if (settings.voidReasons().length > 0) {
            <label [for]="'claim-void-reason-' + c.id">Void reason</label>
            <select
              [id]="'claim-void-reason-' + c.id"
              data-testid="claim-void-reason"
              [value]="voidReasons()[c.id] ?? ''"
              (change)="onVoidReason($event, c)"
            >
              <option value="">(choose a reason)</option>
              @for (r of settings.voidReasons(); track r) {
                <option [value]="r" [selected]="voidReasons()[c.id] === r">{{ r }}</option>
              }
            </select>
          }
          <label [for]="'claim-reject-reason-' + c.id">Reject reason</label>
          <input
            [id]="'claim-reject-reason-' + c.id"
            data-testid="claim-reject-reason"
            [value]="rejectReasons()[c.id] ?? ''"
            (input)="onReason($event, c)"
          />
          <label [for]="'claim-defer-date-' + c.id">Defer until</label>
          <input
            [id]="'claim-defer-date-' + c.id"
            type="date"
            data-testid="claim-defer-date"
            [value]="deferDates()[c.id] ?? ''"
            (input)="onDeferDate($event, c)"
          />
          <button type="button" data-testid="claim-defer" (click)="defer(c)">
            Defer<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-date-new-' + c.id">New date</label>
          <input
            [id]="'claim-date-new-' + c.id"
            type="date"
            data-testid="claim-date-new"
            [value]="redates()[c.id] ?? ''"
            (input)="onRedate($event, c)"
          />
          <button type="button" data-testid="claim-redate" (click)="redate(c)">
            Re-date<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-due-by-new-' + c.id">New due-by</label>
          <input
            [id]="'claim-due-by-new-' + c.id"
            type="date"
            data-testid="claim-due-by-new"
            [value]="dueBys()[c.id] ?? ''"
            (input)="onDueBy($event, c)"
          />
          <button type="button" data-testid="claim-set-due-by" (click)="setDueBy(c)">
            Set due-by<span class="visually-hidden"> of claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-split-amount-' + c.id">Split off amount</label>
          <input
            [id]="'claim-split-amount-' + c.id"
            data-testid="claim-split-amount"
            inputmode="decimal"
            [value]="splitAmounts()[c.id] ?? ''"
            (input)="onSplitAmount($event, c)"
          />
          <button type="button" data-testid="claim-split" (click)="split(c)">
            Split<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-settle-part-amount-' + c.id">Part-settle amount</label>
          <input
            [id]="'claim-settle-part-amount-' + c.id"
            data-testid="claim-settle-part-amount"
            inputmode="decimal"
            [value]="settlePartAmounts()[c.id] ?? ''"
            (input)="onSettlePartAmount($event, c)"
          />
          <button type="button" data-testid="claim-settle-part" (click)="settlePart(c)">
            Part-settle<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-reassign-to-' + c.id">Move to</label>
          <select
            [id]="'claim-reassign-to-' + c.id"
            data-testid="claim-reassign-to"
            (change)="onReassignTo($event, c)"
          >
            <option value="" [selected]="!reassignTo()[c.id]">Pick a person</option>
            @for (p of others(); track p.id) {
              <option [value]="p.id" [selected]="reassignTo()[c.id] === p.id">{{ p.name }}</option>
            }
          </select>
          <button type="button" data-testid="claim-reassign" (click)="reassign(c)">
            Move<span class="visually-hidden"> claim {{ c.amount }} on {{ c.date }} to another person</span>
          </button>
          @if (actionError()?.id === c.id) {
            <span role="alert" data-testid="claim-error">{{ actionError()?.message }}</span>
          }
          <button type="button" data-testid="claim-edit" (click)="open(c)">
            Edit claim<span class="visually-hidden"> {{ c.amount }} on {{ c.date }}</span>
          </button>
          <label [for]="'claim-inline-amount-' + c.id">Amount</label>
          <input
            [id]="'claim-inline-amount-' + c.id"
            data-testid="claim-inline-amount"
            inputmode="decimal"
            [value]="inlineAmounts()[c.id] ?? ''"
            (input)="onInlineAmount($event, c)"
          />
          <button type="button" data-testid="claim-inline-save" (click)="saveInline(c)">
            Save amount<span class="visually-hidden"> of claim {{ c.amount }} on {{ c.date }}</span>
          </button>
          @if (editingId() === c.id) {
            <button type="button" data-testid="claim-cancel" (click)="cancel()">Cancel</button>
          }
        </li>
      }
    </ul>
  `,
  styles: `
    .visually-hidden {
      position: absolute;
      width: 1px;
      height: 1px;
      overflow: hidden;
      clip: rect(0 0 0 0);
      white-space: nowrap;
    }
  `,
})
export class PersonClaims {
  protected readonly claims = inject(Claims);
  /** Whether the signed-in user's screen shows a people-list column. */
  protected readonly show = inject(UserColumns).shown;
  protected readonly periods = inject(Periods);
  readonly personId = input.required<number>();
  readonly personName = input.required<string>();
  /** The person's recorded grades: a claim uses the one in force on its date. */
  readonly personGrades = input.required<GradeHistory>();

  protected readonly people = inject(People);
  /** Everyone else on the sheet: the people a claim could be moved to. */
  protected readonly others = computed(() => this.people.list().filter((p) => p.id !== this.personId()));
  /** The person picked to move each claim to, by claim id. */
  protected readonly reassignTo = signal<Readonly<Record<number, number>>>({});
  protected readonly list = computed(() => this.claims.byPerson().get(this.personId()) ?? []);
  /** The person's score band: HIGH at or above the high threshold, MID at or above the mid one, else LOW; blank while either is unset. */
  protected readonly band = computed(() => {
    const mid = this.settings.scoreMid();
    const high = this.settings.scoreHigh();
    if (mid === null || high === null) return '';
    const score = Number(this.claims.score(this.personId(), this.personGrades()));
    if (score >= Number(high)) return 'HIGH';
    if (score >= Number(mid)) return 'MID';
    return 'LOW';
  });
  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly ref = signal('');
  protected readonly tags = signal('');
  protected readonly editingId = signal<number | null>(null);
  /** The template chosen in this person's template select (its name; '' for none). */
  protected readonly template = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  /** The claims whose status change has been sent and not yet answered. */
  private readonly acting = new Set<number>();
  protected readonly actionError = signal<{ id: number; message: string } | null>(null);
  protected readonly actions: readonly { action: ClaimAction; label: string }[] = [
    { action: 'open', label: 'Open' },
    { action: 'settle', label: 'Settle' },
    { action: 'void', label: 'Void' },
    { action: 'review', label: 'Review' },
    { action: 'approve', label: 'Approve' },
    { action: 'reject', label: 'Reject' },
    { action: 'delete', label: 'Delete' },
    { action: 'restore', label: 'Restore' },
  ];
  /** The amount typed into each claim's own amount entry, by claim id. */
  protected readonly inlineAmounts = signal<Readonly<Record<number, string>>>({});
  /** The date typed to defer each claim until, by claim id. */
  protected readonly deferDates = signal<Readonly<Record<number, string>>>({});
  /** The date typed to settle each claim as of (blank: as it stands now), by claim id. */
  protected readonly settleDates = signal<Readonly<Record<number, string>>>({});
  /** The reason chosen from the sheet's list for voiding each claim, by claim id. */
  protected readonly voidReasons = signal<Readonly<Record<number, string>>>({});
  protected readonly settings = inject(Settings);
  /** The reason typed for rejecting each PENDING claim, by claim id. */
  protected readonly rejectReasons = signal<Readonly<Record<number, string>>>({});
  protected readonly formLabel = computed(
    () => (this.editingId() === null ? 'Add a claim for ' : 'Edit a claim of ') + this.personName(),
  );

  private readonly session = inject(Session);

  constructor() {
    // An editor this user left open (its claim is still locked to them) is open again once the sheet is re-loaded.
    let restored = false;
    effect(() => {
      const list = this.list();
      const user = this.session.user();
      if (restored || list.length === 0) return;
      restored = true;
      const held = list.find((c) => c.status === 'DRAFT' && c.lockedBy !== null && c.lockedBy === user);
      if (held) untracked(() => this.fill(held));
    });
    // A change of the sheet's today releases every editor's lock: the editor closes.
    let today: string | undefined;
    effect(() => {
      const now = this.session.sheet()?.today;
      if (today !== undefined && now !== today && untracked(() => this.editingId()) !== null) {
        untracked(() => this.reset());
      }
      today = now;
    });
  }

  protected fid(field: string): string {
    return `claim-form-${field}-${this.personId()}`;
  }

  protected onField(e: Event, field: WritableSignal<string>): void {
    const refused = this.refusedSave;
    this.refusedSave = null;
    if (refused !== null && this.editingId() === refused) {
      // the store refused the editor's save: changing the form starts a new claim, and the claim is let go
      this.editingId.set(null);
      this.claims.unlock(refused).catch(() => undefined);
    }
    field.set((e.target as HTMLInputElement).value);
    this.typed.add(field);
    this.error.set(null);
  }

  protected onSelect(e: Event, c: Claim): void {
    this.claims.select(c.id, (e.target as HTMLInputElement).checked);
  }

  protected onReason(e: Event, c: Claim): void {
    const value = (e.target as HTMLInputElement).value;
    this.rejectReasons.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected onVoidReason(e: Event, c: Claim): void {
    const value = (e.target as HTMLSelectElement).value;
    this.voidReasons.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected onReassignTo(e: Event, c: Claim): void {
    const value = (e.target as HTMLSelectElement).value;
    this.reassignTo.update((r) => {
      const next = { ...r };
      if (value) next[c.id] = Number(value);
      else delete next[c.id];
      return next;
    });
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected async reassign(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.actionError.set(null);
    const to = this.reassignTo()[c.id];
    if (to === undefined) {
      this.actionError.set({ id: c.id, message: 'Pick the person to move the claim to.' });
      return;
    }
    this.acting.add(c.id);
    try {
      await this.claims.reassign(c.id, to);
      this.reassignTo.update((r) => {
        const next = { ...r };
        delete next[c.id];
        return next;
      });
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be moved.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  protected onInlineAmount(e: Event, c: Claim): void {
    const value = (e.target as HTMLInputElement).value;
    this.inlineAmounts.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  /** The row's save button: edit the claim's amount alone, under the claim form's rules (the store
   *  refuses a claim that cannot be edited, a locked one, a closed period and a viewer). */
  protected async saveInline(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.actionError.set(null);
    const amount = (this.inlineAmounts()[c.id] ?? '').trim();
    const corrects = c.corrects === null ? '' : String(c.corrects);
    const refuse = (message: string) => this.actionError.set({ id: c.id, message });
    if (!amount) return refuse('Type an amount for the claim.');
    if (!CLAIM_AMOUNT_PATTERN.test(amount)) return refuse('The amount must be a number with up to two decimals.');
    if (amount.startsWith('-') && !corrects) {
      return refuse('A negative amount is a correction: name the number of the settled claim it corrects.');
    }
    this.acting.add(c.id);
    try {
      await this.claims.edit(c.id, { amount, date: c.date, note: c.note, corrects, ref: c.ref ?? '', tags: c.tags ?? '' });
      this.inlineAmounts.update((r) => {
        const next = { ...r };
        delete next[c.id];
        return next;
      });
      // a save releases this user's lock on the claim: an editor open on it closes
      if (this.editingId() === c.id) this.reset();
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      refuse(refusal ?? 'The claim could not be saved.');
    } finally {
      this.acting.delete(c.id);
    }
  }

  protected onSettleDate(e: Event, c: Claim): void {
    const value = (e.target as HTMLInputElement).value;
    this.settleDates.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected onDeferDate(e: Event, c: Claim): void {
    const value = (e.target as HTMLInputElement).value;
    this.deferDates.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected async defer(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.actionError.set(null);
    const until = (this.deferDates()[c.id] ?? '').trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(until)) {
      this.actionError.set({ id: c.id, message: 'Pick the date (yyyy-mm-dd) to defer the claim until.' });
      return;
    }
    this.acting.add(c.id);
    try {
      await this.claims.defer(c.id, until);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be deferred.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** The new date typed for each claim, by claim id. */
  protected readonly redates = signal<Readonly<Record<number, string>>>({});

  protected onRedate(e: Event, c: Claim): void {
    const value = (e.target as HTMLInputElement).value;
    this.redates.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected async redate(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.actionError.set(null);
    const date = (this.redates()[c.id] ?? '').trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.actionError.set({ id: c.id, message: 'Pick the claim\'s new date (yyyy-mm-dd).' });
      return;
    }
    this.acting.add(c.id);
    try {
      await this.claims.redate(c.id, date);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be re-dated.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** The new due-by typed for each claim, by claim id. */
  protected readonly dueBys = signal<Readonly<Record<number, string>>>({});

  protected onDueBy(e: Event, c: Claim): void {
    const value = (e.target as HTMLInputElement).value;
    this.dueBys.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected async setDueBy(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.actionError.set(null);
    const date = (this.dueBys()[c.id] ?? '').trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.actionError.set({ id: c.id, message: 'Pick the claim\'s new due-by (yyyy-mm-dd).' });
      return;
    }
    this.acting.add(c.id);
    try {
      await this.claims.setDueBy(c.id, date);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim\'s due-by could not be set.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** The amount typed to split off each claim, by claim id. */
  protected readonly splitAmounts = signal<Readonly<Record<number, string>>>({});

  protected onSplitAmount(e: Event, c: Claim): void {
    const value = (e.target as HTMLInputElement).value;
    this.splitAmounts.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected async split(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.actionError.set(null);
    const amount = (this.splitAmounts()[c.id] ?? '').trim();
    if (!/^\d{1,13}(\.\d{1,2})?$/.test(amount)) {
      this.actionError.set({ id: c.id, message: 'Type the amount (up to two decimals) to split off the claim.' });
      return;
    }
    this.acting.add(c.id);
    try {
      await this.claims.split(c.id, amount);
      this.splitAmounts.update((r) => ({ ...r, [c.id]: '' }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be split.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** The amount typed to part-settle each claim, by claim id. */
  protected readonly settlePartAmounts = signal<Readonly<Record<number, string>>>({});

  protected onSettlePartAmount(e: Event, c: Claim): void {
    const value = (e.target as HTMLInputElement).value;
    this.settlePartAmounts.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  /** Split the amount off the claim and settle the new claim at once; refused as a whole, changing nothing. */
  protected async settlePart(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.actionError.set(null);
    const amount = (this.settlePartAmounts()[c.id] ?? '').trim();
    if (!/^\d{1,13}(\.\d{1,2})?$/.test(amount)) {
      this.actionError.set({ id: c.id, message: 'Type the amount (up to two decimals) to part-settle the claim.' });
      return;
    }
    this.acting.add(c.id);
    try {
      await this.claims.settlePart(c.id, amount);
      this.settlePartAmounts.update((r) => ({ ...r, [c.id]: '' }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be part-settled.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** The line typed for each claim, by claim id. */
  protected readonly lineFields = signal<Readonly<Record<number, { label: string; qty: string; unit: string }>>>({});

  protected onLineField(event: Event, c: Claim, key: 'label' | 'qty' | 'unit'): void {
    const value = (event.target as HTMLInputElement).value;
    this.lineFields.update((m) => ({
      ...m,
      [c.id]: { ...(m[c.id] ?? { label: '', qty: '', unit: '' }), [key]: value },
    }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected async addLine(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.acting.add(c.id);
    this.actionError.set(null);
    try {
      await this.claims.addLine(c.id, this.lineFields()[c.id] ?? { label: '', qty: '', unit: '' });
      this.lineFields.update((m) => {
        const next = { ...m };
        delete next[c.id];
        return next;
      });
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The line could not be added.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** The holders of a claim's shares as shown: "<name> <share>", comma and space separated. */
  protected shownShares(c: Claim): string {
    const names = new Map(this.people.list().map((p) => [p.id, p.name]));
    return (c.shares ?? []).map((s) => `${names.get(s.personId) ?? s.name} ${s.share}`).join(', ');
  }

  /** The person picked to share each claim with, by claim id. */
  protected readonly shareWith = signal<Readonly<Record<number, number>>>({});
  /** The share percent typed for each claim, by claim id. */
  protected readonly sharePcts = signal<Readonly<Record<number, string>>>({});

  protected onShareWith(e: Event, c: Claim): void {
    const value = (e.target as HTMLSelectElement).value;
    this.shareWith.update((r) => {
      const next = { ...r };
      if (value) next[c.id] = Number(value);
      else delete next[c.id];
      return next;
    });
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected onSharePct(e: Event, c: Claim): void {
    const value = (e.target as HTMLInputElement).value;
    this.sharePcts.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected async share(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.actionError.set(null);
    const to = this.shareWith()[c.id];
    if (to === undefined) {
      this.actionError.set({ id: c.id, message: 'Pick the person to share the claim with.' });
      return;
    }
    const pct = (this.sharePcts()[c.id] ?? '').trim();
    if (!RATE_PATTERN.test(pct) || toCents(pct) <= 0 || toCents(pct) > 10000) {
      this.actionError.set({ id: c.id, message: 'Type a share percent above 0.00 and at most 100.00 (up to two decimals).' });
      return;
    }
    this.acting.add(c.id);
    try {
      await this.claims.share(c.id, to, pct);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be shared.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** The comment typed for each claim, by claim id. */
  protected readonly commentTexts = signal<Readonly<Record<number, string>>>({});

  protected onCommentText(event: Event, c: Claim): void {
    const value = (event.target as HTMLInputElement).value;
    this.commentTexts.update((m) => ({ ...m, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected async addComment(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.acting.add(c.id);
    this.actionError.set(null);
    try {
      await this.claims.addComment(c.id, this.commentTexts()[c.id] ?? '');
      this.commentTexts.update((m) => ({ ...m, [c.id]: '' }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be commented.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  protected async hold(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.acting.add(c.id);
    this.actionError.set(null);
    try {
      await this.claims.hold(c.id);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be held or released.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** The user typed to assign each claim's review to, by claim id. */
  protected readonly reviewUsers = signal<Readonly<Record<number, string>>>({});

  protected onReviewUser(e: Event, c: Claim): void {
    const value = (e.target as HTMLInputElement).value;
    this.reviewUsers.update((r) => ({ ...r, [c.id]: value }));
    if (this.actionError()?.id === c.id) this.actionError.set(null);
  }

  protected async assignReview(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.actionError.set(null);
    const assignee = (this.reviewUsers()[c.id] ?? '').trim();
    if (!assignee) {
      this.actionError.set({ id: c.id, message: 'Type the user to assign the review to.' });
      return;
    }
    this.acting.add(c.id);
    try {
      await this.claims.assignReview(c.id, assignee);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? "The claim's review could not be assigned." });
    } finally {
      this.acting.delete(c.id);
    }
  }

  protected async waive(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.acting.add(c.id);
    this.actionError.set(null);
    try {
      await this.claims.waive(c.id);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? "The claim's late charge could not be waived." });
    } finally {
      this.acting.delete(c.id);
    }
  }

  protected async remind(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.acting.add(c.id);
    this.actionError.set(null);
    try {
      await this.claims.remind(c.id);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be reminded.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** The proof kind chosen for each claim's next proof, by claim id; none chosen: a receipt. */
  protected readonly proofKinds = signal<Record<number, string>>({});

  protected onProofKind(c: Claim, e: Event): void {
    const kind = (e.target as HTMLSelectElement).value;
    this.proofKinds.update((m) => ({ ...m, [c.id]: kind }));
  }

  protected async addProof(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.acting.add(c.id);
    this.actionError.set(null);
    try {
      await this.claims.addProof(c.id, this.proofKinds()[c.id] || undefined);
      this.proofKinds.update((m) => ({ ...m, [c.id]: '' }));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The proof could not be added.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  protected async resettle(c: Claim): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.acting.add(c.id);
    this.actionError.set(null);
    try {
      await this.claims.resettle(c.id);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be re-settled.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  protected async act(c: Claim, action: ClaimAction): Promise<void> {
    if (this.acting.has(c.id)) return; // a second press before the first has answered
    this.acting.add(c.id);
    this.actionError.set(null);
    try {
      if (action === 'reject') {
        const reason = (this.rejectReasons()[c.id] ?? '').trim();
        if (!reason) {
          this.actionError.set({ id: c.id, message: 'Type a reason for rejecting the claim.' });
          return;
        }
        await this.claims.changeStatus(c.id, action, reason);
        this.rejectReasons.update((r) => ({ ...r, [c.id]: '' }));
      } else if (action === 'void' && this.settings.voidReasons().length > 0) {
        const reason = this.voidReasons()[c.id] ?? '';
        if (!this.settings.voidReasons().includes(reason)) {
          this.actionError.set({ id: c.id, message: 'Choose a reason for voiding the claim.' });
          return;
        }
        await this.claims.changeStatus(c.id, action, reason);
        this.voidReasons.update((r) => ({ ...r, [c.id]: '' }));
      } else if (action === 'settle') {
        const on = (this.settleDates()[c.id] ?? '').trim();
        if (on && !/^\d{4}-\d{2}-\d{2}$/.test(on)) {
          this.actionError.set({ id: c.id, message: 'Pick the date (yyyy-mm-dd) to settle the claim as of.' });
          return;
        }
        await this.claims.changeStatus(c.id, action, undefined, undefined, on || undefined);
        this.settleDates.update((r) => ({ ...r, [c.id]: '' }));
      } else {
        await this.claims.changeStatus(c.id, action);
      }
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim status could not be changed.' });
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** The edit button: lock the claim for this user and fill the form with it. A claim that cannot be
   *  edited, one another user's editor holds, or a viewer's press is refused on the claim. */
  protected open(c: Claim): Promise<boolean> {
    if (this.acting.has(c.id)) return this.opening ?? Promise.resolve(false); // a second press before the first has answered
    const opening = this.lockAndFill(c);
    this.opening = opening;
    void opening.finally(() => {
      if (this.opening === opening) this.opening = null;
    });
    return opening;
  }

  /** The edit button's answer, while the store has not given it yet: a submit waits for it. */
  private opening: Promise<boolean> | null = null;
  /** The form fields typed into since the edit button was pressed: the claim's values do not overwrite them. */
  private readonly typed = new Set<WritableSignal<string>>();

  /** The last edit button pressed was refused: the submit that follows it was meant for that editor,
   *  so it saves nothing (and adds nothing) rather than adding the typed values as a new claim. */
  private refusedOpen = false;

  /** The claim whose editor's save the store last refused: the editor stays open showing why, until the form is
   *  changed (the form then adds a claim) or the editor is cancelled. */
  private refusedSave: number | null = null;

  private readonly host = inject(ElementRef<HTMLElement>);

  /** A press anywhere outside these claims is a new action: a refused editor no longer waits for its save. */
  protected onPagePress(e: Event): void {
    if (this.refusedOpen && !(e.target instanceof Node && this.host.nativeElement.contains(e.target))) {
      this.refusedOpen = false;
    }
  }

  private async lockAndFill(c: Claim): Promise<boolean> {
    this.refusedOpen = false;
    this.acting.add(c.id);
    this.actionError.set(null);
    this.typed.clear();
    try {
      await this.claims.lock(c.id);
      const fresh = this.list().find((x) => x.id === c.id) ?? c;
      this.fill(fresh, this.typed);
      return true;
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      if (this.editingId() === c.id) this.reset();
      this.refusedOpen = true;
      this.actionError.set({ id: c.id, message: refusal ?? 'The claim could not be opened for editing.' });
      return false;
    } finally {
      this.acting.delete(c.id);
    }
  }

  /** A claim's tags as shown: sorted, comma and space separated. */
  protected shownTags(c: Claim): string {
    return tagsOf(c).join(', ');
  }

  private fill(c: Claim, keep: ReadonlySet<WritableSignal<string>> = new Set()): void {
    this.refusedSave = null;
    this.editingId.set(c.id);
    const set = (field: WritableSignal<string>, value: string) => {
      if (!keep.has(field)) field.set(value);
    };
    set(this.amount, c.amount);
    set(this.date, c.date);
    set(this.note, c.note);
    set(this.corrects, c.corrects === null ? '' : String(c.corrects));
    set(this.ref, c.ref ?? '');
    set(this.tags, (c.tags ?? '').split(',').filter((t) => t).join(', '));
    this.error.set(null);
  }

  /** The cancel button: close the editor and release the claim's lock. */
  protected cancel(): void {
    this.refusedOpen = false;
    const id = this.editingId();
    this.reset();
    if (id !== null) this.claims.unlock(id).catch(() => undefined);
  }

  protected onTemplate(e: Event): void {
    this.template.set((e.target as HTMLSelectElement).value);
    this.error.set(null);
  }

  /** Add a DRAFT claim from the chosen template: its amount and note now, dated as a claim with no date. */
  protected async addFromTemplate(): Promise<void> {
    if (this.busy()) return;
    this.error.set(null);
    const name = this.template();
    if (!name) {
      this.error.set('Choose a template to add a claim from.');
      return;
    }
    this.busy.set(true);
    try {
      await this.claims.addFromTemplate(this.personId(), name);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.error.set(refusal ?? 'The claim could not be added from the template.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return; // a second submit before the first has answered
    this.error.set(null);
    // an edit button still waiting on its lock: save into that editor once it is open, or not at all
    if (this.opening) {
      this.busy.set(true);
      const opened = await this.opening.finally(() => this.busy.set(false));
      if (!opened) {
        // this submit was the one meant for the refused editor: the next one adds as usual
        this.refusedOpen = false;
        return;
      }
    }
    if (this.refusedOpen && this.editingId() === null) {
      // the refusal already shows on the claim (claim-error); nothing is saved
      this.refusedOpen = false;
      return;
    }
    this.refusedOpen = false;
    const amount = this.amount().trim();
    const date = this.date().trim();
    const note = this.note();
    const corrects = this.corrects().trim();
    const ref = this.ref().trim();
    const tags = this.tags();
    if (!amount) {
      this.error.set('Type an amount for the claim.');
      return;
    }
    if (!CLAIM_AMOUNT_PATTERN.test(amount)) {
      this.error.set('The amount must be a number with up to two decimals.');
      return;
    }
    if (amount.startsWith('-') && !corrects) {
      this.error.set('A negative amount is a correction: name the number of the settled claim it corrects.');
      return;
    }
    if (date && !/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.error.set('Pick a date (yyyy-mm-dd) for the claim.');
      return;
    }
    const id = this.editingId();
    this.refusedSave = null;
    this.busy.set(true);
    try {
      if (id === null) await this.claims.add(this.personId(), { amount, date, note, corrects, ref, tags });
      else await this.claims.edit(id, { amount, date, note, corrects, ref, tags });
      this.reset();
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      if (id !== null && this.editingId() === id) this.refusedSave = id;
      this.error.set(refusal ?? (id === null ? 'The claim could not be added.' : 'The claim could not be saved.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected reset(): void {
    this.refusedSave = null;
    this.editingId.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.corrects.set('');
    this.ref.set('');
    this.tags.set('');
    this.error.set(null);
  }
}
