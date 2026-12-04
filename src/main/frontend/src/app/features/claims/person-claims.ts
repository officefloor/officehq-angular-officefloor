import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { Claim, ClaimAction, ClaimsApi, HoldSpan, countedCents, heldBy, outOfClaimed, formatCents, isDeferred, isPendingLate, isReviewLate, tagList, toCents, validAmount } from './claims-api';
import { GradeFrom, Rate } from '../rates/rates-api';
import { Period, periodOf } from '../periods/periods-api';
import { ClaimSelection } from './claim-selection';
import { VoidReasons } from '../void-reasons/void-reasons-api';
import { ClaimTemplates } from '../templates/templates-api';
import { SharePart, capDate, cappedCents, claimDueCents, excessCents, isOverdue, personAgedCents, personDueCents, personOverdue, personScore, personSplitCents, withSharePart } from './claim-due';

// One person's claims, newest first, with one form to add a claim or edit one of them.
@Component({
  selector: 'app-person-claims',
  template: `
    @if (shows('claimed')) {
      <p>Claimed: <strong data-testid="person-claimed">{{ claimed() }}</strong></p>
    }
    @if (shows('due-total')) {
      <p>Due: <strong data-testid="person-due-total">{{ dueTotal() }}</strong></p>
    }
    <p>Settled: <strong data-testid="person-settled-total">{{ settledTotal() }}</strong></p>
    <p>Score: <strong data-testid="person-score">{{ score() }}</strong></p>
    <p>Band: <strong data-testid="person-band">{{ band() }}</strong></p>
    <p>Open: <strong data-testid="person-open-total">{{ openTotal() }}</strong></p>
    <p>Open claims: <strong data-testid="person-claims-OPEN-count">{{ openCount() }}</strong></p>
    <p>Settled claims: <strong data-testid="person-claims-SETTLED-count">{{ settledCount() }}</strong></p>
    @if (shows('excess')) {
      <p>Excess over the cap: <strong data-testid="person-excess">{{ excess() }}</strong></p>
    }
    @if (shows('overdue-count')) {
      <p>Overdue: <strong data-testid="person-overdue-count">{{ overdue().count }}</strong></p>
    }
    @if (shows('overdue-total')) {
      <p>Overdue total: <strong data-testid="person-overdue-total">{{ overdueTotal() }}</strong></p>
    }
    <p>
      Due by age: 0–30 days <strong data-testid="person-aged-0-30">{{ aged().upTo30 }}</strong>,
      31–60 days <strong data-testid="person-aged-31-60">{{ aged().upTo60 }}</strong>,
      61+ days <strong data-testid="person-aged-61">{{ aged().over60 }}</strong>
    </p>
    <form data-testid="claim-form" (submit)="submit($event)">
      <label [for]="fieldId('amount')">Amount</label>
      <input
        [id]="fieldId('amount')"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="amount.set(asValue($event)); clearErrors()"
      />
      <label [for]="fieldId('date')">Date (yyyy-mm-dd)</label>
      <input
        [id]="fieldId('date')"
        data-testid="claim-form-date"
        placeholder="yyyy-mm-dd"
        [value]="date()"
        (input)="date.set(asValue($event)); clearErrors()"
      />
      <label [for]="fieldId('note')">Note</label>
      <input
        [id]="fieldId('note')"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set(asValue($event)); clearErrors()"
      />
      <label [for]="fieldId('corrects')">Corrects claim no. (for a negative amount)</label>
      <input
        [id]="fieldId('corrects')"
        data-testid="claim-form-corrects"
        inputmode="numeric"
        [value]="corrects()"
        (input)="corrects.set(asValue($event)); clearErrors()"
      />
      <label [for]="fieldId('ref')">External reference</label>
      <input
        [id]="fieldId('ref')"
        data-testid="claim-form-ref"
        [value]="ref()"
        (input)="ref.set(asValue($event)); clearErrors()"
      />
      <label [for]="fieldId('tags')">Tags (comma separated)</label>
      <input
        [id]="fieldId('tags')"
        data-testid="claim-form-tags"
        [value]="tags()"
        (input)="tags.set(asValue($event)); clearErrors()"
      />
      <button type="submit" data-testid="claim-form-submit">
        {{ editingId() === null ? 'Add claim' : 'Save claim' }}<span class="visually-hidden"> for {{ personName() }}</span>
      </button>
      @if (error(); as err) {
        <p role="alert" data-testid="claim-form-error">{{ err }}</p>
      }
    </form>
    <div class="claim-template">
      <label [for]="fieldId('template')">Template</label>
      <select
        [id]="fieldId('template')"
        data-testid="claim-template-select"
        (change)="templateChoice.set(asValue($event)); clearErrors()"
      >
        <option value="">Choose a template</option>
        @for (t of templates.list(); track t.name) {
          <option [value]="t.name" [selected]="t.name === templateChoice()">{{ t.name }}</option>
        }
      </select>
      <button type="button" data-testid="claim-template-add" (click)="addFromTemplate()">
        Add claim from template<span class="visually-hidden"> for {{ personName() }}</span>
      </button>
    </div>
    @if (claims().length > 0) {
      <ul [attr.aria-label]="'Claims of ' + personName()">
        @for (c of claims(); track c.id) {
          <li [attr.data-testid]="'claim-row-' + c.id">
            <input
              type="checkbox"
              data-testid="claim-select"
              [id]="'claim-select-' + c.id"
              [checked]="selection.has(c.id)"
              (change)="selection.set(c.id, asChecked($event))"
            />
            <label [for]="'claim-select-' + c.id" class="visually-hidden">Select claim of {{ c.amount }} on {{ c.date }}</label>
            <span data-testid="claim-amount">{{ c.amount }}</span>
            <span data-testid="claim-date">{{ c.date }}</span>
            <span data-testid="claim-note">{{ c.note }}</span>
            <span>Due: <span data-testid="claim-due">{{ dueOf(c) }}</span></span>
            <span>Policy: <span data-testid="claim-policy">{{ session.policyOn()(c.date) }}</span></span>
            <span>Status: <span data-testid="claim-status">{{ c.status }}</span></span>
            <span>No.: <span data-testid="claim-number">{{ c.number ?? '' }}</span></span>
            <span>Batch: <span data-testid="claim-batch">{{ c.batch ?? '' }}</span></span>
            <span>Ref: <span data-testid="claim-ref">{{ c.ref ?? '' }}</span></span>
            <span>Tags: <span data-testid="claim-tags">{{ tagsShown(c) }}</span></span>
            <span>Corrects: <span data-testid="claim-corrects">{{ c.corrects ?? '' }}</span></span>
            <span>Opened by: <span data-testid="claim-opened-by">{{ c.openedBy ?? '' }}</span></span>
            <span>Stated: <span data-testid="claim-stated">{{ c.stated ? 'yes' : 'no' }}</span></span>
            <span>Period: <span data-testid="claim-period">{{ periodNameOf(c) }}</span></span>
            <span>Due by: <span data-testid="claim-due-by">{{ dueByOf(c) }}</span></span>
            <span>Overdue: <span data-testid="claim-overdue">{{ overdueOf(c) ? 'yes' : 'no' }}</span></span>
            <span>Held: <span data-testid="claim-held">{{ c.held ? 'yes' : 'no' }}</span></span>
            <span>Shared with: <span data-testid="claim-shares">{{ sharesOf(c) }}</span></span>
            <span>Waived: <span data-testid="claim-waived">{{ c.waived ? 'yes' : 'no' }}</span></span>
            <span>Review assigned to: <span data-testid="claim-review-assigned">{{ c.reviewAssignee ?? '' }}</span></span>
            <span>Review late: <span data-testid="claim-review-late">{{ reviewLateOf(c) ? 'yes' : 'no' }}</span></span>
            <span>Pending late: <span data-testid="claim-pending-late">{{ pendingLateOf(c) ? 'yes' : 'no' }}</span></span>
            <span>Deferred: <span data-testid="claim-deferred">{{ deferredOf(c) ? 'yes' : 'no' }}</span></span>
            <span>Deferred until: <span data-testid="claim-deferred-until">{{ c.deferredUntil ?? '' }}</span></span>
            <span>Proofs: <span data-testid="claim-proofs">{{ c.proofs ?? 0 }}</span></span>
            <span>Receipts: <span data-testid="claim-proofs-receipt">{{ (c.proofs ?? 0) - (c.proofPhotos ?? 0) }}</span></span>
            <span>Photos: <span data-testid="claim-proofs-photo">{{ c.proofPhotos ?? 0 }}</span></span>
            <span>Split from: <span data-testid="claim-split-from">{{ c.splitFrom ?? '' }}</span></span>
            <span>Late entry: <span data-testid="claim-late-entry">{{ c.lateEntry ? 'yes' : 'no' }}</span></span>
            <span>Reminded: <span data-testid="claim-reminded">{{ c.remindedOn ?? '' }}</span></span>
            @if (c.log?.length) {
              <ol data-testid="claim-log" [attr.aria-label]="'Status log of claim of ' + c.amount + ' on ' + c.date">
                @for (line of c.log; track $index) {
                  <li data-testid="claim-log-line">{{ line }}</li>
                }
              </ol>
            }
            @if (c.comments?.length) {
              <ol data-testid="claim-comments" [attr.aria-label]="'Comments on claim of ' + c.amount + ' on ' + c.date">
                @for (line of c.comments; track $index) {
                  <li data-testid="claim-comments-line">{{ line }}</li>
                }
              </ol>
            }
            @if (c.lines?.length) {
              <ol data-testid="claim-lines" [attr.aria-label]="'Lines of claim of ' + c.amount + ' on ' + c.date">
                @for (line of c.lines; track $index) {
                  <li data-testid="claim-lines-line">{{ line }}</li>
                }
              </ol>
            }
            <label [for]="'claim-line-label-' + c.id">Line label</label>
            <input
              [id]="'claim-line-label-' + c.id"
              data-testid="claim-line-label"
              [value]="lineDraft(c.id).label"
              (input)="setLineField(c.id, 'label', asValue($event))"
            />
            <label [for]="'claim-line-qty-' + c.id">Quantity</label>
            <input
              [id]="'claim-line-qty-' + c.id"
              data-testid="claim-line-qty"
              inputmode="numeric"
              [value]="lineDraft(c.id).qty"
              (input)="setLineField(c.id, 'qty', asValue($event))"
            />
            <label [for]="'claim-line-unit-' + c.id">Unit amount</label>
            <input
              [id]="'claim-line-unit-' + c.id"
              data-testid="claim-line-unit"
              inputmode="decimal"
              [value]="lineDraft(c.id).unit"
              (input)="setLineField(c.id, 'unit', asValue($event))"
            />
            <button type="button" data-testid="claim-line-add" (click)="addLine(c)">
              Add line<span class="visually-hidden"> to claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-comment-text-' + c.id">Comment</label>
            <input
              [id]="'claim-comment-text-' + c.id"
              data-testid="claim-comment-text"
              [value]="commentTexts()[c.id] ?? ''"
              (input)="setCommentText(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-comment-add" (click)="addComment(c)">
              Add comment<span class="visually-hidden"> to claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <button type="button" data-testid="claim-open" (click)="act(c, 'open')">
              Open<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-settle-date-' + c.id">Settle as of (yyyy-mm-dd)</label>
            <input
              [id]="'claim-settle-date-' + c.id"
              data-testid="claim-settle-date"
              placeholder="yyyy-mm-dd"
              [value]="settleDates()[c.id] ?? ''"
              (input)="setSettleDate(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-settle" (click)="act(c, 'settle')">
              Settle<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-proof-kind-' + c.id">Proof kind<span class="visually-hidden"> for claim of {{ c.amount }} on {{ c.date }}</span></label>
            <select
              [id]="'claim-proof-kind-' + c.id"
              data-testid="claim-proof-kind"
              [value]="proofKindOf(c.id)"
              (change)="setProofKind(c.id, asValue($event))"
            >
              <option value="">(receipt)</option>
              <option value="receipt">receipt</option>
              <option value="photo">photo</option>
            </select>
            <button type="button" data-testid="claim-proof" (click)="addProof(c)">
              Add proof<span class="visually-hidden"> to claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <button type="button" data-testid="claim-hold" (click)="hold(c)">
              {{ c.held ? 'Release' : 'Hold' }}<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <button type="button" data-testid="claim-waive" (click)="waive(c)">
              Waive late charge<span class="visually-hidden"> of claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <button type="button" data-testid="claim-resettle" (click)="resettle(c)">
              Re-settle<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            @if (voidReasons.list().length) {
              <label [for]="'claim-void-reason-' + c.id">Void reason</label>
              <select
                [id]="'claim-void-reason-' + c.id"
                data-testid="claim-void-reason"
                (change)="setVoidReason(c.id, asValue($event))"
              >
                <option value="" [selected]="!voidChoices()[c.id]">Choose a reason</option>
                @for (r of voidReasons.list(); track r.reason) {
                  <option [value]="r.reason" [selected]="voidChoices()[c.id] === r.reason">{{ r.reason }}</option>
                }
              </select>
            }
            <button type="button" data-testid="claim-void" (click)="act(c, 'void')">
              Void<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <button type="button" data-testid="claim-delete" (click)="act(c, 'delete')">
              Delete<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <button type="button" data-testid="claim-restore" (click)="act(c, 'restore')">
              Restore<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <button type="button" data-testid="claim-approve" (click)="act(c, 'approve')">
              Approve<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <button type="button" data-testid="claim-review" (click)="act(c, 'review')">
              Review<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <button type="button" data-testid="claim-remind" (click)="remind(c)">
              Remind<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <button type="button" data-testid="claim-timeline" (click)="showTimeline(c)">
              Timeline<span class="visually-hidden"> of claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            @if (timelines()[c.id]; as tl) {
              <ol data-testid="claim-timeline-list" aria-label="Claim timeline">
                @for (line of tl; track $index) {
                  <li data-testid="claim-timeline-line">{{ line }}</li>
                }
              </ol>
            }
            <label [for]="'claim-defer-date-' + c.id">Defer until (yyyy-mm-dd)</label>
            <input
              [id]="'claim-defer-date-' + c.id"
              data-testid="claim-defer-date"
              placeholder="yyyy-mm-dd"
              [value]="deferDates()[c.id] ?? ''"
              (input)="setDeferDate(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-defer" (click)="defer(c)">
              Defer<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-review-user-' + c.id">Assign review to</label>
            <input
              [id]="'claim-review-user-' + c.id"
              data-testid="claim-review-user"
              [value]="reviewUsers()[c.id] ?? ''"
              (input)="setReviewUser(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-review-assign" (click)="assignReview(c)">
              Assign review<span class="visually-hidden"> of claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-date-new-' + c.id">New date (yyyy-mm-dd)</label>
            <input
              [id]="'claim-date-new-' + c.id"
              data-testid="claim-date-new"
              placeholder="yyyy-mm-dd"
              [value]="redates()[c.id] ?? ''"
              (input)="setRedate(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-redate" (click)="redate(c)">
              Re-date<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-due-by-new-' + c.id">New due-by (yyyy-mm-dd)</label>
            <input
              [id]="'claim-due-by-new-' + c.id"
              data-testid="claim-due-by-new"
              placeholder="yyyy-mm-dd"
              [value]="dueBys()[c.id] ?? ''"
              (input)="setDueByInput(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-set-due-by" (click)="setDueBy(c)">
              Set due-by<span class="visually-hidden"> of claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-split-amount-' + c.id">Split off amount</label>
            <input
              [id]="'claim-split-amount-' + c.id"
              data-testid="claim-split-amount"
              inputmode="decimal"
              [value]="splitAmounts()[c.id] ?? ''"
              (input)="setSplitAmount(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-split" (click)="split(c)">
              Split<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-settle-part-amount-' + c.id">Settle part amount</label>
            <input
              [id]="'claim-settle-part-amount-' + c.id"
              data-testid="claim-settle-part-amount"
              inputmode="decimal"
              [value]="settlePartAmounts()[c.id] ?? ''"
              (input)="setSettlePartAmount(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-settle-part" (click)="settlePart(c)">
              Settle part<span class="visually-hidden"> of claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-reject-reason-' + c.id">Reject reason</label>
            <input
              [id]="'claim-reject-reason-' + c.id"
              data-testid="claim-reject-reason"
              [value]="rejectReasons()[c.id] ?? ''"
              (input)="setRejectReason(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-reject" (click)="act(c, 'reject')">
              Reject<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-share-select-' + c.id">Share with</label>
            <select
              [id]="'claim-share-select-' + c.id"
              data-testid="claim-share-select"
              (change)="setShareWith(c.id, asValue($event))"
            >
              <option value="" [selected]="!shareWith()[c.id]">Choose a person</option>
              @for (o of people(); track o.id) {
                <option [value]="o.id" [selected]="shareWith()[c.id] === '' + o.id">{{ o.name }}</option>
              }
            </select>
            <label [for]="'claim-share-pct-' + c.id">Share percent</label>
            <input
              [id]="'claim-share-pct-' + c.id"
              data-testid="claim-share-pct"
              inputmode="decimal"
              [value]="sharePcts()[c.id] ?? ''"
              (input)="setSharePct(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-share-add" (click)="share(c)">
              Share<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-reassign-to-' + c.id">Move to</label>
            <select
              [id]="'claim-reassign-to-' + c.id"
              data-testid="claim-reassign-to"
              (change)="setReassignTo(c.id, asValue($event))"
            >
              <option value="" [selected]="!reassignTo()[c.id]">Choose a person</option>
              @for (o of others(); track o.id) {
                <option [value]="o.id" [selected]="reassignTo()[c.id] === '' + o.id">{{ o.name }}</option>
              }
            </select>
            <button type="button" data-testid="claim-reassign" (click)="reassign(c)">
              Move<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            @if (actionError()?.id === c.id) {
              <p role="alert" data-testid="claim-error">{{ actionError()?.text }}</p>
            }
            <button type="button" data-testid="claim-edit" (click)="edit(c)">
              Edit<span class="visually-hidden"> claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            <label [for]="'claim-inline-amount-' + c.id">New amount</label>
            <input
              [id]="'claim-inline-amount-' + c.id"
              data-testid="claim-inline-amount"
              inputmode="decimal"
              [value]="inlineAmounts()[c.id] ?? c.amount"
              (input)="setInlineAmount(c.id, asValue($event))"
            />
            <button type="button" data-testid="claim-inline-save" (click)="saveInline(c)">
              Save amount<span class="visually-hidden"> of claim of {{ c.amount }} on {{ c.date }}</span>
            </button>
            @if (editingId() === c.id) {
              <button type="button" data-testid="claim-cancel" (click)="cancel()">Cancel</button>
            }
          </li>
        }
      </ul>
    }
  `,
})
export class PersonClaims implements OnInit {
  protected readonly session = inject(Session);
  /** Whether the signed-in user's screen shows this people-list column. */
  protected shows(column: string): boolean {
    return !this.session.hiddenColumns().has(column);
  }
  private readonly api = inject(ClaimsApi);
  protected readonly selection = inject(ClaimSelection);

