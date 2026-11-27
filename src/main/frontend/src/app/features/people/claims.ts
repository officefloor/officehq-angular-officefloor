import { Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Claim, ClaimAction, PROOF_KINDS, Person, Session } from '../../core/session';

// A person's claims, newest first, and the one form that adds a claim or saves the claim whose
// editor is open.
@Component({
  imports: [FigurePipe],
  selector: 'app-claims',
  template: `
    <form
      [attr.aria-label]="(editingId() === null ? 'Add claim for ' : 'Edit claim for ') + person().name"
      (submit)="submit($event)"
    >
      <label [for]="fieldId('amount')">Amount</label>
      <input
        [id]="fieldId('amount')"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="amount.set(value($event)); error.set(null)"
      />
      <label [for]="fieldId('date')">Date</label>
      <input
        [id]="fieldId('date')"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="date.set(value($event)); error.set(null)"
      />
      <label [for]="fieldId('note')">Note</label>
      <input
        [id]="fieldId('note')"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set(value($event)); error.set(null)"
      />
      <label [for]="fieldId('corrects')">Corrects claim no.</label>
      <input
        [id]="fieldId('corrects')"
        data-testid="claim-form-corrects"
        inputmode="numeric"
        [value]="corrects()"
        (input)="corrects.set(value($event)); error.set(null)"
      />
      <label [for]="fieldId('ref')">Reference</label>
      <input
        [id]="fieldId('ref')"
        data-testid="claim-form-ref"
        [value]="ref()"
        (input)="ref.set(value($event)); error.set(null)"
      />
      <label [for]="fieldId('tags')">Tags (comma separated)</label>
      <input
        [id]="fieldId('tags')"
        data-testid="claim-form-tags"
        [value]="tags()"
        (input)="tags.set(value($event)); error.set(null)"
      />
      <button type="submit" data-testid="claim-form-submit" [disabled]="saving()">
        {{ (editingId() === null ? 'Add claim' : 'Save claim') | figure }}
      </button>
      @if (error(); as err) {
        <p role="alert" data-testid="claim-form-error">{{ err | figure }}</p>
      }
    </form>

    <form [attr.aria-label]="'Add claim from template for ' + person().name" (submit)="addFromTemplate($event)">
      <label [for]="fieldId('template')">Template</label>
      <select
        [id]="fieldId('template')"
        data-testid="claim-template-select"
        (change)="template.set(value($event)); error.set(null)"
      >
        <option value="" [selected]="template() === ''">— choose —</option>
        @for (t of templateList(); track t.name) {
          <option [value]="t.name" [selected]="template() === t.name">{{ t.name | figure }}</option>
        }
      </select>
      <button type="submit" data-testid="claim-template-add" [disabled]="saving()">Add claim from template</button>
    </form>

    @if (person().claims.length > 0) {
      <ul [attr.aria-label]="'Claims of ' + person().name">
        @for (c of person().claims; track c.id) {
          <li [attr.data-testid]="'claim-row-' + c.id">
            <input
              type="checkbox"
              data-testid="claim-select"
              [attr.aria-label]="'Select claim of ' + c.amount + ' on ' + c.date"
              [checked]="session.selectedClaims().has(c.id)"
              (change)="session.selectClaim(c.id, checked($event))"
            />
            No.
            <span data-testid="claim-number">{{ (c.number ?? '') | figure }}</span>
            —
            <span data-testid="claim-amount">{{ c.amount | figure }}</span>
            —
            <span data-testid="claim-date">{{ c.date | figure }}</span>
            —
            <span data-testid="claim-note">{{ c.note | figure }}</span>
            — ref
            <span data-testid="claim-ref">{{ (c.ref ?? '') | figure }}</span>
            — tags
            <span data-testid="claim-tags">{{ ((c.tags ?? []).join(', ')) | figure }}</span>
            — batch
            <span data-testid="claim-batch">{{ (c.batch ?? '') | figure }}</span>
            — due
            <span data-testid="claim-due">{{ (c.due ?? 'n/a') | figure }}</span>
            — policy
            <span data-testid="claim-policy">{{ c.policy ?? 0 }}</span>
            — status
            <span data-testid="claim-status">{{ c.status | figure }}</span>
            — opened by
            <span data-testid="claim-opened-by">{{ (c.openedBy ?? '') | figure }}</span>
            — stated
            <span data-testid="claim-stated">{{ (c.stated ? 'yes' : 'no') | figure }}</span>
            — period
            <span data-testid="claim-period">{{ (c.period ?? '') | figure }}</span>
            — late entry
            <span data-testid="claim-late-entry">{{ (c.lateEntry ? 'yes' : 'no') | figure }}</span>
            — due by
            <span data-testid="claim-due-by">{{ c.dueBy | figure }}</span>
            — overdue
            <span data-testid="claim-overdue">{{ (c.overdue ? 'yes' : 'no') | figure }}</span>
            — waived
            <span data-testid="claim-waived">{{ (c.waived ? 'yes' : 'no') | figure }}</span>
            — review assigned to
            <span data-testid="claim-review-assigned">{{ (c.reviewAssignee ?? '') | figure }}</span>
            — held
            <span data-testid="claim-held">{{ (c.held ? 'yes' : 'no') | figure }}</span>
            — shared with
            <span data-testid="claim-shares">{{ (c.shares ?? '') | figure }}</span>
            — corrects
            <span data-testid="claim-corrects">{{ (c.corrects ?? '') | figure }}</span>
            — deferred
            <span data-testid="claim-deferred">{{ (c.deferred ? 'yes' : 'no') | figure }}</span>
            — until
            <span data-testid="claim-deferred-until">{{ (c.deferredUntil ?? '') | figure }}</span>
            — proofs
            <span data-testid="claim-proofs">{{ c.proofs | figure }}</span>
            @for (k of proofKinds; track k) {
              — {{ k }}
              <span [attr.data-testid]="'claim-proofs-' + k">{{ (c.proofKinds?.[k] ?? 0) | figure }}</span>
            }
            — split from
            <span data-testid="claim-split-from">{{ (c.splitFrom ?? '') | figure }}</span>
            — reminded
            <span data-testid="claim-reminded">{{ (c.reminded ?? '') | figure }}</span>
            — review late
            <span data-testid="claim-review-late">{{ (c.reviewLate ? 'yes' : 'no') | figure }}</span>
            — pending late
            <span data-testid="claim-pending-late">{{ (c.pendingLate ? 'yes' : 'no') | figure }}</span>
            <ol class="claim-log" [attr.aria-label]="'Status log of claim of ' + c.amount + ' on ' + c.date">
              @for (l of c.log; track $index) {
                <li data-testid="claim-log-line">{{ l.status }} by {{ l.by ?? '' }} on {{ l.on }} due={{ l.due ?? 'n/a' }}</li>
              }
            </ol>
            <ol class="claim-comments" [attr.aria-label]="'Comments on claim of ' + c.amount + ' on ' + c.date">
              @for (m of c.comments ?? []; track $index) {
                <li data-testid="claim-comments-line">{{ m.by ?? '' }} on {{ m.on }}: {{ m.text }}</li>
              }
            </ol>
            <ol class="claim-lines" [attr.aria-label]="'Lines of claim of ' + c.amount + ' on ' + c.date">
              @for (l of c.lines ?? []; track $index) {
                <li data-testid="claim-lines-line">{{ l.label }} {{ l.qty }} x {{ l.unit }}</li>
              }
            </ol>
            <label [for]="'claim-line-label-' + c.id">Line label</label>
            <input
              [id]="'claim-line-label-' + c.id"
              data-testid="claim-line-label"
              [value]="lineField(c.id, 'label')"
              (input)="setLineField(c.id, 'label', value($event))"
            />
            <label [for]="'claim-line-qty-' + c.id">Quantity</label>
            <input
              [id]="'claim-line-qty-' + c.id"
              data-testid="claim-line-qty"
              inputmode="numeric"
              [value]="lineField(c.id, 'qty')"
              (input)="setLineField(c.id, 'qty', value($event))"
            />
            <label [for]="'claim-line-unit-' + c.id">Unit amount</label>
            <input
              [id]="'claim-line-unit-' + c.id"
              data-testid="claim-line-unit"
              inputmode="decimal"
              [value]="lineField(c.id, 'unit')"
              (input)="setLineField(c.id, 'unit', value($event))"
            />
            <button
              type="button"
              data-testid="claim-line-add"
              [attr.aria-label]="'Add a line to claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="addLine(c)"
            >
              Add line
            </button>
            <label [for]="'claim-comment-text-' + c.id">Comment</label>
            <input
              [id]="'claim-comment-text-' + c.id"
              data-testid="claim-comment-text"
              [value]="commentText(c.id)"
              (input)="setCommentText(c.id, value($event))"
            />
            <button
              type="button"
              data-testid="claim-comment-add"
              [attr.aria-label]="'Comment claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="comment(c)"
            >
              Comment
            </button>
            <label [for]="'claim-reject-reason-' + c.id">Reject reason</label>
            <input
              [id]="'claim-reject-reason-' + c.id"
              data-testid="claim-reject-reason"
              [value]="rejectReason(c.id)"
              (input)="setRejectReason(c.id, value($event))"
            />
            @if (voidReasonList().length > 0) {
              <label [for]="'claim-void-reason-' + c.id">Void reason</label>
              <select
                [id]="'claim-void-reason-' + c.id"
                data-testid="claim-void-reason"
                (change)="setVoidReason(c.id, value($event))"
              >
                <option value="" [selected]="voidReason(c.id) === ''">— choose —</option>
                @for (r of voidReasonList(); track r) {
                  <option [value]="r" [selected]="voidReason(c.id) === r">{{ r | figure }}</option>
                }
              </select>
            }
            <label [for]="'claim-settle-date-' + c.id">Settle as of</label>
            <input
              [id]="'claim-settle-date-' + c.id"
              type="date"
              data-testid="claim-settle-date"
              [value]="settleDate(c.id)"
              (input)="setSettleDate(c.id, value($event))"
            />
            @for (a of actions; track a.action) {
              <button
                type="button"
                [attr.data-testid]="'claim-' + a.action"
                [attr.aria-label]="a.label + ' claim of ' + c.amount + ' on ' + c.date"
                [disabled]="busyId() === c.id"
                (click)="changeStatus(c, a.action)"
              >
                {{ a.label | figure }}
              </button>
            }
            <label [for]="'claim-proof-kind-' + c.id">Proof kind</label>
            <select
              [id]="'claim-proof-kind-' + c.id"
              data-testid="claim-proof-kind"
              (change)="setProofKind(c.id, value($event))"
            >
              <option value="" [selected]="proofKind(c.id) === ''">— receipt (default) —</option>
              @for (k of proofKinds; track k) {
                <option [value]="k" [selected]="proofKind(c.id) === k">{{ k | figure }}</option>
              }
            </select>
            <button
              type="button"
              data-testid="claim-proof"
              [attr.aria-label]="'Add a proof to claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="addProof(c)"
            >
              Add proof
            </button>
            <button
              type="button"
              data-testid="claim-timeline"
              [attr.aria-label]="'Show timeline of claim of ' + c.amount + ' on ' + c.date"
              (click)="showTimeline(c)"
            >
              Timeline
            </button>
            @if (timelines().get(c.id); as tl) {
              <ol class="claim-timeline" [attr.aria-label]="'Timeline of claim of ' + c.amount + ' on ' + c.date">
                @for (l of tl; track $index) {
                  <li data-testid="claim-timeline-line">{{ l }}</li>
                }
              </ol>
            }
            <button
              type="button"
              data-testid="claim-remind"
              [attr.aria-label]="'Remind claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="remind(c)"
            >
              Remind
            </button>
            <button
              type="button"
              data-testid="claim-waive"
              [attr.aria-label]="'Waive late charge of claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="waive(c)"
            >
              Waive late charge
            </button>
            <label [for]="'claim-review-user-' + c.id">Assign review to</label>
            <input
              [id]="'claim-review-user-' + c.id"
              data-testid="claim-review-user"
              [value]="reviewUser(c.id)"
              (input)="setReviewUser(c.id, value($event))"
            />
            <button
              type="button"
              data-testid="claim-review-assign"
              [attr.aria-label]="'Assign review of claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="assignReview(c)"
            >
              Assign review
            </button>
            <button
              type="button"
              data-testid="claim-hold"
              [attr.aria-label]="(c.held ? 'Release' : 'Hold') + ' claim of ' + c.amount + ' on ' + c.date"
              [attr.aria-pressed]="c.held ? 'true' : 'false'"
              [disabled]="busyId() === c.id"
              (click)="hold(c)"
            >
              {{ c.held ? 'Release' : 'Hold' }}
            </button>
            <label [for]="'claim-share-select-' + c.id">Share with</label>
            <select
              [id]="'claim-share-select-' + c.id"
              data-testid="claim-share-select"
              (change)="setShareWith(c.id, value($event))"
            >
              <option value="" [selected]="shareWith(c.id) === null">Choose a person</option>
              @for (o of others(); track o.id) {
                <option [value]="o.id" [selected]="shareWith(c.id) === o.id">{{ o.name | figure }}</option>
              }
            </select>
            <label [for]="'claim-share-pct-' + c.id">Share percent</label>
            <input
              [id]="'claim-share-pct-' + c.id"
              data-testid="claim-share-pct"
              inputmode="decimal"
              [value]="sharePct(c.id)"
              (input)="setSharePct(c.id, value($event))"
            />
            <button
              type="button"
              data-testid="claim-share-add"
              [attr.aria-label]="'Share claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="share(c)"
            >
              Share
            </button>
            <label [for]="'claim-defer-date-' + c.id">Defer until</label>
            <input
              [id]="'claim-defer-date-' + c.id"
              type="date"
              data-testid="claim-defer-date"
              [value]="deferDate(c.id)"
              (input)="setDeferDate(c.id, value($event))"
            />
            <button
              type="button"
              data-testid="claim-defer"
              [attr.aria-label]="'Defer claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="defer(c)"
            >
              Defer
            </button>
            <label [for]="'claim-date-new-' + c.id">New date</label>
            <input
              [id]="'claim-date-new-' + c.id"
              type="date"
              data-testid="claim-date-new"
              [value]="redateDate(c.id)"
              (input)="setRedateDate(c.id, value($event))"
            />
            <button
              type="button"
              data-testid="claim-redate"
              [attr.aria-label]="'Re-date claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="redate(c)"
            >
              Re-date
            </button>
            <label [for]="'claim-due-by-new-' + c.id">New due-by</label>
            <input
              [id]="'claim-due-by-new-' + c.id"
              type="date"
              data-testid="claim-due-by-new"
              [value]="dueByDate(c.id)"
              (input)="setDueByDate(c.id, value($event))"
            />
            <button
              type="button"
              data-testid="claim-set-due-by"
              [attr.aria-label]="'Set due-by of claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="setDueBy(c)"
            >
              Set due-by
            </button>
            <label [for]="'claim-split-amount-' + c.id">Split off</label>
            <input
              [id]="'claim-split-amount-' + c.id"
              data-testid="claim-split-amount"
              inputmode="decimal"
              [value]="splitAmount(c.id)"
              (input)="setSplitAmount(c.id, value($event))"
            />
            <button
              type="button"
              data-testid="claim-split"
              [attr.aria-label]="'Split claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="split(c)"
            >
              Split
            </button>
            <label [for]="'claim-settle-part-amount-' + c.id">Settle part</label>
            <input
              [id]="'claim-settle-part-amount-' + c.id"
              data-testid="claim-settle-part-amount"
              inputmode="decimal"
              [value]="settlePartAmount(c.id)"
              (input)="setSettlePartAmount(c.id, value($event))"
            />
            <button
              type="button"
              data-testid="claim-settle-part"
              [attr.aria-label]="'Settle part of claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="settlePart(c)"
            >
              Settle part
            </button>
            <label [for]="'claim-reassign-to-' + c.id">Move to</label>
            <select
              [id]="'claim-reassign-to-' + c.id"
              data-testid="claim-reassign-to"
              (change)="setReassignTo(c.id, value($event))"
            >
              <option value="" [selected]="reassignTo(c.id) === null">Choose a person</option>
              @for (o of others(); track o.id) {
                <option [value]="o.id" [selected]="reassignTo(c.id) === o.id">{{ o.name | figure }}</option>
              }
            </select>
            <button
              type="button"
              data-testid="claim-reassign"
              [attr.aria-label]="'Move claim of ' + c.amount + ' on ' + c.date + ' to another person'"
              [disabled]="busyId() === c.id"
              (click)="reassign(c)"
            >
              Move
            </button>
            <label [for]="'claim-inline-amount-' + c.id">New amount</label>
            <input
              [id]="'claim-inline-amount-' + c.id"
              data-testid="claim-inline-amount"
              inputmode="decimal"
              [value]="inlineAmount(c.id)"
              (input)="setInlineAmount(c.id, value($event))"
            />
            <button
              type="button"
              data-testid="claim-inline-save"
              [attr.aria-label]="'Save the new amount of claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="saveInline(c)"
            >
              Save amount
            </button>
            @if (editingId() === c.id) {
              <button type="button" data-testid="claim-cancel" (click)="cancel()">Cancel</button>
            } @else {
              <button
                type="button"
                data-testid="claim-edit"
                [attr.aria-label]="'Edit claim of ' + c.amount + ' on ' + c.date"
                [disabled]="busyId() === c.id"
                (click)="edit(c)"
              >
                Edit
              </button>
            }
            @if (claimError(); as ce) {
              @if (ce.id === c.id) {
                <p role="alert" data-testid="claim-error">{{ ce.message | figure }}</p>
              }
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

  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly ref = signal('');
  protected readonly tags = signal('');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  /** The refusal of the last action taken on a claim's row; cleared by the next action on a row. */
  protected readonly claimError = signal<{ id: number; message: string } | null>(null);
  protected readonly busyId = signal<number | null>(null);
  protected readonly actions: readonly { action: ClaimAction; label: string }[] = [
    { action: 'open', label: 'Open' },
    { action: 'settle', label: 'Settle' },
    { action: 'void', label: 'Void' },
    { action: 'approve', label: 'Approve' },
    { action: 'reject', label: 'Reject' },
    { action: 'resettle', label: 'Re-settle' },
    { action: 'delete', label: 'Delete' },
    { action: 'restore', label: 'Restore' },
    { action: 'review', label: 'Review' },
  ];
  /** The reason chosen for voiding each claim, by claim id. */
  protected readonly voidReasons = signal<ReadonlyMap<number, string>>(new Map());
  /** The sheet's void reasons, in the order added. */
  protected readonly voidReasonList = computed(() =>
    (this.session.sheet()?.voidReasons ?? []).map((v) => v.reason),
  );
  /** The sheet's claim templates. */
  protected readonly templateList = computed(() => this.session.sheet()?.templates ?? []);
  /** The template chosen in this person's template select. */
  protected readonly template = signal('');

  /** The reason typed for rejecting each pending claim, by claim id. */
  protected readonly rejectReasons = signal<ReadonlyMap<number, string>>(new Map());

  /** The other people on the sheet, a claim can move to. */
  protected readonly others = computed(() =>
    (this.session.sheet()?.people ?? []).filter((p) => p.id !== this.person().id),
  );
  /** The person chosen to move each claim to, by claim id. */
  protected readonly reassignTargets = signal<ReadonlyMap<number, number>>(new Map());

  protected reassignTo(id: number): number | null {
    return this.reassignTargets().get(id) ?? null;
  }

  protected setReassignTo(id: number, personId: string): void {
    this.claimError.set(null);
    this.reassignTargets.update((m) => {
      const next = new Map(m);
      if (personId === '') next.delete(id);
      else next.set(id, Number(personId));
      return next;
    });
  }

  protected async reassign(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.reassignClaim(c.id, this.reassignTo(c.id));
      if (err) this.claimError.set({ id: c.id, message: err });
      else this.reassignTargets.update((m) => {
        const next = new Map(m);
        next.delete(c.id);
        return next;
      });
    } finally {
      this.busyId.set(null);
    }
  }

  /** The amount typed in each claim's row, by claim id. */
  protected readonly inlineAmounts = signal<ReadonlyMap<number, string>>(new Map());

  protected inlineAmount(id: number): string {
    return this.inlineAmounts().get(id) ?? '';
  }

  protected setInlineAmount(id: number, amount: string): void {
    this.claimError.set(null);
    this.inlineAmounts.update((m) => new Map(m).set(id, amount));
  }

  /**
   * The row's save-amount button: save the draft with the typed amount, keeping its date, note and correction,
   * under exactly the claim form's rules (the server decides); a refusal shows on the claim.
   */
  protected async saveInline(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.updateClaim(c.id, {
        amount: this.inlineAmount(c.id),
        date: c.date,
        note: c.note,
        corrects: c.corrects ?? '',
        ref: c.ref ?? '',
        tags: (c.tags ?? []).join(','),
      });
      if (err) this.claimError.set({ id: c.id, message: err });
      else this.setInlineAmount(c.id, '');
    } finally {
      this.busyId.set(null);
    }
  }

  /** The new line typed on each claim's row, by claim id. */
  protected readonly lineFields = signal<ReadonlyMap<number, { label: string; qty: string; unit: string }>>(
    new Map(),
  );

  protected lineField(id: number, key: 'label' | 'qty' | 'unit'): string {
    return this.lineFields().get(id)?.[key] ?? '';
  }

  protected setLineField(id: number, key: 'label' | 'qty' | 'unit', text: string): void {
    this.claimError.set(null);
    this.lineFields.update((m) => {
      const was = m.get(id) ?? { label: '', qty: '', unit: '' };
      return new Map(m).set(id, { ...was, [key]: text });
    });
  }

  protected async addLine(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.addClaimLine(
        c.id,
        this.lineField(c.id, 'label'),
        this.lineField(c.id, 'qty'),
        this.lineField(c.id, 'unit'),
      );
      if (err) this.claimError.set({ id: c.id, message: err });
      else
        this.lineFields.update((m) => {
          const next = new Map(m);
          next.delete(c.id);
          return next;
        });
    } finally {
      this.busyId.set(null);
    }
  }

  /** The comment typed on each claim's row, by claim id. */
  protected readonly commentTexts = signal<ReadonlyMap<number, string>>(new Map());

  protected commentText(id: number): string {
    return this.commentTexts().get(id) ?? '';
  }

  protected setCommentText(id: number, text: string): void {
    this.claimError.set(null);
    this.commentTexts.update((m) => new Map(m).set(id, text));
  }

  protected async comment(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.commentClaim(c.id, this.commentText(c.id));
      if (err) this.claimError.set({ id: c.id, message: err });
      else this.setCommentText(c.id, '');
    } finally {
      this.busyId.set(null);
    }
  }

  /** Each claim's shown timeline, newest first, by claim id. */
  protected readonly timelines = signal<ReadonlyMap<number, readonly string[]>>(new Map());

  protected async showTimeline(c: Claim): Promise<void> {
    this.claimError.set(null);
    this.timelines.update((m) => {
      const next = new Map(m);
      next.delete(c.id);
      return next;
    });
    const res = await this.session.claimTimeline(c.id);
    if (typeof res === 'string') {
      this.claimError.set({ id: c.id, message: res });
      return;
    }
    this.timelines.update((m) => new Map(m).set(c.id, res));
  }

  protected async remind(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.remindClaim(c.id);
      if (err) this.claimError.set({ id: c.id, message: err });
    } finally {
      this.busyId.set(null);
    }
  }

  protected async waive(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.waiveClaim(c.id);
      if (err) this.claimError.set({ id: c.id, message: err });
    } finally {
      this.busyId.set(null);
    }
  }

  /** The user typed to assign each claim's review to, by claim id. */
  protected readonly reviewUsers = signal<ReadonlyMap<number, string>>(new Map());

  protected reviewUser(id: number): string {
    return this.reviewUsers().get(id) ?? '';
  }

  protected setReviewUser(id: number, user: string): void {
    const next = new Map(this.reviewUsers());
    next.set(id, user);
    this.reviewUsers.set(next);
    if (this.claimError()?.id === id) this.claimError.set(null);
  }

  protected async assignReview(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.assignReview(c.id, this.reviewUser(c.id));
      if (err) this.claimError.set({ id: c.id, message: err });
    } finally {
      this.busyId.set(null);
    }
  }

  /** The person chosen to share each claim with, by claim id. */
  protected readonly shareTargets = signal<ReadonlyMap<number, number>>(new Map());
  /** The share percent typed for each claim, by claim id. */
  protected readonly sharePcts = signal<ReadonlyMap<number, string>>(new Map());

  protected shareWith(id: number): number | null {
    return this.shareTargets().get(id) ?? null;
  }

  protected setShareWith(id: number, personId: string): void {
    this.claimError.set(null);
    this.shareTargets.update((m) => {
      const next = new Map(m);
      if (personId === '') next.delete(id);
      else next.set(id, Number(personId));
      return next;
    });
  }

  protected sharePct(id: number): string {
    return this.sharePcts().get(id) ?? '';
  }

  protected setSharePct(id: number, pct: string): void {
    this.claimError.set(null);
    this.sharePcts.update((m) => new Map(m).set(id, pct));
  }

  protected async share(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.shareClaim(c.id, this.shareWith(c.id), this.sharePct(c.id));
      if (err) this.claimError.set({ id: c.id, message: err });
    } finally {
      this.busyId.set(null);
    }
  }

  protected async hold(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.holdClaim(c.id);
      if (err) this.claimError.set({ id: c.id, message: err });
    } finally {
      this.busyId.set(null);
    }
  }

  /** The date typed to defer each claim until, by claim id. */
  protected readonly deferDates = signal<ReadonlyMap<number, string>>(new Map());

  protected deferDate(id: number): string {
    return this.deferDates().get(id) ?? '';
  }

  protected setDeferDate(id: number, date: string): void {
    this.claimError.set(null);
    this.deferDates.update((m) => new Map(m).set(id, date));
  }

  protected async defer(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.deferClaim(c.id, this.deferDate(c.id));
      if (err) this.claimError.set({ id: c.id, message: err });
    } finally {
      this.busyId.set(null);
    }
  }

  /** The new date typed for each claim, by claim id. */
  protected readonly redateDates = signal<ReadonlyMap<number, string>>(new Map());

  protected redateDate(id: number): string {
    return this.redateDates().get(id) ?? '';
  }

  protected setRedateDate(id: number, date: string): void {
    this.claimError.set(null);
    this.redateDates.update((m) => new Map(m).set(id, date));
  }

  protected async redate(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.redateClaim(c.id, this.redateDate(c.id));
      if (err) this.claimError.set({ id: c.id, message: err });
    } finally {
      this.busyId.set(null);
    }
  }

  /** The due-by typed for each claim, by claim id. */
  protected readonly dueByDates = signal<ReadonlyMap<number, string>>(new Map());

  protected dueByDate(id: number): string {
    return this.dueByDates().get(id) ?? '';
  }

  protected setDueByDate(id: number, date: string): void {
    this.claimError.set(null);
    this.dueByDates.update((m) => new Map(m).set(id, date));
  }

  protected async setDueBy(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.setClaimDueBy(c.id, this.dueByDate(c.id));
      if (err) this.claimError.set({ id: c.id, message: err });
    } finally {
      this.busyId.set(null);
    }
  }

  /** The amount typed to split off each claim, by claim id. */
  protected readonly splitAmounts = signal<ReadonlyMap<number, string>>(new Map());

  protected splitAmount(id: number): string {
    return this.splitAmounts().get(id) ?? '';
  }

  protected setSplitAmount(id: number, amount: string): void {
    this.claimError.set(null);
    this.splitAmounts.update((m) => new Map(m).set(id, amount));
  }

  protected async split(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.splitClaim(c.id, this.splitAmount(c.id));
      if (err) this.claimError.set({ id: c.id, message: err });
      else this.setSplitAmount(c.id, '');
    } finally {
      this.busyId.set(null);
    }
  }

  /** The amount typed to part-settle each claim, by claim id. */
  protected readonly settlePartAmounts = signal<ReadonlyMap<number, string>>(new Map());

  protected settlePartAmount(id: number): string {
    return this.settlePartAmounts().get(id) ?? '';
  }

  protected setSettlePartAmount(id: number, amount: string): void {
    this.claimError.set(null);
    this.settlePartAmounts.update((m) => new Map(m).set(id, amount));
  }

  protected async settlePart(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.settlePart(c.id, this.settlePartAmount(c.id));
      if (err) this.claimError.set({ id: c.id, message: err });
      else this.setSettlePartAmount(c.id, '');
    } finally {
      this.busyId.set(null);
    }
  }

  protected readonly proofKinds = PROOF_KINDS;
  /** The proof kind chosen per claim ('' = none chosen: a receipt). */
  protected readonly proofKindChoices = signal<ReadonlyMap<number, string>>(new Map());

  protected proofKind(id: number): string {
    return this.proofKindChoices().get(id) ?? '';
  }

  protected setProofKind(id: number, kind: string): void {
    this.claimError.set(null);
    this.proofKindChoices.update((m) => new Map(m).set(id, kind));
  }

  protected async addProof(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const err = await this.session.addClaimProof(c.id, this.proofKind(c.id));
      if (err) this.claimError.set({ id: c.id, message: err });
      else this.setProofKind(c.id, '');
    } finally {
      this.busyId.set(null);
    }
  }

  /** The as-of date typed to settle each claim at (blank = as it stands), by claim id. */
  protected readonly settleDates = signal<ReadonlyMap<number, string>>(new Map());

  protected settleDate(id: number): string {
    return this.settleDates().get(id) ?? '';
  }

  protected setSettleDate(id: number, date: string): void {
    this.claimError.set(null);
    this.settleDates.update((m) => new Map(m).set(id, date));
  }

  protected rejectReason(id: number): string {
    return this.rejectReasons().get(id) ?? '';
  }

  protected setRejectReason(id: number, reason: string): void {
    this.claimError.set(null);
    this.rejectReasons.update((m) => new Map(m).set(id, reason));
  }

  protected voidReason(id: number): string {
    const r = this.voidReasons().get(id) ?? '';
    return this.voidReasonList().includes(r) ? r : '';
  }

  protected setVoidReason(id: number, reason: string): void {
    this.claimError.set(null);
    this.voidReasons.update((m) => new Map(m).set(id, reason));
  }

  protected async changeStatus(c: Claim, action: ClaimAction): Promise<void> {
    if (this.busyId() !== null) return;
    this.claimError.set(null);
    this.busyId.set(c.id);
    try {
      const reason =
        action === 'reject' ? this.rejectReason(c.id) : action === 'void' ? this.voidReason(c.id) : '';
      const on = action === 'settle' ? this.settleDate(c.id) : '';
      const err = await this.session.changeClaimStatus(c.id, action, reason, on);
      if (err) this.claimError.set({ id: c.id, message: err });
      else if (action === 'reject') this.setRejectReason(c.id, '');
      else if (action === 'settle') this.setSettleDate(c.id, '');
      else if (action === 'void') this.setVoidReason(c.id, '');
    } finally {
      this.busyId.set(null);
    }
  }

  protected fieldId(field: string): string {
    return `claim-form-${field}-${this.person().id}`;
  }

  protected checked(e: Event): boolean {
    return (e.target as HTMLInputElement).checked;
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  /** Re-open the editor of a claim the signed-in user still holds the lock on (after a re-load of the sheet). */
  ngOnInit(): void {
    const me = this.session.user();
    const mine = me === null ? undefined : this.person().claims.find((c) => c.lockedBy === me && c.status === 'DRAFT');
    if (mine) this.fill(mine);
  }

  /** The lock request of the editor just opened, while it runs: a save waits for it. */
  private pendingLock: Promise<boolean> | null = null;

  /**
   * Why the signed-in user may not edit the claim, as far as the loaded sheet tells (the server decides in the
   * end); null when nothing on screen stands in the way.
   */
  private editRefusal(c: Claim): string | null {
    const sheet = this.session.sheet();
    const me = this.session.user();
    if (sheet?.archived) return 'This sheet is archived; it may not be changed.';
    if (sheet && me !== null) {
      const role = sheet.roles.find((r) => r.user === me)?.role;
      const delegated = sheet.delegations.some((d) => d.user === me && d.from <= sheet.today && d.to >= sheet.today);
      if (role === 'viewer' && !delegated) return 'A viewer may not change the sheet.';
    }
    if (c.status !== 'DRAFT') {
      // Only a draft can be edited: to change an open claim, void it and add a new one.
      return `A ${c.status} claim cannot be edited; only a draft can.`;
    }
    // As on the server: a claim whose (fixed) due-by falls in a closed period cannot be changed.
    const closed = sheet?.periods.find((p) => p.closed && p.from <= c.dueBy && c.dueBy <= p.to);
    if (closed) return `The claim's due-by is in the closed period ${closed.name}.`;
    if (c.lockedBy !== null && c.lockedBy !== me) return `The claim is being edited by ${c.lockedBy}.`;
    return null;
  }

  /**
   * The edit button: open the claim's editor and lock the claim on the server. A claim that cannot be edited
   * (or is locked by another user) is refused with an error on the claim, and the editor does not open.
   */
  protected async edit(c: Claim): Promise<void> {
    if (this.busyId() !== null || this.pendingLock !== null) return;
    this.claimError.set(null);
    const refusal = this.editRefusal(c);
    if (refusal) {
      this.claimError.set({ id: c.id, message: refusal });
      return;
    }
    const was = this.editingId();
    this.fill(c);
    this.busyId.set(c.id);
    const lock = this.session.lockClaim(c.id).then(async (err) => {
      if (err) {
        if (this.editingId() === c.id) this.reset();
        this.claimError.set({ id: c.id, message: err });
        return false;
      }
      if (was !== null && was !== c.id) await this.session.unlockClaim(was);
      return true;
    });
    this.pendingLock = lock;
    try {
      await lock;
    } finally {
      this.pendingLock = null;
      this.busyId.set(null);
    }
  }

  /** The cancel button: close the editor and release the claim's lock. */
  protected async cancel(): Promise<void> {
    const id = this.editingId();
    this.reset();
    this.claimError.set(null);
    if (id !== null) await this.session.unlockClaim(id);
  }

  private fill(c: Claim): void {
    this.editingId.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects === null ? '' : c.corrects);
    this.ref.set(c.ref ?? '');
    this.tags.set((c.tags ?? []).join(', '));
    this.error.set(null);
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

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.claimError.set(null);
    this.saving.set(true);
    try {
      const pending = this.pendingLock;
      // A save of an editor whose lock was refused saves nothing: the refusal shows on the claim.
      if (pending !== null && this.editingId() !== null && !(await pending)) return;
      const id = this.editingId();
      const input = { amount: this.amount(), date: this.date(), note: this.note(), corrects: this.corrects(), ref: this.ref(), tags: this.tags() };
      const err =
        id === null
          ? await this.session.addClaim(this.person().id, input)
          : await this.session.updateClaim(id, input);
      if (err && id !== null) {
        // A refused save of an editor closes it (the claim keeps what it had) and shows why on the claim, so
        // the form is back to adding.
        this.reset();
        this.claimError.set({ id, message: err });
        await this.session.unlockClaim(id);
      } else if (err) this.error.set(err);
      else this.reset();
    } finally {
      this.saving.set(false);
    }
  }

  /** Add a DRAFT claim from the chosen template; a refusal shows on the claim form. */
  protected async addFromTemplate(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.claimError.set(null);
    this.saving.set(true);
    try {
      const err = await this.session.addClaimFromTemplate(this.person().id, this.template());
      if (err) this.error.set(err);
    } finally {
      this.saving.set(false);
    }
  }
}
