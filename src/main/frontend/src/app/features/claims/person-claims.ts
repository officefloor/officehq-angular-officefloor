import { FigPipe } from '../../core/locale';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Session, errorMessage } from '../../core/session';
import { Rates, claimDueCents, lateFrom } from '../rates/rates';
import { Settings } from '../settings/settings';
import { People, Person, gradeOn } from '../people/people';
import { Periods, periodOf } from '../periods/periods';
import { Claim, ClaimAction, Claims, money, overdue } from './claims';
import { VoidReasons } from '../settings/void-reasons';
import { Templates } from './templates';
import { pendingLate, reviewLate } from '../summary/due-totals';

const AMOUNT = /^-?\d+(\.\d{1,2})?$/;

/** A claim line as typed in its row: label, quantity and unit amount. */
interface LineInput {
  label: string;
  qty: string;
  unit: string;
}

const EMPTY_LINE: LineInput = { label: '', qty: '', unit: '' };

/** A person's claims, newest first, and the form that adds a claim or edits the one opened. */
@Component({
  selector: 'app-person-claims',
  imports: [FigPipe],
  template: `
    <form
      class="claim-form"
      (submit)="submit($event)"
      [attr.aria-label]="(editing() ? 'Edit claim of ' : 'Add claim for ') + personName()"
    >
      <label>
        Amount
        <input
          data-testid="claim-form-amount"
          inputmode="decimal"
          [value]="amount()"
          (input)="amount.set(value($event)); error.set('')"
        />
      </label>
      <label>
        Date
        <input
          type="date"
          data-testid="claim-form-date"
          [value]="date()"
          (input)="date.set(value($event)); error.set('')"
        />
      </label>
      <label>
        Note
        <input
          data-testid="claim-form-note"
          [value]="note()"
          (input)="note.set(value($event)); error.set('')"
        />
      </label>
      <label>
        Corrects claim no.
        <input
          data-testid="claim-form-corrects"
          inputmode="numeric"
          [value]="corrects()"
          (input)="corrects.set(value($event)); error.set('')"
        />
      </label>
      <label>
        Reference
        <input
          data-testid="claim-form-ref"
          [value]="ref()"
          (input)="ref.set(value($event)); error.set('')"
        />
      </label>
      <label>
        Tags (comma separated)
        <input
          data-testid="claim-form-tags"
          [value]="tags()"
          (input)="tags.set(value($event)); error.set('')"
        />
      </label>
      <button type="submit" data-testid="claim-form-submit" [disabled]="busy()">
        {{ editing() ? 'Save claim' : 'Add claim' }}
      </button>
      <label>
        Template
        <select data-testid="claim-template-select" [value]="template()" (change)="template.set(selected($event)); error.set('')">
          <option value="">Choose a template</option>
          @for (t of templates.list(); track t.name) {
            <option [value]="t.name" [selected]="t.name === template()">{{ t.name }}</option>
          }
        </select>
      </label>
      <button type="button" data-testid="claim-template-add" [disabled]="busy()" (click)="addFromTemplate()">
        Add from template
      </button>
      @if (error()) {
        <p role="alert" data-testid="claim-form-error">{{ error() }}</p>
      }
    </form>
    <ul class="claims" [attr.aria-label]="'Claims of ' + personName()">
      @for (c of list(); track c.id) {
        <li [attr.data-testid]="'claim-row-' + c.id">
          <label>
            <input
              type="checkbox"
              data-testid="claim-select"
              [checked]="claims.selected().has(c.id)"
              (change)="claims.select(c.id, checked($event))"
            />
            <span class="visually-hidden">Select claim of {{ c.amount }} on {{ c.date }}</span>
          </label>
          <span data-testid="claim-amount">{{ (c.amount) | fig }}</span>
          <span data-testid="claim-date">{{ c.date }}</span>
          <span data-testid="claim-due">{{ (due(c)) | fig }}</span>
          <span data-testid="claim-policy" [attr.aria-label]="'Policy version ' + settings.policyVersionOn()(c.date)">{{
            settings.policyVersionOn()(c.date)
          }}</span>
          <span data-testid="claim-due-by" [attr.aria-label]="'Due by ' + c.dueBy">{{
            c.dueBy
          }}</span>
          <span data-testid="claim-overdue" [attr.aria-label]="isOverdue(c) ? 'Overdue' : 'Not overdue'">{{
            isOverdue(c) ? 'yes' : 'no'
          }}</span>
          <span data-testid="claim-deferred" [attr.aria-label]="isDeferred(c) ? 'Deferred' : 'Not deferred'">{{
            isDeferred(c) ? 'yes' : 'no'
          }}</span>
          <span
            data-testid="claim-deferred-until"
            [attr.aria-label]="c.deferredUntil === null ? 'Never deferred' : 'Last deferred until ' + c.deferredUntil"
            >{{ c.deferredUntil ?? '' }}</span
          >
          <span data-testid="claim-period">{{ period(c) }}</span>
          <span data-testid="claim-note">{{ c.note }}</span>
          <span data-testid="claim-ref" [attr.aria-label]="c.ref === null ? 'No reference' : 'Reference ' + c.ref">{{
            c.ref ?? ''
          }}</span>
          <span data-testid="claim-tags" [attr.aria-label]="c.tags.length ? 'Tags ' + tagText(c) : 'No tags'">{{
            tagText(c)
          }}</span>
          <span data-testid="claim-stated" [attr.aria-label]="c.stated ? 'Stated' : 'Not stated'">{{
            c.stated ? 'yes' : 'no'
          }}</span>
          <span data-testid="claim-status">{{ c.status }}</span>
          <span data-testid="claim-batch" [attr.aria-label]="c.batch == null ? 'No settle batch' : 'Settle batch ' + c.batch">{{
            c.batch ?? ''
          }}</span>
          <span data-testid="claim-proofs" [attr.aria-label]="'Proofs ' + c.proofs">{{ c.proofs }}</span>
          <span data-testid="claim-proofs-receipt" [attr.aria-label]="'Receipt proofs ' + (c.proofs - c.photoProofs)">{{
            c.proofs - c.photoProofs
          }}</span>
          <span data-testid="claim-proofs-photo" [attr.aria-label]="'Photo proofs ' + c.photoProofs">{{
            c.photoProofs
          }}</span>
          <span data-testid="claim-number" [attr.aria-label]="c.number === null ? 'No number' : 'Number ' + c.number">{{
            c.number ?? ''
          }}</span>
          <span
            data-testid="claim-corrects"
            [attr.aria-label]="c.corrects === null ? 'Not a correction' : 'Corrects claim ' + c.corrects"
            >{{ c.corrects ?? '' }}</span
          >
          <span
            data-testid="claim-split-from"
            [attr.aria-label]="c.splitFrom === null ? 'Not split off a claim' : 'Split from claim ' + c.splitFrom"
            >{{ c.splitFrom ?? '' }}</span
          >
          <span data-testid="claim-late-entry" [attr.aria-label]="c.lateEntry ? 'Late entry' : 'Not a late entry'">{{
            c.lateEntry ? 'yes' : 'no'
          }}</span>
          <span data-testid="claim-review-late" [attr.aria-label]="isReviewLate(c) ? 'Review late' : 'Not review late'">{{
            isReviewLate(c) ? 'yes' : 'no'
          }}</span>
          <span data-testid="claim-pending-late" [attr.aria-label]="isPendingLate(c) ? 'Pending late' : 'Not pending late'">{{
            isPendingLate(c) ? 'yes' : 'no'
          }}</span>
          <span
            data-testid="claim-review-assigned"
            [attr.aria-label]="c.reviewUser ? 'Review assigned to ' + c.reviewUser : 'Review not assigned'"
            >{{ c.reviewUser ?? '' }}</span
          >
          <span data-testid="claim-held" [attr.aria-label]="c.held ? 'Held' : 'Not held'">{{
            c.held ? 'yes' : 'no'
          }}</span>
          <span data-testid="claim-shares" [attr.aria-label]="c.shares?.length ? 'Shared with ' + shareText(c) : 'Not shared'">{{
            shareText(c)
          }}</span>
          <span data-testid="claim-waived" [attr.aria-label]="c.waived ? 'Late charge waived' : 'Late charge not waived'">{{
            c.waived ? 'yes' : 'no'
          }}</span>
          <span
            data-testid="claim-reminded"
            [attr.aria-label]="c.remindedOn === null ? 'Never reminded' : 'Last reminded on ' + c.remindedOn"
            >{{ c.remindedOn ?? '' }}</span
          >
          <span data-testid="claim-opened-by" [attr.aria-label]="c.openedBy ? 'Opened by ' + c.openedBy : 'Not opened'">{{
            c.openedBy ?? ''
          }}</span>
          <ol class="claim-log" [attr.aria-label]="'Status log of claim of ' + c.amount + ' on ' + c.date">
            @for (l of c.log; track $index) {
              <li data-testid="claim-log-line">{{ l.status }} by {{ l.by }} on {{ l.on }} due={{ l.due }}</li>
            }
          </ol>
          <ol class="claim-comments" [attr.aria-label]="'Comments on claim of ' + c.amount + ' on ' + c.date">
            @for (m of c.comments ?? []; track $index) {
              <li data-testid="claim-comments-line">{{ m.by }} on {{ m.on }}: {{ m.text }}</li>
            }
          </ol>
          <ol class="claim-lines" [attr.aria-label]="'Lines of claim of ' + c.amount + ' on ' + c.date">
            @for (l of c.lines ?? []; track $index) {
              <li data-testid="claim-lines-line">{{ l.label }} {{ l.qty }} x {{ l.unit }}</li>
            }
          </ol>
          <label>
            <span class="visually-hidden">Line label for claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              type="text"
              data-testid="claim-line-label"
              placeholder="Label"
              [value]="lineOf(c.id).label"
              (input)="setLine(c.id, 'label', value($event))"
            />
          </label>
          <label>
            <span class="visually-hidden">Line quantity for claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              data-testid="claim-line-qty"
              inputmode="numeric"
              placeholder="Qty"
              [value]="lineOf(c.id).qty"
              (input)="setLine(c.id, 'qty', value($event))"
            />
          </label>
          <label>
            <span class="visually-hidden">Line unit amount for claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              data-testid="claim-line-unit"
              inputmode="decimal"
              placeholder="Unit"
              [value]="lineOf(c.id).unit"
              (input)="setLine(c.id, 'unit', value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-line-add"
            [attr.aria-label]="'Add line to claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="addLine(c)"
          >
            Add line
          </button>
          <label>
            <span class="visually-hidden">Comment on claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              type="text"
              data-testid="claim-comment-text"
              [value]="commentOf(c.id)"
              (input)="setComment(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-comment-add"
            [attr.aria-label]="'Add comment to claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="addComment(c)"
          >
            Comment
          </button>
          <button
            type="button"
            data-testid="claim-open"
            [attr.aria-label]="'Open claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'open')"
          >
            Open
          </button>
          <label>
            <span class="visually-hidden">Date to settle claim of {{ c.amount }} on {{ c.date }} as of</span>
            <input
              type="date"
              data-testid="claim-settle-date"
              [value]="settleDates().get(c.id) ?? ''"
              (input)="setSettleDate(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-settle"
            [attr.aria-label]="'Settle claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'settle')"
          >
            Settle
          </button>
          <button
            type="button"
            data-testid="claim-approve"
            [attr.aria-label]="'Approve claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'approve')"
          >
            Approve
          </button>
          <button
            type="button"
            data-testid="claim-review"
            [attr.aria-label]="'Review claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'review')"
          >
            Review
          </button>
          <button
            type="button"
            data-testid="claim-resettle"
            [attr.aria-label]="'Re-settle claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'resettle')"
          >
            Re-settle
          </button>
          <label>
            <span class="visually-hidden">User to assign the review of claim of {{ c.amount }} on {{ c.date }} to</span>
            <input
              data-testid="claim-review-user"
              placeholder="Review by"
              [value]="reviewUsers().get(c.id) ?? ''"
              (input)="setReviewUser(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-review-assign"
            [attr.aria-label]="'Assign review of claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="assignReview(c)"
          >
            Assign review
          </button>
          <label>
            <span class="visually-hidden">Reason to reject claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              data-testid="claim-reject-reason"
              placeholder="Reject reason"
              [value]="rejectReasons().get(c.id) ?? ''"
              (input)="setRejectReason(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-reject"
            [attr.aria-label]="'Reject claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'reject')"
          >
            Reject
          </button>
          <button
            type="button"
            data-testid="claim-remind"
            [attr.aria-label]="'Remind claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="remind(c)"
          >
            Remind
          </button>
          <button
            type="button"
            data-testid="claim-hold"
            [attr.aria-label]="(c.held ? 'Release' : 'Hold') + ' claim of ' + c.amount + ' on ' + c.date"
            [attr.aria-pressed]="c.held"
            [disabled]="acting() === c.id"
            (click)="hold(c)"
          >
            {{ c.held ? 'Release' : 'Hold' }}
          </button>
          <button
            type="button"
            data-testid="claim-waive"
            [attr.aria-label]="'Waive late charge of claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="waive(c)"
          >
            Waive late charge
          </button>
          <button
            type="button"
            data-testid="claim-timeline"
            [attr.aria-label]="'Show timeline of claim of ' + c.amount + ' on ' + c.date"
            (click)="showTimeline(c)"
          >
            Timeline
          </button>
          @if (timelines().get(c.id); as lines) {
            <ol class="claim-timeline" [attr.aria-label]="'Timeline of claim of ' + c.amount + ' on ' + c.date">
              @for (line of lines; track $index) {
                <li data-testid="claim-timeline-line">{{ line }}</li>
              }
            </ol>
          }
          <label>
            <span class="visually-hidden">Date to defer claim of {{ c.amount }} on {{ c.date }} until</span>
            <input
              type="date"
              data-testid="claim-defer-date"
              [value]="deferDates().get(c.id) ?? ''"
              (input)="setDeferDate(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-defer"
            [attr.aria-label]="'Defer claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="defer(c)"
          >
            Defer
          </button>
          <label>
            <span class="visually-hidden">New date for claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              type="date"
              data-testid="claim-date-new"
              [value]="redates().get(c.id) ?? ''"
              (input)="setRedate(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-redate"
            [attr.aria-label]="'Re-date claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="redate(c)"
          >
            Re-date
          </button>
          <label>
            <span class="visually-hidden">New due-by for claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              type="date"
              data-testid="claim-due-by-new"
              [value]="dueBys().get(c.id) ?? ''"
              (input)="setDueByDate(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-set-due-by"
            [attr.aria-label]="'Set due-by of claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="setDueBy(c)"
          >
            Set due-by
          </button>
          <label>
            <span class="visually-hidden">Amount to split off claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              data-testid="claim-split-amount"
              inputmode="decimal"
              placeholder="Split amount"
              [value]="splitAmounts().get(c.id) ?? ''"
              (input)="setSplitAmount(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-split"
            [attr.aria-label]="'Split claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="split(c)"
          >
            Split
          </button>
          <label>
            <span class="visually-hidden">Amount to part-settle of claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              data-testid="claim-settle-part-amount"
              inputmode="decimal"
              placeholder="Part-settle amount"
              [value]="settlePartAmounts().get(c.id) ?? ''"
              (input)="setSettlePartAmount(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-settle-part"
            [attr.aria-label]="'Part-settle claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="settlePart(c)"
          >
            Part-settle
          </button>
          <label>
            <span class="visually-hidden">Kind of proof to add to claim of {{ c.amount }} on {{ c.date }}</span>
            <select data-testid="claim-proof-kind" (change)="setProofKind(c.id, selected($event))">
              <option value="" [selected]="!proofKinds().get(c.id)">Proof kind (receipt)</option>
              <option value="receipt" [selected]="proofKinds().get(c.id) === 'receipt'">receipt</option>
              <option value="photo" [selected]="proofKinds().get(c.id) === 'photo'">photo</option>
            </select>
          </label>
          <button
            type="button"
            data-testid="claim-proof"
            [attr.aria-label]="'Add a proof to claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="addProof(c)"
          >
            Add proof
          </button>
          @if (voidReasons.list().length) {
            <label>
              <span class="visually-hidden">Reason to void claim of {{ c.amount }} on {{ c.date }}</span>
              <select data-testid="claim-void-reason" (change)="setVoidReason(c.id, selected($event))">
                <option value="" [selected]="!voidReasonOf(c.id)">Void reason</option>
                @for (r of voidReasons.list(); track r.reason) {
                  <option [value]="r.reason" [selected]="voidReasonOf(c.id) === r.reason">{{ r.reason }}</option>
                }
              </select>
            </label>
          }
          <button
            type="button"
            data-testid="claim-void"
            [attr.aria-label]="'Void claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'void')"
          >
            Void
          </button>
          <button
            type="button"
            data-testid="claim-delete"
            [attr.aria-label]="'Delete claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'delete')"
          >
            Delete
          </button>
          <button
            type="button"
            data-testid="claim-restore"
            [attr.aria-label]="'Restore deleted claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="act(c, 'restore')"
          >
            Restore
          </button>
          <label>
            <span class="visually-hidden">Person to share claim of {{ c.amount }} on {{ c.date }} with</span>
            <select
              data-testid="claim-share-select"
              [value]="shareWith().get(c.id) ?? ''"
              (change)="setShareWith(c.id, selected($event))"
            >
              <option value="">Share with…</option>
              @for (p of everyone(); track p.id) {
                <option [value]="p.id">{{ p.name }}</option>
              }
            </select>
          </label>
          <label>
            <span class="visually-hidden">Share percent of claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              data-testid="claim-share-pct"
              inputmode="decimal"
              placeholder="Share %"
              [value]="sharePcts().get(c.id) ?? ''"
              (input)="setSharePct(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-share-add"
            [attr.aria-label]="'Share claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="share(c)"
          >
            Share
          </button>
          <label>
            <span class="visually-hidden">Person to move claim of {{ c.amount }} on {{ c.date }} to</span>
            <select
              data-testid="claim-reassign-to"
              [value]="reassignTo().get(c.id) ?? ''"
              (change)="setReassignTo(c.id, selected($event))"
            >
              <option value="">Move to…</option>
              @for (p of others(); track p.id) {
                <option [value]="p.id">{{ p.name }}</option>
              }
            </select>
          </label>
          <button
            type="button"
            data-testid="claim-reassign"
            [attr.aria-label]="'Move claim of ' + c.amount + ' on ' + c.date + ' to another person'"
            [disabled]="acting() === c.id"
            (click)="reassign(c)"
          >
            Move
          </button>
          <label>
            <span class="visually-hidden">New amount for claim of {{ c.amount }} on {{ c.date }}</span>
            <input
              data-testid="claim-inline-amount"
              inputmode="decimal"
              placeholder="Amount"
              [value]="inlineAmounts().get(c.id) ?? ''"
              (input)="setInlineAmount(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-inline-save"
            [attr.aria-label]="'Save amount of claim of ' + c.amount + ' on ' + c.date"
            [disabled]="acting() === c.id"
            (click)="saveInline(c)"
          >
            Save amount
          </button>
          <button
            type="button"
            data-testid="claim-edit"
            [attr.aria-label]="'Edit claim of ' + c.amount + ' on ' + c.date"
            (click)="open(c)"
          >
            Edit
          </button>
          @if (editing() === c.id) {
            <button type="button" data-testid="claim-cancel" (click)="cancel()">Cancel</button>
          }
          @if (rowError()?.id === c.id) {
            <p role="alert" data-testid="claim-error">{{ rowError()?.message }}</p>
          }
        </li>
      }
    </ul>
  `,
})
export class PersonClaims {
  protected readonly claims = inject(Claims);
  readonly personId = input.required<number>();
  readonly personName = input.required<string>();
  readonly person = input.required<Person>();
  private readonly rates = inject(Rates);
  protected readonly settings = inject(Settings);
  private readonly session = inject(Session);
  /** True when the claim has been in REVIEW past the sheet's review SLA. */
  protected isPendingLate(c: Claim): boolean {
    return pendingLate(c, this.settings.pendingSla(), this.session.today());
  }
  /** True when the claim has been in REVIEW past the sheet's review SLA. */
  protected isReviewLate(c: Claim): boolean {
    return reviewLate(c, this.settings.reviewSla(), this.session.today());
  }
  private readonly periods = inject(Periods);