  readonly personId = input.required<number>();
  readonly personName = input.required<string>();
  /** This person's claims, newest first. */
  readonly claims = input.required<Claim[]>();
  /** This person's grades, each from a date. */
  readonly grades = input.required<readonly GradeFrom[]>();
  /** The sheet's rates, each from a date or from the start. */
  readonly rates = input.required<readonly Rate[]>();
  /** The sheet's periods: a claim belongs to the one containing its date, or none. */
  readonly periods = input.required<readonly Period[]>();
  /** The spans that keep the person's claims out of the live totals (unless bound by a statement): their retirement once reached; a hold keeps none out. */
  readonly holds = input<readonly HoldSpan[]>([]);
  /** Whether the person's retirement date is reached on the sheet's today: their unbound OPEN and PENDING claims leave claimed (a hold does not). */
  readonly retired = input(false);
  /** Everyone on the sheet: a claim can be moved to any of them but its own person. */
  readonly people = input<readonly { id: number; name: string }[]>([]);
  /** The person's net part of shared claims (cents): gained as a holder, less what their own shared claims give away. */
  readonly sharePart = input<SharePart | undefined>(undefined);
  /** The person's cut total in cents: the cap covers their due-total plus it. */
  readonly cutCents = input(0);
  /** The ids of the claims whose editor the signed-in user held open when the sheet was loaded: the editor of this person's one reopens. */
  readonly locked = input<readonly number[]>([]);
  /** A claim the form added or changed. */
  readonly saved = output<Claim>();

  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly ref = signal('');
  /** The tags typed: comma separated. */
  protected readonly tags = signal('');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer: a second submit is ignored until it comes. */
  private busy = false;
  /** The refusal of the last status change, shown on its claim. */
  protected readonly actionError = signal<{ id: number; text: string } | null>(null);
  protected readonly voidReasons = inject(VoidReasons);
  protected readonly templates = inject(ClaimTemplates);
  /** The name of the template chosen to add a claim from. */
  protected readonly templateChoice = signal('');
  /** The void reason chosen for each claim, by claim id. */
  protected readonly voidChoices = signal<Record<number, string>>({});
  /** The reason typed to reject each pending claim, by claim id. */
  protected readonly rejectReasons = signal<Record<number, string>>({});
  /** The date typed to defer each claim until, by claim id. */
  protected readonly deferDates = signal<Record<number, string>>({});
  /** The as-of date typed to settle each claim on, by claim id (blank: the sheet's today). */
  protected readonly settleDates = signal<Record<number, string>>({});
  /** The comment typed for each claim, by claim id. */
  protected readonly commentTexts = signal<Record<number, string>>({});
  /** The new date typed to re-date each claim to, by claim id. */
  protected readonly redates = signal<Record<number, string>>({});
  protected readonly dueBys = signal<Record<number, string>>({});
  /** The user typed to assign each claim's review to, by claim id. */
  protected readonly reviewUsers = signal<Record<number, string>>({});
  /** The amount typed to split off each claim, by claim id. */
  protected readonly splitAmounts = signal<Record<number, string>>({});
  /** The amount typed to part-settle off each claim, by claim id. */
  protected readonly settlePartAmounts = signal<Record<number, string>>({});
  /** The person each claim is to be moved to (a person id), by claim id. */
  protected readonly reassignTo = signal<Record<number, string>>({});
  /** The person chosen to share each claim with (a person id), by claim id. */
  protected readonly shareWith = signal<Record<number, string>>({});
  /** The share percent typed for each claim, by claim id. */
  protected readonly sharePcts = signal<Record<number, string>>({});
  protected readonly others = computed(() => this.people().filter((p) => p.id !== this.personId()));
  /** The sheet's today the editor was last seen under: a change of today releases every lock, so the editor closes. */
  private seenToday: string | null = null;

