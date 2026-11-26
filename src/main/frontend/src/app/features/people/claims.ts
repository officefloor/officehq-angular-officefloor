import { FigurePipe } from '../../shared/figure.pipe';
import { Component, OnInit, computed, effect, inject, input, signal } from '@angular/core';
import { Claim, ClaimAction, Person, Session } from '../../core/session';

// A person's claims, newest first, and the one form that adds a claim to them or, once a claim's
// editor is opened, edits it. Opening the editor locks the claim for other users until it is saved or cancelled (or
// the sheet's today changes); an editor whose lock the store holds for the signed-in user is reopened on a load.
@Component({
  selector: 'app-claims',
  imports: [FigurePipe],
  template: `
    <form (submit)="save($event)" [attr.aria-label]="(editingId() === null ? 'Add claim for ' : 'Edit claim of ') + person().name">
      <label [for]="'claim-amount-' + person().id">Amount</label>
      <input
        [id]="'claim-amount-' + person().id"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="amount.set($any($event.target).value); error.set(null)"
      />
      <label [for]="'claim-date-' + person().id">Date</label>
      <input
        [id]="'claim-date-' + person().id"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="date.set($any($event.target).value); error.set(null)"
      />
      <label [for]="'claim-note-' + person().id">Note</label>
      <input
        [id]="'claim-note-' + person().id"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set($any($event.target).value); error.set(null)"
      />
      <label [for]="'claim-corrects-' + person().id">Corrects claim no.</label>
      <input
        [id]="'claim-corrects-' + person().id"
        data-testid="claim-form-corrects"
        [value]="corrects()"
        (input)="corrects.set($any($event.target).value); error.set(null)"
      />
      <label [for]="'claim-ref-' + person().id">Reference</label>
      <input
        [id]="'claim-ref-' + person().id"
        data-testid="claim-form-ref"
        [value]="ref()"
        (input)="ref.set($any($event.target).value); error.set(null)"
      />
      <label [for]="'claim-tags-' + person().id">Tags (comma separated)</label>
      <input
        [id]="'claim-tags-' + person().id"
        data-testid="claim-form-tags"
        [value]="tags()"
        (input)="tags.set($any($event.target).value); error.set(null)"
      />
      <button type="submit" data-testid="claim-form-submit">
        {{ editingId() === null ? 'Add claim' : 'Save claim' }}
      </button>
      @if (error(); as err) {
        <p role="alert" data-testid="claim-form-error">{{ err }}</p>
      }
    </form>
    <div role="group" [attr.aria-label]="'Add claim from template for ' + person().name">
      <label [for]="'claim-template-' + person().id">Template</label>
      <select
        [id]="'claim-template-' + person().id"
        data-testid="claim-template-select"
        (change)="template.set($any($event.target).value); error.set(null)"
      >
        <option value="" [selected]="template() === ''">Choose a template</option>
        @for (t of templates(); track t.name) {
          <option [value]="t.name" [selected]="template() === t.name">{{ t.name }}</option>
        }
      </select>
      <button type="button" data-testid="claim-template-add" (click)="addFromTemplate()">Add claim from template</button>
    </div>
    @if (person().claims.length) {
      <ul [attr.aria-label]="'Claims of ' + person().name">
        @for (c of person().claims; track c.id) {
          <li [attr.data-testid]="'claim-row-' + c.id">
            <input type="checkbox" data-testid="claim-select"
              [checked]="session.selectedClaims().has(c.id)"
              (change)="session.selectClaim(c.id, $any($event.target).checked)"
              [attr.aria-label]="'Select claim of ' + c.amount + ' on ' + c.date" />
            <span>No. <span data-testid="claim-number">{{ c.number ?? '' }}</span></span>
            <span data-testid="claim-amount">{{ c.amount | figure }}</span>
            <span data-testid="claim-date">{{ c.date }}</span>
            <span data-testid="claim-note">{{ c.note }}</span>
            <span>Ref <span data-testid="claim-ref">{{ c.ref ?? '' }}</span></span>
            <span>Tags <span data-testid="claim-tags">{{ c.tags.join(', ') }}</span></span>
            <span>Corrects <span data-testid="claim-corrects">{{ c.corrects ?? '' }}</span></span>
            <span>Due <span data-testid="claim-due">{{ c.due | figure }}</span></span>
            <span>Due by <span data-testid="claim-due-by">{{ c.dueBy }}</span></span>
            <span>Overdue <span data-testid="claim-overdue">{{ c.overdue ? 'yes' : 'no' }}</span></span>
            <span>Opened by <span data-testid="claim-opened-by">{{ c.openedBy ?? '' }}</span></span>
            <span>Period <span data-testid="claim-period">{{ c.period ?? '' }}</span></span>
            <span>Stated <span data-testid="claim-stated">{{ c.stated ? 'yes' : 'no' }}</span></span>
            <span>Status <span data-testid="claim-status">{{ c.status }}</span></span>
            <span>Deferred <span data-testid="claim-deferred">{{ c.deferred ? 'yes' : 'no' }}</span></span>
            <span>Until <span data-testid="claim-deferred-until">{{ c.deferredUntil ?? '' }}</span></span>
            <span>Proofs <span data-testid="claim-proofs">{{ c.proofs }}</span>
              (receipts <span data-testid="claim-proofs-receipt">{{ c.proofsByKind?.['receipt'] ?? c.proofs }}</span>,
              photos <span data-testid="claim-proofs-photo">{{ c.proofsByKind?.['photo'] ?? 0 }}</span>)</span>
            <span>Split from <span data-testid="claim-split-from">{{ c.splitFrom ?? '' }}</span></span>
            <span>Late entry <span data-testid="claim-late-entry">{{ c.lateEntry ? 'yes' : 'no' }}</span></span>
            <span>Review late <span data-testid="claim-review-late">{{ c.reviewLate ? 'yes' : 'no' }}</span></span>
            <span>Policy <span data-testid="claim-policy">{{ c.policy ?? 0 }}</span></span>
            <span>Pending late <span data-testid="claim-pending-late">{{ c.pendingLate ? 'yes' : 'no' }}</span></span>
            <span>Waived <span data-testid="claim-waived">{{ c.waived ? 'yes' : 'no' }}</span></span>
            <span>Held <span data-testid="claim-held">{{ c.held ? 'yes' : 'no' }}</span></span>
            <span>Review assigned to <span data-testid="claim-review-assigned">{{ c.reviewAssigned ?? '' }}</span></span>
            <span>Reminded <span data-testid="claim-reminded">{{ c.reminded ?? '' }}</span></span>
            <span>Batch <span data-testid="claim-batch">{{ c.batch ?? '' }}</span></span>
            <span>Shared with <span data-testid="claim-shares">{{ (c.shares ?? []).join(', ') }}</span></span>
            @if (c.log.length) {
              <ol data-testid="claim-log" [attr.aria-label]="'Status log of claim of ' + c.amount + ' on ' + c.date">
                @for (line of c.log; track $index) {
                  <li data-testid="claim-log-line">{{ line }}</li>
                }
              </ol>
            }
            @if (c.comments.length) {
              <ol data-testid="claim-comments" [attr.aria-label]="'Comments on claim of ' + c.amount + ' on ' + c.date">
                @for (line of c.comments; track $index) {
                  <li data-testid="claim-comments-line">{{ line }}</li>
                }
              </ol>
            }
            @if (c.lines.length) {
              <ol data-testid="claim-lines" [attr.aria-label]="'Lines of claim of ' + c.amount + ' on ' + c.date">
                @for (line of c.lines; track $index) {
                  <li data-testid="claim-lines-line">{{ line }}</li>
                }
              </ol>
            }
            <div role="group" [attr.aria-label]="'Add a line to claim of ' + c.amount + ' on ' + c.date">
              <label [for]="'claim-line-label-' + c.id">Line</label>
              <input type="text" [id]="'claim-line-label-' + c.id" data-testid="claim-line-label"
                [value]="lineField(c.id, 'label')" (input)="setLineField(c.id, 'label', $any($event.target).value)" />
              <label [for]="'claim-line-qty-' + c.id">Qty</label>
              <input type="text" inputmode="numeric" [id]="'claim-line-qty-' + c.id" data-testid="claim-line-qty"
                [value]="lineField(c.id, 'qty')" (input)="setLineField(c.id, 'qty', $any($event.target).value)" />
              <label [for]="'claim-line-unit-' + c.id">Unit</label>
              <input type="text" inputmode="decimal" [id]="'claim-line-unit-' + c.id" data-testid="claim-line-unit"
                [value]="lineField(c.id, 'unit')" (input)="setLineField(c.id, 'unit', $any($event.target).value)" />
              <button type="button" data-testid="claim-line-add" (click)="addLine(c)">Add line</button>
            </div>
            <label [for]="'claim-comment-text-' + c.id">Comment</label>
            <input type="text" [id]="'claim-comment-text-' + c.id" data-testid="claim-comment-text"
              [value]="commentTexts()[c.id] ?? ''"
              (input)="setCommentText(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-comment-add" (click)="addComment(c)"
              [attr.aria-label]="'Add a comment to claim of ' + c.amount + ' on ' + c.date">Add comment</button>
            <button type="button" data-testid="claim-open" (click)="act(c, 'open')"
              [attr.aria-label]="'Open claim of ' + c.amount + ' on ' + c.date">Open</button>
            <label [for]="'claim-settle-date-' + c.id">Settle as of</label>
            <input type="date" [id]="'claim-settle-date-' + c.id" data-testid="claim-settle-date"
              [value]="settleDates()[c.id] ?? ''"
              (input)="setSettleDate(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-settle" (click)="act(c, 'settle')"
              [attr.aria-label]="'Settle claim of ' + c.amount + ' on ' + c.date">Settle</button>
            @if (sheetVoidReasons().length) {
              <select data-testid="claim-void-reason" [value]="voidReasons()[c.id] ?? ''"
                (change)="setVoidReason(c.id, $any($event.target).value)"
                [attr.aria-label]="'Reason to void claim of ' + c.amount + ' on ' + c.date">
                <option value="">Void reason…</option>
                @for (r of sheetVoidReasons(); track r) {
                  <option [value]="r" [selected]="voidReasons()[c.id] === r">{{ r }}</option>
                }
              </select>
            }
            <button type="button" data-testid="claim-void" (click)="act(c, 'void')"
              [attr.aria-label]="'Void claim of ' + c.amount + ' on ' + c.date">Void</button>
            <button type="button" data-testid="claim-approve" (click)="act(c, 'approve')"
              [attr.aria-label]="'Approve claim of ' + c.amount + ' on ' + c.date">Approve</button>
            <button type="button" data-testid="claim-review" (click)="act(c, 'review')"
              [attr.aria-label]="'Review claim of ' + c.amount + ' on ' + c.date">Review</button>
            <label [for]="'claim-review-user-' + c.id">Assign review to</label>
            <input type="text" [id]="'claim-review-user-' + c.id" data-testid="claim-review-user"
              [value]="reviewUsers()[c.id] ?? ''"
              (input)="setReviewUser(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-review-assign" (click)="assignReview(c)"
              [attr.aria-label]="'Assign the review of claim of ' + c.amount + ' on ' + c.date">Assign review</button>
            <button type="button" data-testid="claim-resettle" (click)="act(c, 'resettle')"
              [attr.aria-label]="'Re-settle claim of ' + c.amount + ' on ' + c.date">Re-settle</button>
            <button type="button" data-testid="claim-delete" (click)="act(c, 'delete')"
              [attr.aria-label]="'Delete claim of ' + c.amount + ' on ' + c.date">Delete</button>
            <button type="button" data-testid="claim-restore" (click)="act(c, 'restore')"
              [attr.aria-label]="'Restore claim of ' + c.amount + ' on ' + c.date">Restore</button>
            <input type="text" data-testid="claim-reject-reason" [value]="reasons()[c.id] ?? ''"
              (input)="setReason(c.id, $any($event.target).value)"
              [attr.aria-label]="'Reason to reject claim of ' + c.amount + ' on ' + c.date" />
            <button type="button" data-testid="claim-reject" (click)="act(c, 'reject')"
              [attr.aria-label]="'Reject claim of ' + c.amount + ' on ' + c.date">Reject</button>
            <select data-testid="claim-proof-kind" [value]="proofKindOf(c.id)"
              (change)="setProofKind(c.id, $any($event.target).value)"
              [attr.aria-label]="'Kind of proof to add to claim of ' + c.amount + ' on ' + c.date">
              <option value="">Kind (receipt)</option>
              <option value="receipt">receipt</option>
              <option value="photo">photo</option>
            </select>
            <button type="button" data-testid="claim-proof" (click)="addProof(c)"
              [attr.aria-label]="'Add a proof to claim of ' + c.amount + ' on ' + c.date">Add proof</button>
            <button type="button" data-testid="claim-remind" (click)="remind(c)"
              [attr.aria-label]="'Remind claim of ' + c.amount + ' on ' + c.date">Remind</button>
            <button type="button" data-testid="claim-waive" (click)="waive(c)"
              [attr.aria-label]="'Waive the late charge of claim of ' + c.amount + ' on ' + c.date">Waive late charge</button>
            <button type="button" data-testid="claim-hold" (click)="toggleHold(c)"
              [attr.aria-label]="(c.held ? 'Release' : 'Hold') + ' claim of ' + c.amount + ' on ' + c.date">{{ c.held ? 'Release' : 'Hold' }}</button>
            <button type="button" data-testid="claim-timeline" (click)="showTimeline(c)"
              [attr.aria-label]="'Show the timeline of claim of ' + c.amount + ' on ' + c.date">Timeline</button>
            @if (timelines()[c.id]; as lines) {
              <ol [attr.aria-label]="'Timeline of claim of ' + c.amount + ' on ' + c.date">
                @for (line of lines; track $index) {
                  <li data-testid="claim-timeline-line">{{ line }}</li>
                }
              </ol>
            }
            <label [for]="'claim-defer-date-' + c.id">Defer until</label>
            <input type="date" [id]="'claim-defer-date-' + c.id" data-testid="claim-defer-date"
              [value]="deferDates()[c.id] ?? ''"
              (input)="setDeferDate(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-defer" (click)="defer(c)"
              [attr.aria-label]="'Defer claim of ' + c.amount + ' on ' + c.date">Defer</button>
            <label [for]="'claim-date-new-' + c.id">New date</label>
            <input type="date" [id]="'claim-date-new-' + c.id" data-testid="claim-date-new"
              [value]="newDates()[c.id] ?? ''"
              (input)="setNewDate(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-redate" (click)="redate(c)"
              [attr.aria-label]="'Re-date claim of ' + c.amount + ' on ' + c.date">Re-date</button>
            <label [for]="'claim-due-by-new-' + c.id">New due-by</label>
            <input type="date" [id]="'claim-due-by-new-' + c.id" data-testid="claim-due-by-new"
              [value]="newDueBys()[c.id] ?? ''"
              (input)="setNewDueBy(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-set-due-by" (click)="setDueBy(c)"
              [attr.aria-label]="'Set the due-by of claim of ' + c.amount + ' on ' + c.date">Set due-by</button>
            <label [for]="'claim-split-amount-' + c.id">Split off</label>
            <input type="text" inputmode="decimal" [id]="'claim-split-amount-' + c.id" data-testid="claim-split-amount"
              [value]="splitAmounts()[c.id] ?? ''"
              (input)="setSplitAmount(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-split" (click)="split(c)"
              [attr.aria-label]="'Split claim of ' + c.amount + ' on ' + c.date">Split</button>
            <label [for]="'claim-settle-part-amount-' + c.id">Settle part</label>
            <input type="text" inputmode="decimal" [id]="'claim-settle-part-amount-' + c.id"
              data-testid="claim-settle-part-amount"
              [value]="settlePartAmounts()[c.id] ?? ''"
              (input)="setSettlePartAmount(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-settle-part" (click)="settlePart(c)"
              [attr.aria-label]="'Settle part of claim of ' + c.amount + ' on ' + c.date">Settle part</button>
            <label [for]="'claim-reassign-to-' + c.id">Move to</label>
            <select [id]="'claim-reassign-to-' + c.id" data-testid="claim-reassign-to"
              (change)="setTarget(c.id, $any($event.target).value)">
              <option value="" [selected]="!targets()[c.id]">Choose a person</option>
              @for (o of others(); track o.id) {
                <option [value]="o.id" [selected]="targets()[c.id] === o.id">{{ o.name }}</option>
              }
            </select>
            <button type="button" data-testid="claim-reassign" (click)="reassign(c)"
              [attr.aria-label]="'Move claim of ' + c.amount + ' on ' + c.date + ' to another person'">Move</button>
            <label [for]="'claim-share-select-' + c.id">Share with</label>
            <select [id]="'claim-share-select-' + c.id" data-testid="claim-share-select"
              (change)="setShareTarget(c.id, $any($event.target).value)">
              <option value="" [selected]="!shareTargets()[c.id]">Choose a person</option>
              @for (o of others(); track o.id) {
                <option [value]="o.id" [selected]="shareTargets()[c.id] === o.id">{{ o.name }}</option>
              }
            </select>
            <label [for]="'claim-share-pct-' + c.id">Share %</label>
            <input type="text" inputmode="decimal" [id]="'claim-share-pct-' + c.id" data-testid="claim-share-pct"
              [value]="sharePcts()[c.id] ?? ''"
              (input)="setSharePct(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-share-add" (click)="share(c)"
              [attr.aria-label]="'Share claim of ' + c.amount + ' on ' + c.date">Share</button>
            <label [for]="'claim-inline-amount-' + c.id">New amount</label>
            <input type="text" inputmode="decimal" [id]="'claim-inline-amount-' + c.id" data-testid="claim-inline-amount"
              [value]="inlineAmounts()[c.id] ?? ''"
              (input)="setInlineAmount(c.id, $any($event.target).value)" />
            <button type="button" data-testid="claim-inline-save" (click)="saveInline(c)"
              [attr.aria-label]="'Save the new amount of claim of ' + c.amount + ' on ' + c.date">Save amount</button>
            <button type="button" data-testid="claim-edit" (click)="edit(c)"
              [attr.aria-label]="'Edit claim of ' + c.amount + ' on ' + c.date">Edit</button>
            @if (editingId() === c.id) {
              <button type="button" data-testid="claim-cancel" (click)="cancel()"
                [attr.aria-label]="'Cancel editing claim of ' + c.amount + ' on ' + c.date">Cancel</button>
            }
            @if (rowErrors()[c.id]; as err) {
              <p role="alert" data-testid="claim-error">{{ err }}</p>
            }
          </li>
        }
      </ul>
    }
  `,
})
export class Claims implements OnInit {
  protected readonly session = inject(Session);
  readonly person = input.required<Person>();
  /** The claim whose editor is open. */
  protected readonly editingId = signal<number | null>(null);
  /** The user typed to assign each claim's review to, by claim id. */
  protected readonly reviewUsers = signal<Record<number, string>>({});
  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly ref = signal('');
  protected readonly tags = signal('');
  protected readonly error = signal<string | null>(null);
  /** The template chosen to add a claim from. */
  protected readonly template = signal('');
  /** The sheet's claim templates, by name. */
  protected readonly templates = computed(() => this.session.sheet()?.templates ?? []);
  /** The error of the last refused status change on each claim, by claim id. */
  protected readonly rowErrors = signal<Record<number, string>>({});
  /** The timeline lines shown under each claim, by claim id. */
  protected readonly timelines = signal<Record<number, readonly string[]>>({});
  private timelineRequest = 0;
  /** The reason typed to reject each claim, by claim id. */
  protected readonly reasons = signal<Record<number, string>>({});
  /** The void reason chosen for each claim, by claim id. */
  protected readonly voidReasons = signal<Record<number, string>>({});
  /** The sheet's void reasons, in the order they were added. */
  protected readonly sheetVoidReasons = computed(() => this.session.sheet()?.voidReasons ?? []);
  /** The line typed for each claim (label, quantity, unit amount), by claim id. */
  protected readonly lineFields = signal<Record<number, { label: string; qty: string; unit: string }>>({});
  /** The comment typed for each claim, by claim id. */
  protected readonly commentTexts = signal<Record<number, string>>({});
  /** The date typed to settle each claim as of, by claim id (blank: settle as it stands now). */
  protected readonly settleDates = signal<Record<number, string>>({});
  /** The date typed to defer each claim until, by claim id. */
  protected readonly deferDates = signal<Record<number, string>>({});
  /** The new date typed to re-date each claim, by claim id. */
  protected readonly newDates = signal<Record<number, string>>({});
  protected readonly newDueBys = signal<Record<number, string>>({});
  /** The amount typed to split off each claim, by claim id. */
  protected readonly splitAmounts = signal<Record<number, string>>({});
  /** The amount typed to part-settle each claim, by claim id. */
  protected readonly settlePartAmounts = signal<Record<number, string>>({});
  /** The amount typed to change each DRAFT claim to in its row, by claim id. */
  protected readonly inlineAmounts = signal<Record<number, string>>({});
  /** The person chosen to move each claim to, by claim id. */
  protected readonly targets = signal<Record<number, number>>({});
  /** The person chosen to share each claim with, by claim id. */
  protected readonly shareTargets = signal<Record<number, number>>({});
  /** The share percent typed for each claim, by claim id. */
  protected readonly sharePcts = signal<Record<number, string>>({});
  /** The other people of the sheet a claim of this person can be moved to. */
  protected readonly others = computed(() =>
    (this.session.sheet()?.people ?? []).filter((p) => p.id !== this.person().id));
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  constructor() {
    // the store no longer holds the open editor's lock for this user (the sheet's today changed): close it
    effect(() => {
      const id = this.editingId();
      if (id === null) return;
      const claim = this.person().claims.find((c) => c.id === id);
      if (claim?.lockedBy?.toLowerCase() !== this.me().toLowerCase()) this.reset();
    });
  }

