import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { CLAIM_AMOUNT_PATTERN, Claim, ClaimAction, Claims, cents, shownTags, overdue, reviewLate, pendingLate } from '../../core/claims';
import { GradeFrom, People, gradeIn } from '../../core/people';
import { Figures } from '../../core/figures';
import { Periods } from '../../core/periods';
import { Session } from '../../core/session';
import { PROOF_KINDS, Settings } from '../../core/settings';
import { VoidReasons } from '../../core/void-reasons';
import { Templates } from '../../core/templates';
import { AuditLog } from '../../core/audit-log';

// One person's claims: a form that adds a claim or edits the one opened, and the list, newest first.
@Component({
  selector: 'app-person-claims',
  template: `
    <form (submit)="submit($event)" [attr.aria-label]="'Claim for ' + personName()">
      <label [for]="'claim-amount-' + personId()">Amount</label>
      <input
        [id]="'claim-amount-' + personId()"
        inputmode="decimal"
        data-testid="claim-form-amount"
        [value]="amount()"
        (input)="amount.set(value($event)); error.set('')"
      />
      <label [for]="'claim-date-' + personId()">Date</label>
      <input
        [id]="'claim-date-' + personId()"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="date.set(value($event)); error.set('')"
      />
      <label [for]="'claim-note-' + personId()">Note</label>
      <input
        [id]="'claim-note-' + personId()"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set(value($event)); error.set('')"
      />
      <label [for]="'claim-corrects-' + personId()">Corrects claim no.</label>
      <input
        [id]="'claim-corrects-' + personId()"
        data-testid="claim-form-corrects"
        [value]="corrects()"
        (input)="corrects.set(value($event)); error.set('')"
      />
      <label [for]="'claim-ref-' + personId()">Reference</label>
      <input
        [id]="'claim-ref-' + personId()"
        data-testid="claim-form-ref"
        [value]="ref()"
        (input)="ref.set(value($event)); error.set('')"
      />
      <label [for]="'claim-tags-' + personId()">Tags (comma separated)</label>
      <input
        [id]="'claim-tags-' + personId()"
        data-testid="claim-form-tags"
        [value]="tags()"
        (input)="tags.set(value($event)); error.set('')"
      />
      <button type="submit" data-testid="claim-form-submit">
        {{ editing() ? 'Save claim' : 'Add claim' }}
      </button>
      @if (editing()) {
        <button type="button" data-testid="claim-form-cancel" (click)="cancel()">Cancel</button>
      }
    </form>
    <div>
      <label [for]="'claim-template-' + personId()">Template</label>
      <select
        [id]="'claim-template-' + personId()"
        data-testid="claim-template-select"
        (change)="template.set(value($event)); error.set('')"
      >
        <option value="" [selected]="!template()">Choose a template</option>
        @for (t of templates.list(); track t.name) {
          <option [value]="t.name" [selected]="template() === t.name">{{ t.name }}</option>
        }
      </select>
      <button type="button" data-testid="claim-template-add" (click)="addFromTemplate()"
        [attr.aria-label]="'Add a claim from the template for ' + personName()">Add from template</button>
    </div>
    @if (error()) {
      <p role="alert" data-testid="claim-form-error">{{ error() }}</p>
    }
    <ul data-testid="claim-list">
      @for (c of claims(); track c.id) {
        <li [attr.data-testid]="'claim-row-' + c.id">
          <input
            type="checkbox"
            data-testid="claim-select"
            [attr.aria-label]="'Select claim of ' + c.amount + ' on ' + c.date"
            [checked]="store.selected().has(c.id)"
            (change)="store.select(c.id, checked($event))"
          />
          @if (c.number) {<span aria-hidden="true">#</span>}<span data-testid="claim-number">{{ c.number }}</span>
          <span data-testid="claim-amount">{{ c.amount }}</span>
          on <span data-testid="claim-date">{{ c.date }}</span>
          <span data-testid="claim-note">{{ c.note }}</span>
          @if (c.corrects) {<span> corrects #</span>}<span data-testid="claim-corrects">{{ c.corrects }}</span>
          @if (c.ref) {<span> ref </span>}<span data-testid="claim-ref">{{ c.ref }}</span>
          @if (c.tags) {<span> tags </span>}<span data-testid="claim-tags">{{ shownTags(c) }}</span>
          — due <span data-testid="claim-due">{{ due(c) }}</span>
          — policy <span data-testid="claim-policy">{{ settings.policyVersionOn(c.date) }}</span>
          — due by <span data-testid="claim-due-by">{{ c.dueBy }}</span>
          — overdue <span data-testid="claim-overdue">{{ isOverdue(c) ? 'yes' : 'no' }}</span>
          — period <span data-testid="claim-period">{{ periods.containing(c.dueBy)?.name ?? '' }}</span>
          — review late <span data-testid="claim-review-late">{{ isReviewLate(c) ? 'yes' : 'no' }}</span>
          — pending late <span data-testid="claim-pending-late">{{ isPendingLate(c) ? 'yes' : 'no' }}</span>
          — late entry <span data-testid="claim-late-entry">{{ c.lateEntry ? 'yes' : 'no' }}</span>
          — stated <span data-testid="claim-stated">{{ c.stated ? 'yes' : 'no' }}</span>
          — deferred <span data-testid="claim-deferred">{{ isDeferred(c) ? 'yes' : 'no' }}</span>
          @if (c.deferredUntil) {<span> until </span>}<span data-testid="claim-deferred-until">{{ c.deferredUntil }}</span>
          — <span data-testid="claim-status">{{ c.status }}</span>
          @if (c.reviewAssigned) {<span> review assigned to </span>}<span data-testid="claim-review-assigned">{{ c.reviewAssigned ?? '' }}</span>
          @if (c.openedBy) {<span> opened by </span>}<span data-testid="claim-opened-by">{{ c.openedBy }}</span>
          @if (c.splitFrom) {<span> split from #</span>}<span data-testid="claim-split-from">{{ c.splitFrom }}</span>
          — proofs <span data-testid="claim-proofs">{{ c.proofs ?? 0 }}</span>
          (receipt <span data-testid="claim-proofs-receipt">{{ c.proofsReceipt ?? c.proofs ?? 0 }}</span>,
          photo <span data-testid="claim-proofs-photo">{{ c.proofsPhoto ?? 0 }}</span>)
          <label [for]="'claim-proof-kind-' + c.id">Proof kind</label>
          <select
            [id]="'claim-proof-kind-' + c.id"
            data-testid="claim-proof-kind"
            (change)="setProofKind(c.id, value($event))"
          >
            <option value="" [selected]="!proofKind()[c.id]">Choose a kind (receipt)</option>
            @for (k of proofKinds; track k) {
              <option [value]="k" [selected]="proofKind()[c.id] === k">{{ k }}</option>
            }
          </select>
          <button type="button" data-testid="claim-proof" (click)="addProof(c)"
            [attr.aria-label]="'Add a proof to claim of ' + c.amount + ' on ' + c.date">Add proof</button>
          <button type="button" data-testid="claim-open" (click)="act(c, 'open')"
            [attr.aria-label]="'Open claim of ' + c.amount + ' on ' + c.date">Open</button>
          <label [for]="'claim-settle-date-' + c.id">Settle as of</label>
          <input
            [id]="'claim-settle-date-' + c.id"
            type="date"
            data-testid="claim-settle-date"
            [value]="settleDate()[c.id] ?? ''"
            (input)="setSettleDate(c.id, value($event))"
          />
          <button type="button" data-testid="claim-settle" (click)="act(c, 'settle')"
            [attr.aria-label]="'Settle claim of ' + c.amount + ' on ' + c.date">Settle</button>
          @if (voidReasons.list().length) {
            <label [for]="'claim-void-reason-' + c.id">Void reason</label>
            <select
              [id]="'claim-void-reason-' + c.id"
              data-testid="claim-void-reason"
              (change)="setVoidReason(c.id, value($event))"
            >
              <option value="" [selected]="!voidReason()[c.id]">Choose a reason</option>
              @for (r of voidReasons.list(); track r) {
                <option [value]="r" [selected]="voidReason()[c.id] === r">{{ r }}</option>
              }
            </select>
          }
          <button type="button" data-testid="claim-void" (click)="act(c, 'void')"
            [attr.aria-label]="'Void claim of ' + c.amount + ' on ' + c.date">Void</button>
          <button type="button" data-testid="claim-delete" (click)="act(c, 'delete')"
            [attr.aria-label]="'Delete claim of ' + c.amount + ' on ' + c.date">Delete</button>
          <button type="button" data-testid="claim-restore" (click)="act(c, 'restore')"
            [attr.aria-label]="'Restore claim of ' + c.amount + ' on ' + c.date">Restore</button>
          <button type="button" data-testid="claim-resettle" (click)="act(c, 'resettle')"
            [attr.aria-label]="'Re-settle claim of ' + c.amount + ' on ' + c.date">Re-settle</button>
          <button type="button" data-testid="claim-approve" (click)="act(c, 'approve')"
            [attr.aria-label]="'Approve claim of ' + c.amount + ' on ' + c.date">Approve</button>
          <button type="button" data-testid="claim-review" (click)="act(c, 'review')"
            [attr.aria-label]="'Review claim of ' + c.amount + ' on ' + c.date">Review</button>
          — waived <span data-testid="claim-waived">{{ c.waived ? 'yes' : 'no' }}</span>
          <button type="button" data-testid="claim-waive" (click)="waive(c)"
            [attr.aria-label]="'Waive late charge of claim of ' + c.amount + ' on ' + c.date">Waive late charge</button>
          — held <span data-testid="claim-held">{{ c.held ? 'yes' : 'no' }}</span>
          <button type="button" data-testid="claim-hold" (click)="hold(c)"
            [attr.aria-label]="(c.held ? 'Release' : 'Hold') + ' claim of ' + c.amount + ' on ' + c.date">{{ c.held ? 'Release' : 'Hold' }}</button>
          — reminded <span data-testid="claim-reminded">{{ c.reminded ?? '' }}</span>
          <button type="button" data-testid="claim-remind" (click)="remind(c)"
            [attr.aria-label]="'Remind claim of ' + c.amount + ' on ' + c.date">Remind</button>
          <label [for]="'claim-defer-date-' + c.id">Defer until</label>
          <input
            [id]="'claim-defer-date-' + c.id"
            type="date"
            data-testid="claim-defer-date"
            [value]="deferDate()[c.id] ?? ''"
            (input)="setDeferDate(c.id, value($event))"
          />
          <button type="button" data-testid="claim-defer" (click)="defer(c)"
            [attr.aria-label]="'Defer claim of ' + c.amount + ' on ' + c.date">Defer</button>
          <label [for]="'claim-review-user-' + c.id">Reviewer</label>
          <input
            [id]="'claim-review-user-' + c.id"
            data-testid="claim-review-user"
            [value]="reviewUser()[c.id] ?? ''"
            (input)="setReviewUser(c.id, value($event))"
          />
          <button type="button" data-testid="claim-review-assign" (click)="assignReview(c)"
            [attr.aria-label]="'Assign review of claim of ' + c.amount + ' on ' + c.date">Assign review</button>
          <label [for]="'claim-date-new-' + c.id">New date</label>
          <input
            [id]="'claim-date-new-' + c.id"
            type="date"
            data-testid="claim-date-new"
            [value]="newDate()[c.id] ?? ''"
            (input)="setNewDate(c.id, value($event))"
          />
          <button type="button" data-testid="claim-redate" (click)="redate(c)"
            [attr.aria-label]="'Re-date claim of ' + c.amount + ' on ' + c.date">Re-date</button>
          <label [for]="'claim-due-by-new-' + c.id">New due-by</label>
          <input
            [id]="'claim-due-by-new-' + c.id"
            type="date"
            data-testid="claim-due-by-new"
            [value]="newDueBy()[c.id] ?? ''"
            (input)="setNewDueBy(c.id, value($event))"
          />
          <button type="button" data-testid="claim-set-due-by" (click)="setDueBy(c)"
            [attr.aria-label]="'Set due-by of claim of ' + c.amount + ' on ' + c.date">Set due-by</button>
          <label [for]="'claim-split-amount-' + c.id">Split off</label>
          <input
            [id]="'claim-split-amount-' + c.id"
            inputmode="decimal"
            data-testid="claim-split-amount"
            [value]="splitAmount()[c.id] ?? ''"
            (input)="setSplitAmount(c.id, value($event))"
          />
          <button type="button" data-testid="claim-split" (click)="split(c)"
            [attr.aria-label]="'Split an amount off claim of ' + c.amount + ' on ' + c.date">Split</button>
          <label [for]="'claim-settle-part-amount-' + c.id">Settle part</label>
          <input
            [id]="'claim-settle-part-amount-' + c.id"
            inputmode="decimal"
            data-testid="claim-settle-part-amount"
            [value]="settlePartAmount()[c.id] ?? ''"
            (input)="setSettlePartAmount(c.id, value($event))"
          />
          <button type="button" data-testid="claim-settle-part" (click)="settlePart(c)"
            [attr.aria-label]="'Settle part of claim of ' + c.amount + ' on ' + c.date">Settle part</button>
          <label [for]="'claim-reject-reason-' + c.id">Reason</label>
          <input
            [id]="'claim-reject-reason-' + c.id"
            data-testid="claim-reject-reason"
            [value]="rejectReason()[c.id] ?? ''"
            (input)="setReason(c.id, value($event))"
          />
          <button type="button" data-testid="claim-reject" (click)="act(c, 'reject')"
            [attr.aria-label]="'Reject claim of ' + c.amount + ' on ' + c.date">Reject</button>
          <button
            type="button"
            data-testid="claim-edit"
            [attr.aria-label]="'Edit claim of ' + c.amount + ' on ' + c.date"
            (click)="open(c)"
          >
            Edit
          </button>
          <label [for]="'claim-inline-amount-' + c.id">New amount</label>
          <input
            [id]="'claim-inline-amount-' + c.id"
            inputmode="decimal"
            data-testid="claim-inline-amount"
            [value]="inlineAmount()[c.id] ?? ''"
            (input)="setInlineAmount(c.id, value($event))"
          />
          <button type="button" data-testid="claim-inline-save" (click)="saveInline(c)"
            [attr.aria-label]="'Save the new amount of claim of ' + c.amount + ' on ' + c.date">Save amount</button>
          — shared with <span data-testid="claim-shares">{{ sharesShown(c) }}</span>
          <label [for]="'claim-share-select-' + c.id">Share with</label>
          <select
            [id]="'claim-share-select-' + c.id"
            data-testid="claim-share-select"
            (change)="setShareWith(c.id, value($event))"
          >
            <option value="" [selected]="!shareWith()[c.id]">Choose a person</option>
            @for (o of everyone(); track o.id) {
              <option [value]="o.id" [selected]="shareWith()[c.id] === o.id">{{ o.name }}</option>
            }
          </select>
          <label [for]="'claim-share-pct-' + c.id">Share (%)</label>
          <input
            [id]="'claim-share-pct-' + c.id"
            inputmode="decimal"
            data-testid="claim-share-pct"
            [value]="sharePct()[c.id] ?? ''"
            (input)="setSharePct(c.id, value($event))"
          />
          <button type="button" data-testid="claim-share-add" (click)="share(c)"
            [attr.aria-label]="'Share claim of ' + c.amount + ' on ' + c.date">Share</button>
          <label [for]="'claim-reassign-to-' + c.id">Move to</label>
          <select
            [id]="'claim-reassign-to-' + c.id"
            data-testid="claim-reassign-to"
            (change)="setReassignTo(c.id, value($event))"
          >
            <option value="" [selected]="!reassignTo()[c.id]">Choose a person</option>
            @for (o of others(); track o.id) {
              <option [value]="o.id" [selected]="reassignTo()[c.id] === o.id">{{ o.name }}</option>
            }
          </select>
          <button type="button" data-testid="claim-reassign" (click)="reassign(c)"
            [attr.aria-label]="'Move claim of ' + c.amount + ' on ' + c.date + ' to another person'">Move</button>
          @if (editing() === c.id) {
            <button type="button" data-testid="claim-cancel" (click)="cancel()">Cancel</button>
          }
          <ol data-testid="claim-log" [attr.aria-label]="'Status log of claim of ' + c.amount + ' on ' + c.date">
            @for (line of c.log ?? []; track $index) {
              <li data-testid="claim-log-line">{{ line }}</li>
            }
          </ol>
          <span>Batch <strong data-testid="claim-batch">{{ c.batch ?? '' }}</strong></span>
          <ol data-testid="claim-comments" [attr.aria-label]="'Comments on claim of ' + c.amount + ' on ' + c.date">
            @for (line of c.comments ?? []; track $index) {
              <li data-testid="claim-comments-line">{{ line }}</li>
            }
          </ol>
          <button type="button" data-testid="claim-timeline" (click)="showTimeline(c)"
            [attr.aria-label]="'Show timeline of claim of ' + c.amount + ' on ' + c.date">Timeline</button>
          @if (timeline()[c.id]; as lines) {
            <ol data-testid="claim-timeline-lines" [attr.aria-label]="'Timeline of claim of ' + c.amount + ' on ' + c.date">
              @for (line of lines; track $index) {
                <li data-testid="claim-timeline-line">{{ line }}</li>
              }
            </ol>
          }
          @if (timelineError()[c.id]) {
            <p role="alert" data-testid="claim-timeline-error">{{ timelineError()[c.id] }}</p>
          }
          <ol data-testid="claim-lines" [attr.aria-label]="'Lines of claim of ' + c.amount + ' on ' + c.date">
            @for (line of c.lines ?? []; track $index) {
              <li data-testid="claim-lines-line">{{ line }}</li>
            }
          </ol>
          <label [for]="'claim-line-label-' + c.id">Line label</label>
          <input
            [id]="'claim-line-label-' + c.id"
            data-testid="claim-line-label"
            [value]="lineDraft()[c.id]?.label ?? ''"
            (input)="setLineField(c.id, 'label', value($event))"
          />
          <label [for]="'claim-line-qty-' + c.id">Quantity</label>
          <input
            [id]="'claim-line-qty-' + c.id"
            inputmode="numeric"
            data-testid="claim-line-qty"
            [value]="lineDraft()[c.id]?.qty ?? ''"
            (input)="setLineField(c.id, 'qty', value($event))"
          />
          <label [for]="'claim-line-unit-' + c.id">Unit amount</label>
          <input
            [id]="'claim-line-unit-' + c.id"
            inputmode="decimal"
            data-testid="claim-line-unit"
            [value]="lineDraft()[c.id]?.unit ?? ''"
            (input)="setLineField(c.id, 'unit', value($event))"
          />
          <button type="button" data-testid="claim-line-add" (click)="addLine(c)"
            [attr.aria-label]="'Add a line to claim of ' + c.amount + ' on ' + c.date">Add line</button>
          <label [for]="'claim-comment-text-' + c.id">Comment</label>
          <input
            [id]="'claim-comment-text-' + c.id"
            data-testid="claim-comment-text"
            [value]="commentText()[c.id] ?? ''"
            (input)="setCommentText(c.id, value($event))"
          />
          <button type="button" data-testid="claim-comment-add" (click)="comment(c)"
            [attr.aria-label]="'Comment claim of ' + c.amount + ' on ' + c.date">Add comment</button>
          @if (rowError()[c.id]; as message) {
            <p role="alert" data-testid="claim-error">{{ message }}</p>
          }
        </li>
      }
    </ul>
  `,
})
export class PersonClaims {
  readonly personId = input.required<string>();
  readonly personName = input.required<string>();
  /** The person's dated grades: a claim uses the one in force on its date. */
  readonly grades = input.required<GradeFrom[]>();