  constructor() {
    effect(() => {
      const today = this.session.today();
      if (today === null) return;
      if (this.seenToday !== null && this.seenToday !== today && this.editingId() !== null) this.reset();
      this.seenToday = today;
    });
    // a claim being edited that is no longer a draft (opened, voided, ...) cannot be saved: close its editor
    effect(() => {
      const editing = this.editingId();
      if (editing === null) return;
      const c = this.claims().find((x) => x.id === editing);
      if (c && c.status !== 'DRAFT') untracked(() => this.cancel());
    });
  }

  /** Reopen the editor of a claim of this person whose lock the signed-in user still holds. */
  ngOnInit(): void {
    const mine = new Set(this.locked());
    const held = this.claims().find((c) => mine.has(c.id) && c.status === 'DRAFT');
    if (held) this.openEditor(held);
  }

  protected readonly claimed = computed(() =>
    formatCents(countedCents(this.claims(), (c) => outOfClaimed(c, this.retired(), this.session.today()),
      (c) => isDeferred(c, this.session.today()))),
  );

  /** The sum of the counted claims' rounded figures before the cap (null: n/a when the grade has no rate today and nothing is frozen). */
  private readonly uncappedCents = computed(() =>
    withSharePart(personDueCents(this.claims(), this.rates(), this.grades(), this.session.today(), this.session.floorOn(),
      this.session.late(), this.holds()), this.sharePart()),
  );
  /** The due-total: the sum, at most the cap less the cut total (not below 0). */
  protected readonly dueTotal = computed(() => showDue(cappedCents(this.uncappedCents(), this.capCents(), this.cutCents())));
  /** How much of the sum the cap takes off (0.00 when nothing is, there is no cap, or it is n/a). */
  protected readonly excess = computed(() => formatCents(excessCents(this.uncappedCents(), this.capCents(), this.cutCents())));
  /** The person's cap in cents: the one in force on the date of their latest claim that counts (none: the sheet's today). */
  private readonly capCents = computed(() =>
    this.session.capCentsOn()(capDate(this.claims(), this.session.today(), this.session.late(), this.holds())));