  ngOnInit(): void {
    // a claim this user has locked keeps its editor open across loads of the sheet
    const mine = this.person().claims.find((c) => c.lockedBy !== null && c.lockedBy.toLowerCase() === this.me().toLowerCase());
    if (mine) this.fill(mine);
  }

  private me(): string {
    return (this.session.user() ?? '').trim();
  }

  protected async act(c: Claim, action: ClaimAction): Promise<void> {
    this.clearRowError(c.id);
    try {
      const reason = action === 'reject' ? (this.reasons()[c.id] ?? '')
        : action === 'void' ? (this.voidReasons()[c.id] ?? '') : '';
      const on = action === 'settle' ? (this.settleDates()[c.id] ?? '') : '';
      await this.session.changeClaimStatus(c.id, action, reason, on);
      if (action === 'reject') this.setReason(c.id, '');
      if (action === 'settle') this.setSettleDate(c.id, '');
      if (action === 'void') this.setVoidReason(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setVoidReason(id: number, value: string): void {
    this.clearRowError(id);
    this.voidReasons.update((r) => {
      const { [id]: _, ...rest } = r;
      return value ? { ...rest, [id]: value } : rest;
    });
  }

  protected setTarget(id: number, value: string): void {
    this.clearRowError(id);
    this.targets.update((t) => {
      const { [id]: _, ...rest } = t;
      return value ? { ...rest, [id]: Number(value) } : rest;
    });
  }

  protected async reassign(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.reassignClaim(c.id, this.targets()[c.id] ?? null);
      this.setTarget(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setSettleDate(id: number, value: string): void {
    this.clearRowError(id);
    this.settleDates.update((d) => ({ ...d, [id]: value }));
  }

  protected setDeferDate(id: number, value: string): void {
    this.clearRowError(id);
    this.deferDates.update((d) => ({ ...d, [id]: value }));
  }

  protected async defer(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.deferClaim(c.id, this.deferDates()[c.id] ?? '');
      this.setDeferDate(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setNewDate(id: number, value: string): void {
    this.clearRowError(id);
    this.newDates.update((d) => ({ ...d, [id]: value }));
  }

  protected async redate(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.redateClaim(c.id, this.newDates()[c.id] ?? '');
      this.setNewDate(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setNewDueBy(id: number, value: string): void {
    this.clearRowError(id);
    this.newDueBys.update((d) => ({ ...d, [id]: value }));
  }

  protected async setDueBy(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.setClaimDueBy(c.id, this.newDueBys()[c.id] ?? '');
      this.setNewDueBy(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setSplitAmount(id: number, value: string): void {
    this.clearRowError(id);
    this.splitAmounts.update((a) => ({ ...a, [id]: value }));
  }

  protected async split(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.splitClaim(c.id, this.splitAmounts()[c.id] ?? '');
      this.setSplitAmount(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setSettlePartAmount(id: number, value: string): void {
    this.clearRowError(id);
    this.settlePartAmounts.update((a) => ({ ...a, [id]: value }));
  }

  /** Split an amount off an OPEN claim and settle the new claim at once. */
  protected async settlePart(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.settlePartClaim(c.id, this.settlePartAmounts()[c.id] ?? '');
      this.setSettlePartAmount(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setInlineAmount(id: number, value: string): void {
    this.clearRowError(id);
    this.inlineAmounts.update((a) => ({ ...a, [id]: value }));
  }

  /** Change a DRAFT claim's amount from its row, keeping its date, note and corrects: the claim form's rules. */
  protected async saveInline(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    const refused = c.status !== 'DRAFT'
      ? `A ${c.status} claim cannot be edited; void it and add a new one`
      : this.refusal(c);
    if (refused) {
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: refused }));
      return;
    }
    try {
      await this.session.updateClaim(c.id, {
        amount: this.inlineAmounts()[c.id] ?? '',
        date: c.date,
        note: c.note,
        corrects: c.corrects === null ? '' : String(c.corrects),
        ref: c.ref ?? '',
        tags: c.tags.join(','),
      });
      this.setInlineAmount(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  /** Shows the claim's timeline, read afresh on each press; only the latest press's answer is shown. */
  protected async showTimeline(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    const mine = ++this.timelineRequest;
    this.timelines.update((t) => ({ ...t, [c.id]: [] }));
    try {
      const lines = await this.session.claimTimeline(c.id);
      if (mine === this.timelineRequest) this.timelines.update((t) => ({ ...t, [c.id]: lines }));
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      if (mine === this.timelineRequest) this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setShareTarget(id: number, value: string): void {
    this.clearRowError(id);
    this.shareTargets.update((t) => {
      const { [id]: _, ...rest } = t;
      return value ? { ...rest, [id]: Number(value) } : rest;
    });
  }

  protected setSharePct(id: number, value: string): void {
    this.clearRowError(id);
    this.sharePcts.update((p) => ({ ...p, [id]: value }));
  }

  /** Share the claim with the chosen person at the typed percent. */
  protected async share(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.shareClaim(c.id, this.shareTargets()[c.id] ?? null, this.sharePcts()[c.id] ?? '');
      this.setShareTarget(c.id, '');
      this.setSharePct(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected async waive(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.waiveClaim(c.id);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected async toggleHold(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.holdClaim(c.id);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setReviewUser(id: number, value: string): void {
    this.clearRowError(id);
    this.reviewUsers.update((u) => ({ ...u, [id]: value }));
  }

  /** Assign the claim's review to the typed user. */
  protected async assignReview(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.assignReview(c.id, this.reviewUsers()[c.id] ?? '');
      this.setReviewUser(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected async remind(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.remindClaim(c.id);
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected lineField(id: number, key: 'label' | 'qty' | 'unit'): string {
    return this.lineFields()[id]?.[key] ?? '';
  }

  protected setLineField(id: number, key: 'label' | 'qty' | 'unit', value: string): void {
    this.clearRowError(id);
    this.lineFields.update((f) => ({ ...f, [id]: { ...(f[id] ?? { label: '', qty: '', unit: '' }), [key]: value } }));
  }

  protected async addLine(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    const f = this.lineFields()[c.id] ?? { label: '', qty: '', unit: '' };
    try {
      await this.session.addClaimLine(c.id, f.label, f.qty, f.unit);
      this.lineFields.update((all) => ({ ...all, [c.id]: { label: '', qty: '', unit: '' } }));
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setCommentText(id: number, text: string): void {
    this.clearRowError(id);
    this.commentTexts.update((t) => ({ ...t, [id]: text }));
  }

  protected async addComment(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.addComment(c.id, this.commentTexts()[c.id] ?? '');
      this.setCommentText(c.id, '');
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  /** The proof kind chosen on each claim row (blank: none chosen, a receipt). */
  private readonly proofKinds = signal<Record<number, string>>({});

  protected proofKindOf(id: number): string {
    return this.proofKinds()[id] ?? '';
  }

  protected setProofKind(id: number, kind: string): void {
    this.clearRowError(id);
    this.proofKinds.update((k) => ({ ...k, [id]: kind }));
  }

  protected async addProof(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    try {
      await this.session.addProof(c.id, this.proofKindOf(c.id));
      this.proofKinds.update((k) => ({ ...k, [c.id]: '' }));
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
    }
  }

  protected setReason(id: number, reason: string): void {
    this.clearRowError(id);
    this.reasons.update((r) => ({ ...r, [id]: reason }));
  }

  private clearRowError(id: number): void {
    this.rowErrors.update((errs) => {
      const { [id]: _, ...rest } = errs;
      return rest;
    });
  }

  protected async edit(c: Claim): Promise<void> {
    this.clearRowError(c.id);
    if (c.status !== 'DRAFT') {
      // Only a DRAFT can be edited; to change an open claim, void it and add a new one.
      this.rowErrors.update((errs) => ({
        ...errs,
        [c.id]: `A ${c.status} claim cannot be edited; void it and add a new one`,
      }));
      return;
    }
    // refused at once when the loaded sheet already shows why; the store decides the rest
    const known = this.refusal(c);
    if (known) {
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: known }));
      return;
    }
    // the form takes the claim's values at once, so what is typed while the lock is asked for is kept;
    // the editor opens on it once the lock is held (a save meanwhile waits for the lock)
    this.fillFields(c);
    const lock = this.session.lockClaim(c.id);
    this.pendingLock = lock.then(() => true, () => false);
    try {
      await lock;
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.reset();
      this.rowErrors.update((errs) => ({ ...errs, [c.id]: message }));
      return;
    } finally {
      this.pendingLock = null;
    }
    this.editingId.set(c.id);
    this.error.set(null);
  }

  /** The claim editor's lock being asked for (true once held, false when refused), null when none is. */
  private pendingLock: Promise<boolean> | null = null;

  private fillFields(c: Claim): void {
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects === null ? '' : String(c.corrects));
    this.ref.set(c.ref ?? '');
    this.tags.set(c.tags.join(', '));
  }

  /** Why the loaded sheet already shows a DRAFT claim cannot be edited (locked by another user, or in a closed
   *  period), or null. */
  private refusal(c: Claim): string | null {
    if (c.lockedBy !== null && c.lockedBy.toLowerCase() !== this.me().toLowerCase()) {
      return `This claim is being edited by ${c.lockedBy}`;
    }
    const period = (this.session.sheet()?.periods ?? []).find((p) => p.name === c.period);
    if (period?.closed && !period.soft) return `Period ${period.name} is closed: its claims cannot be changed`;
    return null;
  }

  private fill(c: Claim): void {
    this.editingId.set(c.id);
    this.fillFields(c);
    this.error.set(null);
  }

  protected async cancel(): Promise<void> {
    const id = this.editingId();
    this.reset();
    if (id === null) return;
    this.clearRowError(id);
    try {
      await this.session.unlockClaim(id);
    } catch {
      // the editor is closed either way; a lock left behind ends when the sheet's today changes
    }
  }

  protected reset(): void {
    this.editingId.set(null);
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.corrects.set('');
    this.ref.set('');
    this.tags.set('');
    this.error.set(null);
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    if (this.pendingLock && !(await this.pendingLock)) {
      this.busy = false; // the editor was refused: nothing to save
      return;
    }
    const id = this.editingId();
    const claim = { amount: this.amount(), date: this.date(), note: this.note(), corrects: this.corrects(), ref: this.ref(),
      tags: this.tags() };
    try {
      if (id === null) await this.session.addClaim(this.person().id, claim);
      else await this.session.updateClaim(id, claim);
      this.reset();
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      if (id !== null && message.includes('is the total of its lines')) {
        // the claim's amount is fixed by its lines: no save of a typed amount can go through, so the editor is
        // closed (its lock released) and the form is back to adding, the refusal still shown
        this.reset();
        try {
          await this.session.unlockClaim(id);
        } catch {
          // closed either way; a lock left behind ends when the sheet's today changes
        }
      }
      this.error.set(message);
    } finally {
      this.busy = false;
    }
  }

  protected async addFromTemplate(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.claimFromTemplate(this.person().id, this.template());
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