  protected readonly list = computed(() => this.claims.byPerson().get(this.personId()) ?? []);
  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly ref = signal('');
  protected readonly tags = signal('');
  protected readonly templates = inject(Templates);
  /** The template chosen to add a claim from. */
  protected readonly template = signal('');

  /** A claim's tags as shown: sorted, comma and space separated. */
  protected tagText(c: Claim): string {
    return (c.tags ?? []).join(', ');
  }
  protected readonly editing = signal<number | null>(null);
  protected readonly error = signal('');
  protected readonly busy = signal(false);
  /** The refusal of the last action taken on a claim's row, shown on that row. */
  protected readonly rowError = signal<{ id: number; message: string } | null>(null);
  protected readonly acting = signal<number | null>(null);
  /** The reason typed for rejecting each pending claim, by claim id. */
  protected readonly rejectReasons = signal<ReadonlyMap<number, string>>(new Map());

  private readonly people = inject(People);
  /** The other people on the sheet a claim can be moved to. */
  protected readonly others = computed(() => this.people.list().filter((p) => p.id !== this.personId()));
  /** The person chosen to move each claim to, by claim id. */
  protected readonly reassignTo = signal<ReadonlyMap<number, string>>(new Map());

  protected setReassignTo(id: number, personId: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.reassignTo.update((m) => new Map(m).set(id, personId));
  }