  /** The due-total before the cap split into its settled and open parts, in cents. */
  private readonly splitCents = computed(() => personSplitCents(
    this.claims(), this.rates(), this.grades(), this.session.floorOn(), this.session.late(), this.holds(),
  ));
  protected readonly settledTotal = computed(() => formatCents(this.splitCents().settled + (this.sharePart()?.settled ?? 0)));
  protected readonly openCount = computed(() => this.claims().filter((c) => c.status === 'OPEN').length);
  protected readonly settledCount = computed(() => this.claims().filter((c) => c.status === 'SETTLED').length);
  protected readonly openTotal = computed(() => formatCents(this.splitCents().open + (this.sharePart()?.open ?? 0)));

  /** This person's overdue claims that count: how many, and their dues in cents. */
  protected readonly overdue = computed(() => personOverdue(
    this.claims(), this.rates(), this.grades(), this.session.floorOn(), this.session.late(), this.holds(),
  ));
  protected readonly overdueTotal = computed(() => formatCents(this.overdue().cents));

  /** The score: settled figures (corrections left out) / 100, minus 5 per overdue claim that counts, rounded half to even. */
  protected readonly score = computed(() => String(personScore(this.splitCents().scored, this.overdue().count)));

  /** The band: HIGH at or above the high threshold, MID at or above the mid one, else LOW; blank while either is blank. */
  protected readonly band = computed(() => {
    const mid = this.session.scoreMid();
    const high = this.session.scoreHigh();
    if (mid == null || high == null) return '';
    const score = Number(this.score());
    if (score >= Number(high)) return 'HIGH';
    if (score >= Number(mid)) return 'MID';
    return 'LOW';
  });