  protected readonly store = inject(Claims);
  private readonly session = inject(Session);
  protected readonly periods = inject(Periods);
  private readonly figures = inject(Figures);
  protected readonly settings = inject(Settings);
  private readonly people = inject(People);
  /** The other people on the sheet a claim can be moved to. */
  protected readonly others = computed(() => this.people.list().filter((p) => p.id !== this.personId()));
  /** Everyone on the sheet a claim can be shared with (its own person is refused). */
  protected readonly everyone = computed(() => this.people.list());
  /** The person chosen to share a claim with, by claim id. */
  protected readonly shareWith = signal<Record<string, string>>({});
  /** The share typed for a claim, by claim id. */
  protected readonly sharePct = signal<Record<string, string>>({});
  /** The person chosen to move a claim to, by claim id. */
  protected readonly reassignTo = signal<Record<string, string>>({});

  protected readonly claims = computed(() => this.store.list().filter((c) => c.personId === this.personId()));
  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly ref = signal('');
  protected readonly tags = signal('');
  protected readonly editing = signal<string | null>(null);
  protected readonly error = signal('');
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);
  /** The refusal shown on a claim's row, by claim id. */
  protected readonly rowError = signal<Record<string, string>>({});
  private readonly auditLog = inject(AuditLog);
  /** Each claim's timeline as last shown (by claim id). */
  protected readonly timeline = signal<Record<string, string[]>>({});
  protected readonly timelineError = signal<Record<string, string>>({});
  /** Counts timeline presses per claim, so only the latest press's answer is shown. */
  private readonly timelineSeq: Record<string, number> = {};

  /** Shows the claim's timeline afresh: the old lines are gone while it is read. */
  protected async showTimeline(c: Claim): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet) return;
    const mine = (this.timelineSeq[c.id] = (this.timelineSeq[c.id] ?? 0) + 1);
    this.timeline.update((t) => {
      const { [c.id]: _, ...rest } = t;
      return rest;
    });
    this.timelineError.update((e) => ({ ...e, [c.id]: '' }));
    try {
      const lines = await this.auditLog.claimTimeline(sheet.id, this.session.user() ?? '', c.id);
      if (mine === this.timelineSeq[c.id]) this.timeline.update((t) => ({ ...t, [c.id]: lines }));
    } catch {
      if (mine === this.timelineSeq[c.id]) {
        this.timelineError.update((e) => ({ ...e, [c.id]: 'The timeline could not be read.' }));
      }
    }
  }

  /** The date typed to defer a claim until, by claim id. */
  protected readonly deferDate = signal<Record<string, string>>({});
  /** The date typed to settle a claim as of, by claim id ("" or none: now). */
  protected readonly settleDate = signal<Record<string, string>>({});
  /** The user typed to assign a claim's review to, by claim id. */
  protected readonly reviewUser = signal<Record<string, string>>({});
  /** The new date typed to re-date a claim to, by claim id. */
  protected readonly newDate = signal<Record<string, string>>({});
  /** The due-by typed to set a claim's due-by to, by claim id. */
  protected readonly newDueBy = signal<Record<string, string>>({});
  /** The amount typed to part-settle off a claim, by claim id. */
  protected readonly settlePartAmount = signal<Record<string, string>>({});
  /** The amount typed to split off a claim, by claim id. */
  protected readonly splitAmount = signal<Record<string, string>>({});
  /** The amount typed to change a DRAFT claim's amount in its row, by claim id. */
  protected readonly inlineAmount = signal<Record<string, string>>({});
  /** The comment typed for a claim, by claim id. */
  protected readonly commentText = signal<Record<string, string>>({});
  /** The line typed for a claim, by claim id. */
  protected readonly lineDraft = signal<Record<string, { label: string; qty: string; unit: string }>>({});
  /** The reason typed for rejecting a claim, by claim id. */
  protected readonly rejectReason = signal<Record<string, string>>({});
  /** The void reason chosen for voiding a claim, by claim id. */
  protected readonly voidReason = signal<Record<string, string>>({});
  /** The kind chosen for the next proof added to each claim, by claim id ("" or absent: none, a receipt). */
  protected readonly proofKind = signal<Record<string, string>>({});
  protected readonly proofKinds = PROOF_KINDS;
  protected readonly voidReasons = inject(VoidReasons);
  protected readonly templates = inject(Templates);
  /** The template chosen to add a claim from ("" for none). */
  protected readonly template = signal('');
  /** Whether the editor this user left open (the claim they hold locked) was looked for since the sheet loaded. */
  private restored = false;

  constructor() {
    // A claim this user holds locked had its editor open when the sheet was last shown: open it again.
    effect(() => {
      const claims = this.claims();
      const user = this.session.user() ?? '';
      untracked(() => {
        if (this.restored || claims.length === 0) return;
        this.restored = true;
        const mine = claims.find((c) => c.status === 'DRAFT' && !!user && c.lockedBy === user);
        if (mine && this.editing() === null) this.fill(mine);
      });
    });
  }

  /**
   * The due fixed when the claim was settled; otherwise the figure bound at its person's last
   * statement; otherwise its due at its person's grade's rate in force on the claim's date, or n/a
   * when none is — with its late charge on top while it is overdue.
   */
  protected due(c: Claim): string {
    return this.figures.claimDue(this.grades(), c);
  }

  /** Whether the claim is REVIEW and its review day plus the sheet's review SLA is before the sheet's today. */
  protected isReviewLate(c: Claim): boolean {
    return reviewLate(c, this.session.sheet()?.today ?? '', this.settings.current().reviewSla ?? '');
  }

  /** Whether the claim is PENDING and its pending day plus the sheet's pending SLA is before the sheet's today. */
  protected isPendingLate(c: Claim): boolean {
    return pendingLate(c, this.session.sheet()?.today ?? '', this.settings.current().pendingSla ?? '');
  }

  /** Whether the claim is OPEN or PENDING and its due-by is before the sheet's today. */
  protected isOverdue(c: Claim): boolean {
    return overdue(c, this.session.sheet()?.today ?? '', this.grace(c));
  }

  /** The claim's grace days: those of its person's grade in force on its date, in force on it (0 for none). */
  private grace(c: Claim): number {
    const grade = gradeIn(this.grades(), c.date);
    return grade ? this.settings.graceOn(grade, c.date) : 0;
  }

  /**
   * Whether the row shows the claim as deferred: its deferred-until date is after the sheet's today, whatever its
   * status (a claim voided while deferred still shows it), unless a statement binds it (the deferral takes effect only
   * once the binding ends). Only an OPEN or SETTLED one is left out of the totals (see deferred).
   */
  protected isDeferred(c: Claim): boolean {
    const today = this.session.sheet()?.today ?? '';
    return !c.stated && !!c.deferredUntil && !!today && today < c.deferredUntil;
  }

  protected setSettleDate(id: string, on: string): void {
    this.settleDate.update((m) => ({ ...m, [id]: on }));
    this.setRowError(id, '');
  }

  protected setDeferDate(id: string, until: string): void {
    this.deferDate.update((m) => ({ ...m, [id]: until }));
    this.setRowError(id, '');
  }

  protected setShareWith(id: string, personId: string): void {
    this.shareWith.update((m) => ({ ...m, [id]: personId }));
    this.setRowError(id, '');
  }

  protected setSharePct(id: string, pct: string): void {
    this.sharePct.update((m) => ({ ...m, [id]: pct }));
    this.setRowError(id, '');
  }

  /** The claim's holders as <name> <share>, comma and space separated, in the order added. */
  protected sharesShown(c: Claim): string {
    const names = new Map(this.people.list().map((p) => [p.id, p.name]));
    return (c.shares ?? []).map((h) => `${names.get(h.personId) ?? ''} ${h.share}`).join(', ');
  }

  /** Shares a claim with the person chosen, at the share typed; a refusal shows the error on its row. */
  protected async share(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const personId = this.shareWith()[c.id] ?? '';
    const pct = (this.sharePct()[c.id] ?? '').trim();
    if (!personId) {
      this.setRowError(c.id, 'Choose a person to share the claim with.');
      return;
    }
    if (!/^\d+(\.\d{1,2})?$/.test(pct) || cents(pct) <= 0 || cents(pct) > 10_000) {
      this.setRowError(c.id, 'A share must be more than 0.00 and at most 100.00, with up to two decimals.');
      return;
    }
    try {
      await this.store.share(sheet.id, this.session.user() ?? '', c.id, personId, pct);
      this.sharePct.update((m) => ({ ...m, [c.id]: '' }));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The claim could not be shared.');
    }
  }

  protected setCommentText(id: string, text: string): void {
    this.commentText.update((m) => ({ ...m, [id]: text }));
    this.setRowError(id, '');
  }

  protected setLineField(id: string, field: 'label' | 'qty' | 'unit', text: string): void {
    this.lineDraft.update((m) => ({ ...m, [id]: { ...(m[id] ?? { label: '', qty: '', unit: '' }), [field]: text } }));
    this.setRowError(id, '');
  }

  /** Adds the line typed for a claim; a refusal shows the error on its row. */
  protected async addLine(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const typed = this.lineDraft()[c.id] ?? { label: '', qty: '', unit: '' };
    const line = { label: typed.label.trim(), qty: typed.qty.trim(), unit: typed.unit.trim() };
    if (!line.label) {
      this.setRowError(c.id, 'A line needs a label.');
      return;
    }
    if (!/^\d+$/.test(line.qty) || Number(line.qty) < 1) {
      this.setRowError(c.id, "A line's quantity must be a whole number of at least 1.");
      return;
    }
    if (!/^\d+(\.\d{1,2})?$/.test(line.unit)) {
      this.setRowError(c.id, "A line's unit amount must be a number with up to two decimals.");
      return;
    }
    try {
      await this.store.addLine(sheet.id, this.session.user() ?? '', c.id, line);
      this.lineDraft.update((m) => {
        const next = { ...m };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The line could not be added.');
    }
  }

  /** Comments a claim with the text typed for it; a refusal (an empty comment) shows the error on its row. */
  protected async comment(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const text = (this.commentText()[c.id] ?? '').trim();
    if (!text) {
      this.setRowError(c.id, 'A comment cannot be empty.');
      return;
    }
    try {
      await this.store.comment(sheet.id, this.session.user() ?? '', c.id, text);
      this.commentText.update((m) => ({ ...m, [c.id]: '' }));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The comment could not be added.');
    }
  }

  /** Waives a claim's late charge; a refusal shows the error on its row. */
  protected async waive(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      await this.store.waive(sheet.id, this.session.user() ?? '', c.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || "The claim's late charge could not be waived.");
    }
  }

  /** Holds a claim, or releases it when held; a refusal shows the error on its row. */
  protected async hold(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      await this.store.hold(sheet.id, this.session.user() ?? '', c.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The claim could not be held or released.');
    }
  }

  /** Reminds a claim on the sheet's today; a refusal shows the error on its row. */
  protected async remind(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      await this.store.remind(sheet.id, this.session.user() ?? '', c.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The claim could not be reminded.');
    }
  }

  /** Defers a claim until the date typed for it; a refusal shows the error on its row. */
  protected async defer(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const until = (this.deferDate()[c.id] ?? '').trim();
    if (!until) {
      this.setRowError(c.id, 'Choose the date to defer the claim until.');
      return;
    }
    try {
      await this.store.defer(sheet.id, this.session.user() ?? '', c.id, until);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The claim could not be deferred.');
    }
  }

  protected setNewDate(id: string, date: string): void {
    this.newDate.update((m) => ({ ...m, [id]: date }));
    this.setRowError(id, '');
  }

  protected setReviewUser(id: string, user: string): void {
    this.reviewUser.update((m) => ({ ...m, [id]: user }));
    this.setRowError(id, '');
  }

  /** Assigns a REVIEW claim's review to the user typed for it; a refusal shows the error on its row. */
  protected async assignReview(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const assignee = (this.reviewUser()[c.id] ?? '').trim();
    if (!assignee) {
      this.setRowError(c.id, 'Name the user to assign the review to.');
      return;
    }
    try {
      await this.store.assignReview(sheet.id, this.session.user() ?? '', c.id, assignee);
      this.reviewUser.update((m) => {
        const next = { ...m };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The review could not be assigned.');
    }
  }

  /** Keeps the due-by typed for a claim; typing clears the row's error. */
  protected setNewDueBy(id: string, text: string): void {
    this.newDueBy.update((m) => ({ ...m, [id]: text }));
    this.setRowError(id, '');
  }

  /** Sets a claim's due-by to the date typed for it (a steward only); a refusal shows the error on its row. */
  protected async setDueBy(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const dueBy = (this.newDueBy()[c.id] ?? '').trim();
    if (!dueBy) {
      this.setRowError(c.id, 'Choose the new due-by for the claim.');
      return;
    }
    try {
      await this.store.setDueBy(sheet.id, this.session.user() ?? '', c.id, dueBy);
      this.newDueBy.update((m) => {
        const next = { ...m };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || "The claim's due-by could not be set.");
    }
  }

  /** Re-dates a claim to the date typed for it; a refusal shows the error on its row. */
  protected async redate(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const date = (this.newDate()[c.id] ?? '').trim();
    if (!date) {
      this.setRowError(c.id, 'Choose the new date for the claim.');
      return;
    }
    try {
      await this.store.redate(sheet.id, this.session.user() ?? '', c.id, date);
      this.newDate.update((m) => {
        const next = { ...m };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The claim could not be re-dated.');
    }
  }

  /**
   * Opens, reviews, settles, re-settles, voids, deletes, restores, approves or rejects (with the reason typed) a claim; a change its status does not
   * allow shows the error on its row.
   */
  protected async act(c: Claim, action: ClaimAction): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      const reason =
        action === 'void'
          ? this.voidReason()[c.id]
          : action === 'settle'
            ? (this.settleDate()[c.id] ?? '').trim()
            : this.rejectReason()[c.id];
      await this.store.act(sheet.id, this.session.user() ?? '', c.id, action, reason);
      if (action === 'reject') this.setReason(c.id, '');
      if (action === 'void') this.setVoidReason(c.id, '');
      if (action === 'settle') this.setSettleDate(c.id, '');
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || `The claim could not be changed (${action}).`);
    }
  }

  /** Adds a proof to a claim; a refusal shows the error on its row. */
  protected async addProof(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    try {
      await this.store.addProof(sheet.id, this.session.user() ?? '', c.id, this.proofKind()[c.id] ?? '');
      this.proofKind.update((m) => ({ ...m, [c.id]: '' }));
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'A proof could not be added to the claim.');
    }
  }

  protected setSplitAmount(id: string, amount: string): void {
    this.splitAmount.update((m) => ({ ...m, [id]: amount }));
    this.setRowError(id, '');
  }

  /** Splits the amount typed for it off a claim; a refusal shows the error on its row. */
  protected async split(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const amount = (this.splitAmount()[c.id] ?? '').trim();
    if (!CLAIM_AMOUNT_PATTERN.test(amount)) {
      this.setRowError(c.id, 'The amount to split off must be a number with up to two decimals.');
      return;
    }
    try {
      await this.store.split(sheet.id, this.session.user() ?? '', c.id, amount);
      this.splitAmount.update((m) => {
        const next = { ...m };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The claim could not be split.');
    }
  }

  protected setSettlePartAmount(id: string, amount: string): void {
    this.settlePartAmount.update((m) => ({ ...m, [id]: amount }));
    this.setRowError(id, '');
  }

  /** Part-settles the amount typed for it off a claim; a refusal shows the error on its row. */
  protected async settlePart(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const amount = (this.settlePartAmount()[c.id] ?? '').trim();
    if (!CLAIM_AMOUNT_PATTERN.test(amount)) {
      this.setRowError(c.id, 'The amount to settle must be a number with up to two decimals.');
      return;
    }
    try {
      await this.store.settlePart(sheet.id, this.session.user() ?? '', c.id, amount);
      this.settlePartAmount.update((m) => {
        const next = { ...m };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'Part of the claim could not be settled.');
    }
  }

  protected setInlineAmount(id: string, amount: string): void {
    this.inlineAmount.update((m) => ({ ...m, [id]: amount }));
    this.setRowError(id, '');
  }

  /**
   * Saves the amount typed in a claim's row, keeping its date, note, the number it corrects and its reference: the claim form's
   * rules apply (a DRAFT only, not locked by another user, not in a closed period, not for a viewer); a refusal
   * shows the error on its row.
   */
  protected async saveInline(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const amount = (this.inlineAmount()[c.id] ?? '').trim();
    if (!CLAIM_AMOUNT_PATTERN.test(amount)) {
      this.setRowError(c.id, 'The amount must be a number with up to two decimals.');
      return;
    }
    if (c.status !== 'DRAFT') {
      this.setRowError(c.id, `A ${c.status} claim cannot be edited; only a DRAFT can. To change it, void it and add a new one.`);
      return;
    }
    try {
      await this.store.edit(sheet.id, this.session.user() ?? '', c.id, {
        amount,
        date: c.date,
        note: c.note,
        corrects: c.corrects ?? '',
        ref: c.ref ?? '',
        tags: c.tags ?? '',
      });
      this.inlineAmount.update((m) => {
        const next = { ...m };
        delete next[c.id];
        return next;
      });
      // Saving releases the lock: an editor this user had open on the claim is closed.
      if (this.editing() === c.id) this.reset();
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The claim could not be saved.');
    }
  }

  protected setReassignTo(id: string, personId: string): void {
    this.reassignTo.update((m) => ({ ...m, [id]: personId }));
    this.setRowError(id, '');
  }

  /** Moves a claim to the person chosen for it; a refusal shows the error on its row. */
  protected async reassign(c: Claim): Promise<void> {
    this.setRowError(c.id, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const to = this.reassignTo()[c.id] ?? '';
    if (!to) {
      this.setRowError(c.id, 'Choose the person to move the claim to.');
      return;
    }
    try {
      await this.store.reassign(sheet.id, this.session.user() ?? '', c.id, to);
      this.reassignTo.update((m) => {
        const next = { ...m };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The claim could not be moved.');
    }
  }

  protected setProofKind(id: string, kind: string): void {
    this.proofKind.update((m) => ({ ...m, [id]: kind }));
    this.setRowError(id, '');
  }

  protected setVoidReason(id: string, reason: string): void {
    this.voidReason.update((m) => ({ ...m, [id]: reason }));
  }

  protected setReason(id: string, reason: string): void {
    this.rejectReason.update((m) => ({ ...m, [id]: reason }));
  }

  private setRowError(id: string, message: string): void {
    this.rowError.update((m) => {
      const next = { ...m };
      if (message) next[id] = message;
      else delete next[id];
      return next;
    });
  }

  protected checked(e: Event): boolean {
    return (e.target as HTMLInputElement).checked;
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  /**
   * Opens a DRAFT claim in the form, locking it for every other user; any other claim, one in a closed period, one
   * another user has locked, or any claim for a viewer cannot be edited, which shows the error on its row.
   */
  protected async open(c: Claim): Promise<void> {
    this.restored = true;
    this.setRowError(c.id, '');
    if (c.status !== 'DRAFT') {
      this.setRowError(c.id, `A ${c.status} claim cannot be edited; only a DRAFT can. To change it, void it and add a new one.`);
      return;
    }
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.session.user() ?? '';
    // a viewer (with no steward delegation) is refused at once, as the store would refuse the lock
    const current = this.settings.current();
    if (
      current.roles.some((r) => r.user === user && r.role === 'viewer') &&
      !(current.delegations ?? []).some((d) => d.user === user)
    ) {
      this.setRowError(c.id, 'A viewer cannot change anything on this sheet.');
      return;
    }
    let locked: Claim;
    try {
      locked = await this.store.lock(sheet.id, user, c.id);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.setRowError(c.id, reason || 'The claim could not be edited.');
      return;
    }
    const previous = this.editing();
    if (previous && previous !== c.id) this.release(previous);
    this.fill(locked);
  }

  /** A claim's tags as shown: sorted, comma and space separated. */
  protected shownTags(c: Claim): string {
    return shownTags(c);
  }

  /** Shows the claim in the form, to be saved. */
  private fill(c: Claim): void {
    this.editing.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects);
    this.ref.set(c.ref ?? '');
    this.tags.set(shownTags(c));
    this.error.set('');
  }

  /** Closes the editor without saving, releasing the lock on its claim. */
  protected cancel(): void {
    const id = this.editing();
    this.reset();
    if (id) this.release(id);
  }

  /** Releases the lock this user holds on a claim (a failure leaves it to lapse when the sheet's today changes). */
  private release(id: string): void {
    const sheet = this.session.sheet();
    if (!sheet) return;
    this.store.unlock(sheet.id, this.session.user() ?? '', id).catch(() => undefined);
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

  /**
   * Adds a DRAFT claim from the chosen template: its amount and note as they are now, dated like a claim with no
   * date, by every rule of the claim form. A refusal shows on the claim form's error.
   */
  protected async addFromTemplate(): Promise<void> {
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const name = this.template();
    if (!name) {
      this.error.set('Choose a template to add a claim from.');
      return;
    }
    this.busy.set(true);
    try {
      await this.templates.addClaim(sheet.id, this.session.user() ?? '', this.personId(), name);
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      this.error.set(reason || 'The claim could not be added.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    if (!CLAIM_AMOUNT_PATTERN.test(this.amount().trim())) {
      this.error.set('The amount must be a number with up to two decimals.');
      return;
    }
    const fields = {
      amount: this.amount().trim(),
      date: this.date().trim(),
      note: this.note(),
      corrects: this.corrects().trim(),
      ref: this.ref().trim(),
      tags: this.tags(),
    };
    const user = this.session.user() ?? '';
    const id = this.editing();
    this.busy.set(true);
    try {
      if (id) await this.store.edit(sheet.id, user, id, fields);
      else await this.store.add(sheet.id, user, this.personId(), fields);
      this.reset();
    } catch (err) {
      const reason = err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
      const message = reason || (id ? 'The claim could not be saved.' : 'The claim could not be added.');
      // The refusal shows once, on the form. A refused save closes the editor (releasing its lock, nothing saved),
      // so the form is back to adding a claim.
      if (id && this.editing() === id) {
        this.reset();
        this.release(id);
      }
      this.error.set(message);
    } finally {
      this.busy.set(false);
    }
  }
}