  protected selected(e: Event): string {
    return (e.target as HTMLSelectElement).value;
  }

  /** Move a claim to the person chosen for it; a refusal is shown on the row. */
  protected async reassign(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const to = Number(this.reassignTo().get(c.id) ?? '');
    if (!to) {
      this.rowError.set({ id: c.id, message: 'Choose the person to move the claim to.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.reassign(c.id, to);
      this.reassignTo.update((m) => {
        const next = new Map(m);
        next.delete(c.id);
        return next;
      });
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not move the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** Everyone on the sheet a claim can be shared with (its own person is refused on sharing). */
  protected readonly everyone = computed(() => this.people.list());
  /** The person chosen to share each claim with, by claim id. */
  protected readonly shareWith = signal<ReadonlyMap<number, string>>(new Map());
  /** The share percent typed for each claim, by claim id. */
  protected readonly sharePcts = signal<ReadonlyMap<number, string>>(new Map());

  /** A claim's holders as shown: <name> <share>, comma and space separated. */
  protected shareText(c: Claim): string {
    return (c.shares ?? []).map((s) => `${s.name} ${s.share}`).join(', ');
  }

  protected setShareWith(id: number, personId: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.shareWith.update((m) => new Map(m).set(id, personId));
  }

  protected setSharePct(id: number, pct: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.sharePcts.update((m) => new Map(m).set(id, pct));
  }

  /** Share a claim with the person and percent chosen for it; a refusal is shown on the row. */
  protected async share(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const to = Number(this.shareWith().get(c.id) ?? '');
    if (!to) {
      this.rowError.set({ id: c.id, message: 'Choose the person to share the claim with.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.share(c.id, to, (this.sharePcts().get(c.id) ?? '').trim());
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not share the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The date typed to defer each claim until, by claim id. */
  protected readonly deferDates = signal<ReadonlyMap<number, string>>(new Map());

  protected setDeferDate(id: number, until: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.deferDates.update((m) => new Map(m).set(id, until));
  }

  /** Defer an OPEN claim until the date typed for it; a refusal is shown on the row. */
  protected async defer(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const until = (this.deferDates().get(c.id) ?? '').trim();
    if (!until) {
      this.rowError.set({ id: c.id, message: 'Enter the date to defer the claim until.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.defer(c.id, until);
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not defer the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The user typed to assign each claim's review to, by claim id. */
  protected readonly reviewUsers = signal<ReadonlyMap<number, string>>(new Map());

  protected setReviewUser(id: number, user: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.reviewUsers.update((m) => new Map(m).set(id, user));
  }

  /** Assign a REVIEW claim's review to the user typed for it (a steward only); a refusal is shown on the row. */
  protected async assignReview(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const user = (this.reviewUsers().get(c.id) ?? '').trim();
    if (!user) {
      this.rowError.set({ id: c.id, message: 'Enter the user to assign the review to.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.assignReview(c.id, user);
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not assign the review.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The timeline shown for each claim (its audit lines, newest first), by claim id. */
  protected readonly timelines = signal<ReadonlyMap<number, readonly string[]>>(new Map());

  /** Show a claim's timeline, re-read from the audit; a refusal is shown on the row. */
  protected async showTimeline(c: Claim): Promise<void> {
    this.rowError.update((e) => (e?.id === c.id ? null : e));
    this.timelines.update((m) => {
      const next = new Map(m);
      next.delete(c.id);
      return next;
    });
    try {
      const lines = await this.claims.timeline(c.id);
      this.timelines.update((m) => new Map(m).set(c.id, lines));
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not show the claim timeline.') });
    }
  }

  /** Hold an OPEN or PENDING claim, or release it when held; a refusal is shown on the row. */
  protected async hold(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    this.acting.set(c.id);
    try {
      await this.claims.hold(c.id);
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not hold or release the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** Waive an OPEN or PENDING claim's late charge (a steward only); a refusal is shown on the row. */
  protected async waive(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    this.acting.set(c.id);
    try {
      await this.claims.waive(c.id);
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not waive the late charge.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** Remind an OPEN or PENDING claim; a refusal is shown on the row. */
  protected async remind(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    this.acting.set(c.id);
    try {
      await this.claims.remind(c.id);
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not remind the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The new date typed for each claim, by claim id. */
  protected readonly redates = signal<ReadonlyMap<number, string>>(new Map());

  protected setRedate(id: number, date: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.redates.update((m) => new Map(m).set(id, date));
  }

  /** Re-date an OPEN or PENDING claim to the date typed for it; a refusal is shown on the row. */
  protected async redate(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const date = (this.redates().get(c.id) ?? '').trim();
    if (!date) {
      this.rowError.set({ id: c.id, message: "Enter the claim's new date." });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.redate(c.id, date);
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not re-date the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The new due-by typed for each claim, by claim id. */
  protected readonly dueBys = signal<ReadonlyMap<number, string>>(new Map());

  protected setDueByDate(id: number, date: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.dueBys.update((m) => new Map(m).set(id, date));
  }

  /** Set a DRAFT, OPEN or PENDING claim's due-by to the date typed for it; a refusal is shown on the row. */
  protected async setDueBy(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const date = (this.dueBys().get(c.id) ?? '').trim();
    if (!date) {
      this.rowError.set({ id: c.id, message: "Enter the claim's new due-by." });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.setDueBy(c.id, date);
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, "Could not set the claim's due-by.") });
    } finally {
      this.acting.set(null);
    }
  }

  /** The amount typed to split off each claim, by claim id. */
  protected readonly inlineAmounts = signal<ReadonlyMap<number, string>>(new Map());

  protected setInlineAmount(id: number, amount: string): void {
    if (this.rowError()?.id === id) this.rowError.set(null);
    this.inlineAmounts.update((m) => new Map(m).set(id, amount));
  }

  /** Change a DRAFT claim's amount in its row, by the claim form's rules (keeping its date, note and
   *  correction); a refusal is shown on the row. */
  protected async saveInline(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const amount = (this.inlineAmounts().get(c.id) ?? '').trim();
    if (!amount) {
      this.rowError.set({ id: c.id, message: 'Enter an amount.' });
      return;
    }
    if (!AMOUNT.test(amount)) {
      this.rowError.set({ id: c.id, message: 'Enter an amount with up to two decimals.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.edit(c.id, { amount, date: c.date, note: c.note, corrects: c.corrects ?? '', ref: c.ref ?? '', tags: (c.tags ?? []).join(',') });
      this.inlineAmounts.update((m) => {
        const next = new Map(m);
        next.delete(c.id);
        return next;
      });
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not save the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  protected readonly splitAmounts = signal<ReadonlyMap<number, string>>(new Map());

  protected setSplitAmount(id: number, amount: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.splitAmounts.update((m) => new Map(m).set(id, amount));
  }

  /** Split the amount typed off an OPEN claim; a refusal is shown on the row. */
  protected async split(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const amount = (this.splitAmounts().get(c.id) ?? '').trim();
    if (!amount) {
      this.rowError.set({ id: c.id, message: 'Enter the amount to split off.' });
      return;
    }
    if (!AMOUNT.test(amount)) {
      this.rowError.set({ id: c.id, message: 'Enter an amount with up to two decimals.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.split(c.id, amount);
      this.splitAmounts.update((m) => {
        const next = new Map(m);
        next.delete(c.id);
        return next;
      });
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not split the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  protected readonly settlePartAmounts = signal<ReadonlyMap<number, string>>(new Map());

  protected setSettlePartAmount(id: number, amount: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.settlePartAmounts.update((m) => new Map(m).set(id, amount));
  }

  /** Split the amount typed off an OPEN claim and settle it at once; a refusal is shown on the row. */
  protected async settlePart(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const amount = (this.settlePartAmounts().get(c.id) ?? '').trim();
    if (!amount) {
      this.rowError.set({ id: c.id, message: 'Enter the amount to settle.' });
      return;
    }
    if (!AMOUNT.test(amount)) {
      this.rowError.set({ id: c.id, message: 'Enter an amount with up to two decimals.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.settlePart(c.id, amount);
      this.settlePartAmounts.update((m) => {
        const next = new Map(m);
        next.delete(c.id);
        return next;
      });
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not part-settle the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The line typed for each claim, by claim id. */
  protected readonly lineInputs = signal<ReadonlyMap<number, LineInput>>(new Map());

  protected lineOf(id: number): LineInput {
    return this.lineInputs().get(id) ?? EMPTY_LINE;
  }

  protected setLine(id: number, field: keyof LineInput, text: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.lineInputs.update((m) => new Map(m).set(id, { ...this.lineOf(id), [field]: text }));
  }

  /** Add the line typed for the claim; an invalid line or a refusal is shown on the row. */
  protected async addLine(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const line = this.lineOf(c.id);
    const label = line.label.trim();
    const qty = line.qty.trim();
    const unit = line.unit.trim();
    const invalid = !label
      ? 'Enter a label.'
      : !/^\d{1,6}$/.test(qty) || Number(qty) < 1
        ? 'Enter a quantity as a whole number of at least 1.'
        : !/^\d{1,10}(\.\d{1,2})?$/.test(unit)
          ? 'Enter a unit amount with up to two decimals.'
          : null;
    if (invalid) {
      this.rowError.set({ id: c.id, message: invalid });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.addLine(c.id, { label, qty, unit });
      this.lineInputs.update((m) => new Map(m).set(c.id, EMPTY_LINE));
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not add the line.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The comment typed for each claim, by claim id. */
  protected readonly commentTexts = signal<ReadonlyMap<number, string>>(new Map());

  protected commentOf(id: number): string {
    return this.commentTexts().get(id) ?? '';
  }

  protected setComment(id: number, text: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.commentTexts.update((m) => new Map(m).set(id, text));
  }

  /** Comment the claim with the text typed for it; a blank comment or a refusal is shown on the row. */
  protected async addComment(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    const text = this.commentOf(c.id).trim();
    if (!text) {
      this.rowError.set({ id: c.id, message: 'Enter a comment.' });
      return;
    }
    this.acting.set(c.id);
    try {
      await this.claims.addComment(c.id, text);
      this.commentTexts.update((m) => new Map(m).set(c.id, ''));
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not add the comment.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** The proof kind chosen per claim id (blank: none chosen, a receipt). */
  protected readonly proofKinds = signal<ReadonlyMap<number, string>>(new Map());

  protected setProofKind(id: number, kind: string): void {
    this.proofKinds.update((m) => new Map(m).set(id, kind));
    this.rowError.update((e) => (e?.id === id ? null : e));
  }

  /** Add one proof of the chosen kind to the claim; a refusal is shown on the row. The choice is
   *  cleared once the proof is added. */
  protected async addProof(c: Claim): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    this.acting.set(c.id);
    try {
      await this.claims.addProof(c.id, this.proofKinds().get(c.id) ?? '');
      this.proofKinds.update((m) => {
        const next = new Map(m);
        next.delete(c.id);
        return next;
      });
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not add a proof.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** True when the claim was last deferred until a date after the sheet's today (whatever its
   *  status now) and no statement binds it (the deferral takes effect once the binding ends); only
   *  an OPEN one is held out of the totals (see `deferred` in claims.ts). */
  protected isDeferred(c: Claim): boolean {
    const today = this.session.today();
    return !c.stated && c.deferredUntil !== null && today !== null && today < c.deferredUntil;
  }

  protected readonly voidReasons = inject(VoidReasons);
  /** The reason chosen for voiding each claim, by claim id. */
  protected readonly voidChoices = signal<ReadonlyMap<number, string>>(new Map());

  protected voidReasonOf(id: number): string {
    return this.voidChoices().get(id) ?? '';
  }

  protected setVoidReason(id: number, reason: string): void {
    this.voidChoices.update((m) => new Map(m).set(id, reason));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** The date typed to settle each claim as of (blank: the sheet's today), by claim id. */
  protected readonly settleDates = signal<ReadonlyMap<number, string>>(new Map());

  protected setSettleDate(id: number, on: string): void {
    this.rowError.update((e) => (e?.id === id ? null : e));
    this.settleDates.update((m) => new Map(m).set(id, on));
  }

  protected setRejectReason(id: number, reason: string): void {
    this.rejectReasons.update((m) => new Map(m).set(id, reason));
  }

  /** Open, settle, re-settle, approve, reject, void, delete or restore a claim; a change its status does not allow is refused on the row. */
  protected async act(c: Claim, action: ClaimAction): Promise<void> {
    if (this.acting() !== null) return;
    this.rowError.set(null);
    this.acting.set(c.id);
    try {
      const reason = action === 'reject' ? (this.rejectReasons().get(c.id) ?? '').trim()
        : action === 'void' ? this.voidReasonOf(c.id) : '';
      const on = action === 'settle' ? (this.settleDates().get(c.id) ?? '').trim() : '';
      await this.claims.changeStatus(c.id, action, reason, on);
      if (action === 'settle') this.setSettleDate(c.id, '');
      if (action === 'reject') this.setRejectReason(c.id, '');
      if (action === 'void') {
        this.voidChoices.update((m) => { const n = new Map(m); n.delete(c.id); return n; });
        void this.voidReasons.reload();
      }
    } catch (err) {
      this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not change the claim.') });
    } finally {
      this.acting.set(null);
    }
  }

  /** A settled claim's due as fixed when it was settled; otherwise the claim's amount times its
   *  person's rate for the grade in force on the claim's date, in force on that date / 100, rounded half to even; n/a when none applies. */
  protected due(c: Claim): string {
    const cents = claimDueCents(c, gradeOn(this.person(), c.date), this.rates.chain(), this.settings.floorOn(), this.settings.late());
    return cents === undefined ? 'n/a' : money(cents);
  }

  /** True when the claim is OPEN or PENDING and past its due-by on the sheet's today. */
  protected isOverdue(c: Claim): boolean {
    return overdue(c, this.session.today(), lateFrom(c, gradeOn(this.person(), c.date), this.settings.late()));
  }

  /** The name of the period whose dates contain the claim's due-by; empty when none does. */
  protected period(c: Claim): string {
    return periodOf(this.periods.list(), c.dueBy)?.name ?? '';
  }

  protected checked(e: Event): boolean {
    return (e.target as HTMLInputElement).checked;
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  /** The lock request of the editor being opened; a save waits for it. Resolves false when refused. */
  private lockPending: Promise<boolean> | null = null;
  /** The sheet's today the editor was last seen under; a changed today releases every lock. */
  private seenToday: string | null | undefined = undefined;

  constructor() {
    // On every read of the store, show again the editor this user holds open on one of these claims.
    effect(() => {
      this.claims.loaded();
      untracked(() => this.restore());
    });
    // A changed today releases every lock on the sheet, so an editor open here closes.
    effect(() => {
      const today = this.session.realToday();
      untracked(() => {
        if (this.seenToday !== undefined && this.seenToday !== today && this.editing() !== null && this.lockPending === null) {
          this.reset();
        }
        this.seenToday = today;
      });
    });
  }

  private restore(): void {
    if (this.editing() !== null || this.lockPending !== null) return;
    const me = this.session.user();
    const held = this.list().find((c) => c.status === 'DRAFT' && me !== null && c.lockedBy === me);
    if (held) this.fill(held);
  }

  private fill(c: Claim): void {
    this.editing.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects ?? '');
    this.ref.set(c.ref ?? '');
    this.tags.set(this.tagText(c));
    this.error.set('');
  }

  /** Open the claim's editor, locking the claim for every other user until it is saved or cancelled.
   *  A claim that cannot be edited (not a draft, in a closed period, held by another user) is refused
   *  on the row and takes no lock; the editor shows once the store grants the lock. */
  protected async open(c: Claim): Promise<void> {
    this.rowError.set(null);
    if (c.status !== 'DRAFT') {
      // Only a draft can change; an open claim is voided and a new one added instead.
      this.rowError.set({ id: c.id, message: 'Only a draft claim can be edited; void it and add a new one.' });
      return;
    }
    const closed = periodOf(this.periods.list(), c.dueBy);
    if (closed?.closed) {
      this.rowError.set({ id: c.id, message: `Period ${closed.name} is closed; its claims cannot change.` });
      return;
    }
    const me = this.session.user();
    if (c.lockedBy !== null && c.lockedBy !== undefined && c.lockedBy !== me) {
      this.rowError.set({ id: c.id, message: `This claim is being edited by ${c.lockedBy}.` });
      return;
    }
    const before = {
      editing: this.editing(),
      amount: this.amount(),
      date: this.date(),
      note: this.note(),
      corrects: this.corrects(),
      ref: this.ref(),
      tags: this.tags(),
    };
    const pending = this.claims.lock(c.id).then(
      () => {
        // Show the claim in the editor, keeping any field typed while the lock was asked for.
        this.editing.set(c.id);
        if (this.amount() === before.amount) this.amount.set(c.amount);
        if (this.date() === before.date) this.date.set(c.date);
        if (this.note() === before.note) this.note.set(c.note);
        if (this.corrects() === before.corrects) this.corrects.set(c.corrects ?? '');
        if (this.ref() === before.ref) this.ref.set(c.ref ?? '');
        if (this.tags() === before.tags) this.tags.set(this.tagText(c));
        this.error.set('');
        return true;
      },
      (err: unknown) => {
        // Refused: the form goes back to what it was, and nothing is locked.
        this.amount.set(before.amount);
        this.date.set(before.date);
        this.note.set(before.note);
        this.corrects.set(before.corrects);
        this.ref.set(before.ref);
        this.tags.set(before.tags);
        this.rowError.set({ id: c.id, message: errorMessage(err, 'Could not open the claim for editing.') });
        return false;
      },
    );
    this.lockPending = pending;
    const ok = await pending;
    if (this.lockPending === pending) this.lockPending = null;
    // Opening another claim's editor gives up the one held before.
    if (ok && before.editing !== null && before.editing !== c.id) void this.claims.unlock(before.editing).catch(() => undefined);
  }

  /** Close the editor without saving, releasing the claim's lock. */
  protected cancel(): void {
    const id = this.editing();
    this.reset();
    if (id !== null) void this.claims.unlock(id).catch(() => undefined);
  }

  protected reset(): void {
    this.editing.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.corrects.set('');
    this.ref.set('');
    this.tags.set('');
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    // A save waits for the editor's lock; a refused lock leaves nothing to save.
    if (this.lockPending !== null && !(await this.lockPending)) return;
    const amount = this.amount().trim();
    if (!amount) {
      this.error.set('Enter an amount.');
      return;
    }
    if (!AMOUNT.test(amount)) {
      this.error.set('Enter an amount with up to two decimals.');
      return;
    }
    const values = { amount, date: this.date().trim(), note: this.note().trim(), corrects: this.corrects().trim(),
      ref: this.ref().trim(),
      tags: this.tags().trim(),
    };
    const id = this.editing();
    this.busy.set(true);
    try {
      if (id === null) await this.claims.add(this.personId(), values);
      else await this.claims.edit(id, values);
      this.reset();
    } catch (err) {
      const message = errorMessage(err, 'Could not save the claim.');
      // A claim with lines takes its amount from them: a new amount can never be saved in its
      // editor, so the editor closes (releasing the lock) and the form is back to adding.
      const edited = id === null ? undefined : this.list().find((c) => c.id === id);
      if (id !== null && edited && edited.lines?.length && edited.amount !== amount) {
        this.reset();
        void this.claims.unlock(id).catch(() => undefined);
      }
      this.error.set(message);
    } finally {
      this.busy.set(false);
    }
  }

  /** Add a DRAFT claim from the chosen template, with its amount and note as they are now and the
   *  claim form's default date; a refusal is shown on the claim form. */
  protected async addFromTemplate(): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    const name = this.template();
    if (!name) {
      this.error.set('Choose a template.');
      return;
    }
    this.busy.set(true);
    try {
      await this.templates.addClaim(this.personId(), name);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not add the claim from the template.'));
    } finally {
      this.busy.set(false);
    }
  }
}