  /** This person's OPEN and PENDING claims' dues that count, by age on the sheet's today. */
  protected readonly aged = computed(() => {
    const a = personAgedCents(this.claims(), this.rates(), this.grades(), this.session.floorOn(),
      this.session.late(), this.holds());
    return { upTo30: formatCents(a.upTo30), upTo60: formatCents(a.upTo60), over60: formatCents(a.over60) };
  });

  protected dueByOf(c: Claim): string {
    return c.dueBy;
  }

  /** Whether the claim is in REVIEW past its review day plus the sheet's review SLA. */
  protected pendingLateOf(c: Claim): boolean {
    return isPendingLate(c, this.session.pendingSla(), this.session.today());
  }

  protected reviewLateOf(c: Claim): boolean {
    return isReviewLate(c, this.session.reviewSla(), this.session.today());
  }

  protected overdueOf(c: Claim): boolean {
    return isOverdue(c, this.session.late(), this.grades());
  }

  /**
   * Whether the claim shows as deferred: it was deferred to a date after the sheet's today (a deferral
   * stays shown when the claim is voided; only an OPEN one is kept out of the totals, see isDeferred).
   */
  protected deferredOf(c: Claim): boolean {
    const today = this.session.today();
    return isDeferred(c, today) || (c.status === 'VOID' && c.deferredUntil != null && today !== null && c.deferredUntil > today);
  }

  protected setSettleDate(id: number, date: string): void {
    this.settleDates.update((d) => ({ ...d, [id]: date }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  protected setDeferDate(id: number, date: string): void {
    this.deferDates.update((d) => ({ ...d, [id]: date }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /** Defer an OPEN claim to the date typed for it; the server refuses any other claim, a date not after today, or a closed period. */
  protected defer(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const until = (this.deferDates()[c.id] ?? '').trim();
    if (!until) {
      this.actionError.set({ id: c.id, text: 'Enter the date to defer the claim until.' });
      return;
    }
    this.api.defer(sheet, c.id, until).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.deferDates.update((d) => ({ ...d, [c.id]: '' }));
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  protected setReviewUser(id: number, user: string): void {
    this.reviewUsers.update((d) => ({ ...d, [id]: user }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /** Assign a REVIEW claim's review to a user; the server refuses anyone but a steward, a blank user or another status. */
  protected assignReview(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const user = (this.reviewUsers()[c.id] ?? '').trim();
    if (!user) {
      this.actionError.set({ id: c.id, text: 'Enter the user to assign the review to.' });
      return;
    }
    this.api.assignReview(sheet, c.id, user).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.reviewUsers.update((d) => ({ ...d, [c.id]: '' }));
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  protected setRedate(id: number, date: string): void {
    this.redates.update((d) => ({ ...d, [id]: date }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /** Re-date an OPEN or PENDING claim; the server refuses anyone but a steward, a date after retirement or a closed period. */
  protected redate(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const date = (this.redates()[c.id] ?? '').trim();
    if (!date) {
      this.actionError.set({ id: c.id, text: "Enter the claim's new date." });
      return;
    }
    this.api.redate(sheet, c.id, date).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.redates.update((d) => ({ ...d, [c.id]: '' }));
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  protected setDueByInput(id: number, date: string): void {
    this.dueBys.update((d) => ({ ...d, [id]: date }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /** Set a DRAFT, OPEN or PENDING claim's due-by directly; the server refuses anyone but a steward or a closed period. */
  protected setDueBy(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const date = (this.dueBys()[c.id] ?? '').trim();
    if (!date) {
      this.actionError.set({ id: c.id, text: "Enter the claim's new due-by." });
      return;
    }
    this.api.setDueBy(sheet, c.id, date).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.dueBys.update((d) => ({ ...d, [c.id]: '' }));
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  protected setSplitAmount(id: number, amount: string): void {
    this.splitAmounts.update((d) => ({ ...d, [id]: amount }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  protected setSettlePartAmount(id: number, amount: string): void {
    this.settlePartAmounts.update((d) => ({ ...d, [id]: amount }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /** Part-settle an OPEN claim: split the amount typed for it off and settle the new claim; all or nothing on the server. */
  protected settlePart(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const amount = (this.settlePartAmounts()[c.id] ?? '').trim();
    if (!amount) {
      this.actionError.set({ id: c.id, text: 'Enter the amount to settle off the claim.' });
      return;
    }
    this.api.settlePart(sheet, c.id, amount).subscribe({
      next: (r) => {
        if (this.session.sheetId() !== sheet) return;
        this.settlePartAmounts.update((d) => ({ ...d, [c.id]: '' }));
        this.saved.emit(r.claim);
        this.saved.emit(r.split);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** Split the amount typed for it off an OPEN claim; the server refuses any other claim, a bad amount, a closed period or a role that may not open. */
  protected split(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const amount = (this.splitAmounts()[c.id] ?? '').trim();
    if (!amount) {
      this.actionError.set({ id: c.id, text: 'Enter the amount to split off the claim.' });
      return;
    }
    this.api.split(sheet, c.id, amount).subscribe({
      next: (r) => {
        if (this.session.sheetId() !== sheet) return;
        this.splitAmounts.update((d) => ({ ...d, [c.id]: '' }));
        this.saved.emit(r.claim);
        this.saved.emit(r.split);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /**
   * A settled claim shows the due fixed when it was settled; any other follows the grade's rate in
   * force on the claim's date (n/a when the claim is dated before every rate that could apply).
   */
  protected dueOf(c: Claim): string {
    return showDue(claimDueCents(c, this.rates(), this.grades(), this.session.floorOn(), this.session.late(), this.claims()));
  }

  /** The name of the period containing the claim's date; blank when none. */
  protected periodNameOf(c: Claim): string {
    return periodOf(this.periods(), c.dueBy)?.name ?? '';
  }

  protected setRejectReason(id: number, reason: string): void {
    this.rejectReasons.update((r) => ({ ...r, [id]: reason }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  protected setReassignTo(id: number, personId: string): void {
    this.reassignTo.update((r) => ({ ...r, [id]: personId }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /** Move a claim to the person chosen for it; the server refuses anyone but a steward, or a settled or void claim. */
  protected reassign(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const to = this.reassignTo()[c.id] ?? '';
    if (!to) {
      this.actionError.set({ id: c.id, text: 'Choose the person to move the claim to.' });
      return;
    }
    this.api.reassign(sheet, c.id, Number(to)).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.reassignTo.update((r) => ({ ...r, [c.id]: '' }));
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** The proof kind chosen for each claim, by claim id ('' when none is chosen: a receipt). */
  protected readonly proofKinds = signal<Record<number, string>>({});

  protected proofKindOf(id: number): string {
    return this.proofKinds()[id] ?? '';
  }

  protected setProofKind(id: number, kind: string): void {
    this.proofKinds.update((k) => ({ ...k, [id]: kind }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /** Add a proof to a claim; the server refuses a settled or void claim, or one in a closed period. */
  protected addProof(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const kind = this.proofKindOf(c.id);
    this.api.addProof(sheet, c.id, kind || undefined).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.setProofKind(c.id, '');
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** The line typed for each claim (label, quantity, unit amount), by claim id. */
  protected readonly lineDrafts = signal<Record<number, LineDraft>>({});

  protected lineDraft(id: number): LineDraft {
    return this.lineDrafts()[id] ?? EMPTY_LINE;
  }

  protected setLineField(id: number, field: keyof LineDraft, value: string): void {
    this.lineDrafts.update((d) => ({ ...d, [id]: { ...(d[id] ?? EMPTY_LINE), [field]: value } }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /**
   * Add the line typed for a DRAFT claim: a label, a whole quantity at least 1 and a unit amount with up to
   * two decimals; the server also refuses a claim that is not a DRAFT, in a closed period or locked by another user.
   */
  protected addLine(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const draft = this.lineDraft(c.id);
    const line = { label: draft.label.trim(), qty: draft.qty.trim(), unit: draft.unit.trim() };
    if (!line.label) {
      this.actionError.set({ id: c.id, text: "Enter the line's label." });
      return;
    }
    if (!/^\d+$/.test(line.qty) || Number(line.qty) < 1) {
      this.actionError.set({ id: c.id, text: 'Enter a quantity: a whole number, at least 1.' });
      return;
    }
    if (!/^\d+(\.\d{1,2})?$/.test(line.unit)) {
      this.actionError.set({ id: c.id, text: 'Enter a unit amount with up to two decimals.' });
      return;
    }
    if (c.status !== 'DRAFT') {
      this.actionError.set({ id: c.id, text: NOT_DRAFT });
      return;
    }
    this.api.addLine(sheet, c.id, line).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.lineDrafts.update((d) => {
          const { [c.id]: _, ...rest } = d;
          return rest;
        });
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** The claim's holders as `<name> <share>`, comma and space separated. */
  protected sharesOf(c: Claim): string {
    const names = new Map(this.people().map((p) => [p.id, p.name]));
    return (c.shares ?? []).map((s) => `${names.get(s.personId) ?? ''} ${s.share}`).join(', ');
  }

  protected setShareWith(id: number, personId: string): void {
    this.shareWith.update((t) => ({ ...t, [id]: personId }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  protected setSharePct(id: number, pct: string): void {
    this.sharePcts.update((t) => ({ ...t, [id]: pct }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /** Share a claim with the chosen person at the typed percent; the server refuses what may not be shared. */
  protected share(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const who = this.shareWith()[c.id] ?? '';
    if (!who) {
      this.actionError.set({ id: c.id, text: 'Choose the person to share the claim with.' });
      return;
    }
    this.api.shareClaim(sheet, c.id, who, (this.sharePcts()[c.id] ?? '').trim()).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.sharePcts.update((t) => ({ ...t, [c.id]: '' }));
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  protected setCommentText(id: number, text: string): void {
    this.commentTexts.update((t) => ({ ...t, [id]: text }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /** Add the comment typed for a claim; an empty one is refused, and the server refuses a viewer, an archived sheet or the as-of view. */
  protected addComment(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const text = (this.commentTexts()[c.id] ?? '').trim();
    if (!text) {
      this.actionError.set({ id: c.id, text: "Enter the comment's text." });
      return;
    }
    this.api.addComment(sheet, c.id, text).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.commentTexts.update((t) => ({ ...t, [c.id]: '' }));
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** The claims' shown timelines: the audit lines about each, newest first. */
  protected readonly timelines = signal<Record<number, readonly string[]>>({});

  /** Show the claim's timeline, read afresh from the audit file. */
  protected showTimeline(c: Claim): void {
    this.actionError.set(null);
    this.timelines.update((t) => {
      const { [c.id]: _gone, ...rest } = t;
      return rest;
    });
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    this.api.timeline(sheet, c.id).subscribe({
      next: (lines) => {
        if (this.session.sheetId() !== sheet) return;
        this.timelines.update((t) => ({ ...t, [c.id]: lines }));
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** Remind an OPEN or PENDING claim (once per sheet's today; the server refuses anything else). */
  protected remind(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    this.api.remind(sheet, c.id).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** Waive an OPEN or PENDING claim's late charge (a steward only; the server refuses anything else). */
  protected waive(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    this.api.waive(sheet, c.id).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** Hold an OPEN or PENDING claim, or release it when held (the server refuses any other status). */
  protected hold(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    this.api.hold(sheet, c.id).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** Re-settle a SETTLED claim at today's figure (a steward only; the server refuses anything else). */
  protected resettle(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    this.api.resettle(sheet, c.id).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /**
   * Open, settle, void, approve, reject, delete or restore a claim (a reject carries its reason); the server refuses a
   * change its status or the user's role does not allow.
   */
  protected act(c: Claim, action: ClaimAction): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const reason = action === 'reject' ? (this.rejectReasons()[c.id] ?? '').trim()
      : action === 'void' && this.voidReasons.list().length ? (this.voidChoices()[c.id] ?? '') : undefined;
    if (action === 'void' && reason === '') {
      this.actionError.set({ id: c.id, text: 'Choose a reason to void the claim.' });
      return;
    }
    if (action === 'reject' && !reason) {
      this.actionError.set({ id: c.id, text: 'Enter a reason to reject the claim.' });
      return;
    }
    const on = action === 'settle' ? (this.settleDates()[c.id] ?? '').trim() : '';
    this.api.changeStatus(sheet, c.id, action, reason, on).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        if (action === 'reject') this.rejectReasons.update((r) => ({ ...r, [c.id]: '' }));
        if (action === 'void') this.voidReasons.reload();
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  protected setVoidReason(id: number, reason: string): void {
    this.voidChoices.update((r) => ({ ...r, [id]: reason }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  protected fieldId(field: string): string {
    return `claim-form-${field}-${this.personId()}`;
  }

  protected asChecked(event: Event): boolean {
    return (event.target as HTMLInputElement).checked;
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  /**
   * Open a claim's editor, locking the claim for other users. The server refuses (with an error on the
   * claim, taking no lock and leaving any editor open as it is) a claim that is not a draft, one in a
   * closed period, one another user is editing, and any edit by a viewer.
   */
  protected edit(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    if (c.status !== 'DRAFT') {
      this.actionError.set({ id: c.id, text: NOT_DRAFT });
      return;
    }
    const press = ++this.editPress;
    this.editPressedId = c.id;
    this.api.lock(sheet, c.id).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.saved.emit(claim);
        this.openEditor(claim);
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        // the form changed or was submitted while the editor was asked for: that next action supersedes it
        if (press !== this.editPress) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** The amount typed in each claim's own amount entry, by claim id. */
  protected readonly inlineAmounts = signal<Record<number, string>>({});

  protected setInlineAmount(id: number, value: string): void {
    this.inlineAmounts.update((m) => ({ ...m, [id]: value }));
    if (this.actionError()?.id === id) this.actionError.set(null);
  }

  /**
   * Save a draft's amount typed in its row: the claim form's rules and the same edit on the server,
   * keeping the claim's date, note and correction. A refusal is shown on the claim.
   */
  protected saveInline(c: Claim): void {
    this.actionError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.actionError.set({ id: c.id, text: 'Load a sheet first.' });
      return;
    }
    const amount = (this.inlineAmounts()[c.id] ?? c.amount).trim();
    const corrects = (c.corrects ?? '').trim();
    if (c.status !== 'DRAFT') {
      this.actionError.set({ id: c.id, text: NOT_DRAFT });
      return;
    }
    if (!amount) {
      this.actionError.set({ id: c.id, text: 'Enter an amount.' });
      return;
    }
    if (!validAmount(amount)) {
      this.actionError.set({ id: c.id, text: 'Enter an amount with up to two decimals (negative for a correction).' });
      return;
    }
    if (amount.startsWith('-') && !corrects) {
      this.actionError.set({
        id: c.id,
        text: 'A negative amount is a correction: enter the number of the settled claim it corrects.',
      });
      return;
    }
    this.api.update(sheet, c.id, { amount, date: c.date, note: c.note, corrects, ref: c.ref ?? '', tags: c.tags ?? '' }).subscribe({
      next: (claim) => {
        if (this.session.sheetId() !== sheet) return;
        this.inlineAmounts.update((m) => {
          const { [c.id]: _, ...rest } = m;
          return rest;
        });
        this.saved.emit(claim);
        if (this.editingId() === c.id) this.reset();
      },
      error: (e: unknown) => {
        if (this.session.sheetId() !== sheet) return;
        this.actionError.set({ id: c.id, text: errorText(e) });
      },
    });
  }

  /** A claim's tags as shown: sorted, comma and space separated. */
  protected tagsShown(c: Claim): string {
    return tagList(c).join(', ');
  }

  /** Fill the form with the claim's values to edit it. */
  private openEditor(c: Claim): void {
    this.editingId.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects ?? '');
    this.ref.set(c.ref ?? '');
    this.tags.set(tagList(c).join(', '));
    this.error.set(null);
  }

  /** The form changed: its error, and a refused save's error on the claim being edited, go. */
  /** Counts presses of an edit button, and form changes since: a refusal answering an older one is not shown. */
  private editPress = 0;
  /** The claim whose edit button was pressed last: its refusal goes once the form is changed or submitted. */
  private editPressedId: number | null = null;

  protected clearErrors(): void {
    this.editPress++;
    this.error.set(null);
    if (this.editPressedId !== null && this.actionError()?.id === this.editPressedId) this.actionError.set(null);
    this.editPressedId = null;
    this.clearEditError();
  }

  private clearEditError(): void {
    const editing = this.editingId();
    if (editing !== null && this.actionError()?.id === editing) this.actionError.set(null);
  }

  /** The cancel button: close the editor and release its lock. */
  protected cancel(): void {
    const editing = this.editingId();
    const sheet = this.session.sheetId();
    this.reset();
    if (editing !== null && sheet) this.api.unlock(sheet, editing).subscribe({ error: () => undefined });
  }

  protected reset(): void {
    this.clearEditError();
    this.editingId.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.corrects.set('');
    this.ref.set('');
    this.tags.set('');
    this.error.set(null);
  }

  /** Add a DRAFT claim from the chosen template, by every rule of the claim form; a refusal shows on the claim form. */
  protected addFromTemplate(): void {
    if (this.busy) return;
    this.clearErrors();
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const template = this.templateChoice();
    if (!template) {
      this.error.set('Choose a template.');
      return;
    }
    this.busy = true;
    this.api.addFromTemplate(sheet, this.personId(), template).subscribe({
      next: (claim) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.saved.emit(claim);
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.clearErrors();
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const input = {
      amount: this.amount().trim(),
      date: this.date().trim(),
      note: this.note(),
      corrects: this.corrects().trim(),
      ref: this.ref().trim(),
      tags: this.tags(),
    };
    if (!input.amount) {
      this.error.set('Enter an amount.');
      return;
    }
    if (!validAmount(input.amount)) {
      this.error.set('Enter an amount with up to two decimals (negative for a correction).');
      return;
    }
    if (input.corrects && !/^\S{1,250}$/.test(input.corrects)) {
      this.error.set('Enter the number of the claim it corrects.');
      return;
    }
    if (input.amount.startsWith('-') && !input.corrects) {
      this.error.set('A negative amount is a correction: enter the number of the settled claim it corrects.');
      return;
    }
    const editing = this.editingId();
    const call =
      editing === null ? this.api.add(sheet, this.personId(), input) : this.api.update(sheet, editing, input);
    this.busy = true;
    call.subscribe({
      next: (claim) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.saved.emit(claim);
        this.reset();
      },
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        // a refused edit of a claim that is no longer a draft, or that another user is editing, is shown on the claim; the editor stays open
        if (editing !== null && isConflict(e)) {
          this.actionError.set({ id: editing, text: errorText(e) });
        } else {
          this.error.set(errorText(e));
        }
      },
    });
  }
}

const NOT_DRAFT = 'Only a draft claim can be edited; void it and add a new one.';

/** The server refused an edit because the claim is no longer a draft or another user is editing it. */
function isConflict(e: unknown): boolean {
  return e instanceof HttpErrorResponse && e.status === 409;
}

function showDue(cents: number | null): string {
  return cents === null ? 'n/a' : formatCents(cents);
}

/** A claim line as typed: its label, quantity and unit amount. */
interface LineDraft {
  label: string;
  qty: string;
  unit: string;
}

const EMPTY_LINE: LineDraft = { label: '', qty: '', unit: '' };
