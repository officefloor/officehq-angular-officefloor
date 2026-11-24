import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Session } from '../../core/session';
import { ClaimAction, ClaimDto, PersonDto, SheetStore } from '../../core/sheet-store';

const AMOUNT = /^-?\d+(\.\d{1,2})?$/;
const CORRECTS = /^(\d+|.+-\d+)$/;
const DATE = /^\d{4}-\d{2}-\d{2}$/;

// A person's claims: a form that adds a claim, or edits one whose editor is open, and the list of
// the person's claims, newest first.
@Component({
  selector: 'app-claims',
  template: `
    <form (submit)="submit($event)" [attr.aria-label]="formLabel()">
      <label [for]="fid('amount')">Amount</label>
      <input
        [id]="fid('amount')"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="onField(amount, $event)"
      />
      <label [for]="fid('date')">Date</label>
      <input
        [id]="fid('date')"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="onField(date, $event)"
      />
      <label [for]="fid('note')">Note</label>
      <input
        [id]="fid('note')"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="onField(note, $event)"
      />
      <label [for]="fid('corrects')">Corrects claim no.</label>
      <input
        [id]="fid('corrects')"
        data-testid="claim-form-corrects"
        inputmode="numeric"
        [value]="corrects()"
        (input)="onField(corrects, $event)"
      />
      <label [for]="fid('ref')">Reference</label>
      <input
        [id]="fid('ref')"
        data-testid="claim-form-ref"
        [value]="ref()"
        (input)="onField(ref, $event)"
      />
      <label [for]="fid('tags')">Tags (comma separated)</label>
      <input
        [id]="fid('tags')"
        data-testid="claim-form-tags"
        [value]="tags()"
        (input)="onField(tags, $event)"
      />
      <button type="submit" data-testid="claim-form-submit">
        {{ editingId() === null ? 'Add claim' : 'Save claim' }}
      </button>
      @if (error()) {
        <p role="alert" data-testid="claim-form-error">{{ error() }}</p>
      }
    </form>
    <div role="group" [attr.aria-label]="'Add claim from template for ' + person().name">
      <label [for]="fid('template')">Template</label>
      <select
        [id]="fid('template')"
        data-testid="claim-template-select"
        [value]="template()"
        (change)="onTemplate($event)"
      >
        <option value="">Choose a template</option>
        @for (t of templates(); track t.name) {
          <option [value]="t.name" [selected]="t.name === template()">{{ t.name }}</option>
        }
      </select>
      <button type="button" data-testid="claim-template-add" (click)="addFromTemplate()">
        Add claim from template
      </button>
    </div>
    @if (person().claims.length > 0) {
      <ul [attr.aria-label]="'Claims of ' + person().name">
        @for (c of person().claims; track c.id) {
          <li [attr.data-testid]="'claim-row-' + c.id">
            <input
              type="checkbox"
              data-testid="claim-select"
              [attr.aria-label]="'Select claim of ' + c.amount + ' on ' + c.date"
              [checked]="sheets.selectedClaims().has(c.id)"
              (change)="onSelect(c, $event)"
            />
            @if (c.number) {No. }<span data-testid="claim-number">{{ c.number }}</span>
            <span data-testid="claim-amount">{{ c.amount }}</span>
            on <span data-testid="claim-date">{{ c.date }}</span>
            <span data-testid="claim-note">{{ c.note }}</span>
            @if (c.ref) {— ref }<span data-testid="claim-ref">{{ c.ref }}</span>
            @if (c.tags) {— tags }<span data-testid="claim-tags">{{ c.tags }}</span>
            @if (c.corrects) {— corrects No. }<span data-testid="claim-corrects">{{ c.corrects }}</span>
            — due <span data-testid="claim-due">{{ c.due }}</span>
            — policy v<span data-testid="claim-policy">{{ c.policy }}</span>
            <span data-testid="claim-status">{{ c.status }}</span>
            — review late <span data-testid="claim-review-late">{{ c.reviewLate }}</span>
            — pending late <span data-testid="claim-pending-late">{{ c.pendingLate }}</span>
            @if (c.reviewAssigned) {— review assigned to }<span data-testid="claim-review-assigned">{{ c.reviewAssigned }}</span>
            @if (c.batch) {in batch }<span data-testid="claim-batch">{{ c.batch }}</span>
            @if (c.openedBy) {opened by }<span data-testid="claim-opened-by">{{ c.openedBy }}</span>
            — stated <span data-testid="claim-stated">{{ c.stated }}</span>
            @if (c.period) {— period }<span data-testid="claim-period">{{ c.period }}</span>
            — due by <span data-testid="claim-due-by">{{ c.dueBy }}</span>
            — overdue <span data-testid="claim-overdue">{{ c.overdue }}</span>
            — waived <span data-testid="claim-waived">{{ c.waived }}</span>
            — held <span data-testid="claim-held">{{ c.held }}</span>
            — deferred <span data-testid="claim-deferred">{{ c.deferred }}</span>
            @if (c.deferredUntil) {until }<span data-testid="claim-deferred-until">{{ c.deferredUntil }}</span>
            — proofs <span data-testid="claim-proofs">{{ c.proofs }}</span>
            (receipts <span data-testid="claim-proofs-receipt">{{ c.proofReceipts }}</span>,
            photos <span data-testid="claim-proofs-photo">{{ c.proofPhotos }}</span>)
            @if (c.shares) {— shared with }<span data-testid="claim-shares">{{ c.shares }}</span>
            @if (c.splitFrom) {— split from No. }<span data-testid="claim-split-from">{{ c.splitFrom }}</span>
            — late entry <span data-testid="claim-late-entry">{{ c.lateEntry }}</span>
            @if (c.reminded) {— reminded }<span data-testid="claim-reminded">{{ c.reminded }}</span>
            <ol aria-label="Status log">
              @for (line of c.log; track $index) {
                <li data-testid="claim-log-line">{{ line }}</li>
              }
            </ol>
            <ol aria-label="Lines">
              @for (line of c.lines; track $index) {
                <li data-testid="claim-lines-line">{{ line }}</li>
              }
            </ol>
            <label [for]="'claim-line-label-' + c.id">Line label</label>
            <input
              [id]="'claim-line-label-' + c.id"
              data-testid="claim-line-label"
              [value]="lineFields()[c.id]?.label ?? ''"
              (input)="onLineField(c, 'label', $event)"
            />
            <label [for]="'claim-line-qty-' + c.id">Quantity</label>
            <input
              [id]="'claim-line-qty-' + c.id"
              data-testid="claim-line-qty"
              inputmode="numeric"
              [value]="lineFields()[c.id]?.qty ?? ''"
              (input)="onLineField(c, 'qty', $event)"
            />
            <label [for]="'claim-line-unit-' + c.id">Unit amount</label>
            <input
              [id]="'claim-line-unit-' + c.id"
              data-testid="claim-line-unit"
              inputmode="decimal"
              [value]="lineFields()[c.id]?.unit ?? ''"
              (input)="onLineField(c, 'unit', $event)"
            />
            <button
              type="button"
              data-testid="claim-line-add"
              [attr.aria-label]="'Add line to claim of ' + c.amount + ' on ' + c.date"
              (click)="addLine(c)"
            >
              Add line
            </button>
            <ol aria-label="Comments">
              @for (line of c.comments; track $index) {
                <li data-testid="claim-comments-line">{{ line }}</li>
              }
            </ol>
            <label [for]="'claim-comment-text-' + c.id">Comment</label>
            <input
              [id]="'claim-comment-text-' + c.id"
              data-testid="claim-comment-text"
              [value]="commentTexts()[c.id] ?? ''"
              (input)="onCommentText(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-comment-add"
              [attr.aria-label]="'Add comment to claim of ' + c.amount + ' on ' + c.date"
              (click)="addComment(c)"
            >
              Add comment
            </button>
            <label [for]="'claim-review-user-' + c.id">Assign review to</label>
            <input
              [id]="'claim-review-user-' + c.id"
              data-testid="claim-review-user"
              [value]="reviewUsers()[c.id] ?? ''"
              (input)="onReviewUser(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-review-assign"
              [attr.aria-label]="'Assign review of claim of ' + c.amount + ' on ' + c.date"
              (click)="assignReview(c)"
            >
              Assign review
            </button>
            <label [for]="'claim-reject-reason-' + c.id">Reject reason</label>
            <input
              [id]="'claim-reject-reason-' + c.id"
              data-testid="claim-reject-reason"
              [value]="rejectReasons()[c.id] ?? ''"
              (input)="onRejectReason(c, $event)"
            />
            @if (voidReasons().length) {
              <label [for]="'claim-void-reason-' + c.id">Void reason</label>
              <select
                [id]="'claim-void-reason-' + c.id"
                data-testid="claim-void-reason"
                (change)="onVoidReason(c, $event)"
              >
                <option value="" [selected]="!voidChoices()[c.id]">Choose a reason</option>
                @for (r of voidReasons(); track r) {
                  <option [value]="r" [selected]="voidChoices()[c.id] === r">{{ r }}</option>
                }
              </select>
            }
            <label [for]="'claim-settle-date-' + c.id">Settle as of</label>
            <input
              [id]="'claim-settle-date-' + c.id"
              type="date"
              data-testid="claim-settle-date"
              [value]="settleDates()[c.id] ?? ''"
              (input)="onSettleDate(c, $event)"
            />
            @for (a of actions; track a.action) {
              <button
                type="button"
                [attr.data-testid]="'claim-' + a.action"
                [attr.aria-label]="a.label + ' claim of ' + c.amount + ' on ' + c.date"
                (click)="act(c, a.action)"
              >
                {{ a.label }}
              </button>
            }
            <label [for]="'claim-due-by-new-' + c.id">Due by</label>
            <input
              [id]="'claim-due-by-new-' + c.id"
              type="date"
              data-testid="claim-due-by-new"
              [value]="dueByDates()[c.id] ?? ''"
              (input)="onDueByDate(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-set-due-by"
              [attr.aria-label]="'Set due-by of claim of ' + c.amount + ' on ' + c.date"
              (click)="setDueBy(c)"
            >
              Set due-by
            </button>
            <label [for]="'claim-defer-date-' + c.id">Defer until</label>
            <input
              [id]="'claim-defer-date-' + c.id"
              type="date"
              data-testid="claim-defer-date"
              [value]="deferDates()[c.id] ?? ''"
              (input)="onDeferDate(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-defer"
              [attr.aria-label]="'Defer claim of ' + c.amount + ' on ' + c.date"
              (click)="defer(c)"
            >
              Defer
            </button>
            <button
              type="button"
              data-testid="claim-remind"
              [attr.aria-label]="'Remind claim of ' + c.amount + ' on ' + c.date"
              (click)="remind(c)"
            >
              Remind
            </button>
            <button
              type="button"
              data-testid="claim-hold"
              [attr.aria-label]="(c.held === 'yes' ? 'Release' : 'Hold') + ' claim of ' + c.amount + ' on ' + c.date"
              (click)="toggleHold(c)"
            >
              {{ c.held === 'yes' ? 'Release' : 'Hold' }}
            </button>
            <button
              type="button"
              data-testid="claim-waive"
              [attr.aria-label]="'Waive late charge of claim of ' + c.amount + ' on ' + c.date"
              (click)="waive(c)"
            >
              Waive late charge
            </button>
            <button
              type="button"
              data-testid="claim-timeline"
              [attr.aria-label]="'Timeline of claim of ' + c.amount + ' on ' + c.date"
              (click)="timeline(c)"
            >
              Timeline
            </button>
            @if (timelines()[c.id]; as lines) {
              <ol aria-label="Timeline">
                @for (line of lines; track $index) {
                  <li data-testid="claim-timeline-line">{{ line }}</li>
                }
              </ol>
            }
            <label [for]="'claim-date-new-' + c.id">Re-date to</label>
            <input
              [id]="'claim-date-new-' + c.id"
              type="date"
              data-testid="claim-date-new"
              [value]="redates()[c.id] ?? ''"
              (input)="onRedate(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-redate"
              [attr.aria-label]="'Re-date claim of ' + c.amount + ' on ' + c.date"
              (click)="redate(c)"
            >
              Re-date
            </button>
            <label [for]="'claim-split-amount-' + c.id">Split off amount</label>
            <input
              [id]="'claim-split-amount-' + c.id"
              data-testid="claim-split-amount"
              inputmode="decimal"
              [value]="splitAmounts()[c.id] ?? ''"
              (input)="onSplitAmount(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-split"
              [attr.aria-label]="'Split claim of ' + c.amount + ' on ' + c.date"
              (click)="split(c)"
            >
              Split
            </button>
            <label [for]="'claim-settle-part-amount-' + c.id">Part-settle amount</label>
            <input
              [id]="'claim-settle-part-amount-' + c.id"
              data-testid="claim-settle-part-amount"
              inputmode="decimal"
              [value]="partAmounts()[c.id] ?? ''"
              (input)="onPartAmount(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-settle-part"
              [attr.aria-label]="'Part-settle claim of ' + c.amount + ' on ' + c.date"
              (click)="settlePart(c)"
            >
              Part-settle
            </button>
            <label [for]="'claim-proof-kind-' + c.id">Proof kind</label>
            <select
              [id]="'claim-proof-kind-' + c.id"
              data-testid="claim-proof-kind"
              (change)="onProofKind(c, $event)"
            >
              <option value="" [selected]="!proofKinds()[c.id]">Choose a kind (receipt)</option>
              <option value="receipt" [selected]="proofKinds()[c.id] === 'receipt'">Receipt</option>
              <option value="photo" [selected]="proofKinds()[c.id] === 'photo'">Photo</option>
            </select>
            <button
              type="button"
              data-testid="claim-proof"
              [attr.aria-label]="'Add proof to claim of ' + c.amount + ' on ' + c.date"
              (click)="addProof(c)"
            >
              Add proof
            </button>
            <button
              type="button"
              data-testid="claim-resettle"
              [attr.aria-label]="'Re-settle claim of ' + c.amount + ' on ' + c.date"
              (click)="resettle(c)"
            >
              Re-settle
            </button>
            <label [for]="'claim-share-select-' + c.id">Share with</label>
            <select
              [id]="'claim-share-select-' + c.id"
              data-testid="claim-share-select"
              (change)="onShareWith(c, $event)"
            >
              <option value="" [selected]="!shareWith()[c.id]">Choose a person</option>
              @for (o of everyone(); track o.id) {
                <option [value]="o.id" [selected]="shareWith()[c.id] === o.id">{{ o.name }}</option>
              }
            </select>
            <label [for]="'claim-share-pct-' + c.id">Share percent</label>
            <input
              [id]="'claim-share-pct-' + c.id"
              data-testid="claim-share-pct"
              inputmode="decimal"
              [value]="sharePcts()[c.id] ?? ''"
              (input)="onSharePct(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-share-add"
              [attr.aria-label]="'Share claim of ' + c.amount + ' on ' + c.date"
              (click)="share(c)"
            >
              Share
            </button>
            <label [for]="'claim-reassign-to-' + c.id">Move to</label>
            <select
              [id]="'claim-reassign-to-' + c.id"
              data-testid="claim-reassign-to"
              (change)="onReassignTo(c, $event)"
            >
              <option value="" [selected]="!reassignTo()[c.id]">Choose a person</option>
              @for (o of others(); track o.id) {
                <option [value]="o.id" [selected]="reassignTo()[c.id] === o.id">{{ o.name }}</option>
              }
            </select>
            <button
              type="button"
              data-testid="claim-reassign"
              [attr.aria-label]="'Move claim of ' + c.amount + ' on ' + c.date + ' to another person'"
              (click)="reassign(c)"
            >
              Move
            </button>
            <label [for]="'claim-inline-amount-' + c.id">New amount</label>
            <input
              [id]="'claim-inline-amount-' + c.id"
              data-testid="claim-inline-amount"
              inputmode="decimal"
              [value]="inlineAmounts()[c.id] ?? ''"
              (input)="onInlineAmount(c, $event)"
            />
            <button
              type="button"
              data-testid="claim-inline-save"
              [attr.aria-label]="'Save new amount of claim of ' + c.amount + ' on ' + c.date"
              (click)="saveInline(c)"
            >
              Save amount
            </button>
            <button
              type="button"
              data-testid="claim-edit"
              [attr.aria-label]="'Edit claim of ' + c.amount + ' on ' + c.date"
              (click)="openEditor(c)"
            >
              Edit
            </button>
            @if (editingId() === c.id) {
              <button
                type="button"
                data-testid="claim-cancel"
                [attr.aria-label]="'Cancel editing claim of ' + c.amount + ' on ' + c.date"
                (click)="cancelEditor(c)"
              >
                Cancel
              </button>
            }
            @if (rowErrors()[c.id]; as rowError) {
              <p role="alert" data-testid="claim-error">{{ rowError }}</p>
            }
          </li>
        }
      </ul>
    }
  `,
})
export class Claims {
  protected readonly sheets = inject(SheetStore);
  protected readonly session = inject(Session);
  readonly person = input.required<PersonDto>();
  protected readonly amount = signal('');
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly ref = signal('');
  protected readonly tags = signal('');
  protected readonly editingId = signal<number | null>(null);
  /** The open editor's lock on its claim: being taken (the edit button was pressed and the store has
   *  not answered yet), held, or refused (another user's editor locks it, or it cannot be edited). */
  private lockState: 'pending' | 'held' | 'refused' = 'held';
  /** The answer of the lock being taken: true when it is held. */
  private locking: Promise<boolean> = Promise.resolve(true);
  /** A cancelled editor's lock being released: the claim it was on (null when none), and the
   *  release, which a re-opened editor waits for before taking the lock again. */
  private releasingId: number | null = null;
  private releasing: Promise<unknown> = Promise.resolve();
  /** The form's fields typed into since the edit button was pressed: those keep what was typed
   *  when the claim's values arrive with its lock. */
  private readonly typed = new Set<ReturnType<typeof signal<string>>>();
  protected readonly error = signal('');
  /** Each claim row's error from its last refused status change, by claim id. */
  protected readonly rowErrors = signal<Record<number, string>>({});
  /** Each claim row's typed line (label, quantity, unit amount), by claim id. */
  protected readonly lineFields = signal<Record<number, { label: string; qty: string; unit: string }>>({});

  /** Each claim row's typed review assignee, by claim id. */
  protected readonly reviewUsers = signal<Record<number, string>>({});
  /** Each claim row's typed comment, by claim id. */
  protected readonly commentTexts = signal<Record<number, string>>({});
  /** Each claim row's typed reason for rejecting it, by claim id. */
  protected readonly rejectReasons = signal<Record<number, string>>({});
  /** Each claim row's chosen reason for voiding it, from the sheet's list, by claim id. */
  protected readonly voidChoices = signal<Record<number, string>>({});
  /** The sheet's list of void reasons: while it is not empty, a void needs one of them. */
  protected readonly voidReasons = computed(() =>
    (this.sheets.current()?.voidReasons ?? []).map((v) => v.reason),
  );
  /** Each claim row's typed date to settle it as of (blank: now), by claim id. */
  protected readonly settleDates = signal<Record<number, string>>({});
  /** Each claim row's typed new due-by, by claim id. */
  protected readonly dueByDates = signal<Record<number, string>>({});
  /** Each claim row's typed date to defer it until, by claim id. */
  protected readonly deferDates = signal<Record<number, string>>({});
  /** Each claim's timeline as last shown: its audit lines, newest first. */
  protected readonly timelines = signal<Record<number, string[]>>({});
  private readonly timelineSeq: Record<number, number> = {};
  /** Each claim row's typed new date to re-date it to, by claim id. */
  protected readonly redates = signal<Record<number, string>>({});
  /** Each claim row's typed amount to split off it, by claim id. */
  protected readonly splitAmounts = signal<Record<number, string>>({});
  /** Each claim row's typed amount to part-settle, by claim id. */
  protected readonly partAmounts = signal<Record<number, string>>({});
  /** The proof kind chosen on each claim's row ('' or absent: none, a receipt). */
  protected readonly proofKinds = signal<Record<number, string>>({});
  /** Each claim row's typed new amount, saved in the row itself, by claim id. */
  protected readonly inlineAmounts = signal<Record<number, string>>({});
  /** Each claim row's chosen person to move it to, by claim id. */
  protected readonly reassignTo = signal<Record<number, number>>({});
  /** Each claim row's chosen person to share it with, by claim id. */
  protected readonly shareWith = signal<Record<number, number>>({});
  /** Each claim row's typed share percent, by claim id. */
  protected readonly sharePcts = signal<Record<number, string>>({});
  /** Everyone on the sheet (a claim's own person is refused by the store). */
  protected readonly everyone = computed(() => this.sheets.current()?.people ?? []);
  /** The other people on the sheet a claim of this person can be moved to. */
  protected readonly others = computed(() =>
    (this.sheets.current()?.people ?? []).filter((p) => p.id !== this.person().id),
  );
  protected readonly actions: { action: ClaimAction; label: string }[] = [
    { action: 'open', label: 'Open' },
    { action: 'settle', label: 'Settle' },
    { action: 'approve', label: 'Approve' },
    { action: 'reject', label: 'Reject' },
    { action: 'void', label: 'Void' },
    { action: 'delete', label: 'Delete' },
    { action: 'restore', label: 'Restore' },
    { action: 'review', label: 'Review' },
  ];
  protected readonly formLabel = computed(
    () => (this.editingId() === null ? 'Add claim for ' : 'Edit claim of ') + this.person().name,
  );

  constructor() {
    // The editor follows the store's lock: a claim this user's editor locks (say, before the sheet
    // was re-loaded) has its editor open here, and an editor whose lock is gone (today changed) closes.
    effect(() => {
      const user = this.session.user();
      const claims = this.person().claims;
      const id = this.editingId();
      untracked(() => {
        if (id !== null) {
          const open = claims.find((c) => c.id === id);
          if (this.lockState === 'held' && (!open || open.lockedBy !== user)) this.reset();
          return;
        }
        const locked = user === '' ? undefined : claims.find((c) => c.lockedBy === user && c.id !== this.releasingId);
        if (locked) {
          this.lockState = 'held';
          this.locking = Promise.resolve(true);
          this.typed.clear();
          this.fillEditor(locked);
        }
      });
    });
  }

  protected readonly templates = computed(() => this.sheets.current()?.templates ?? []);
  protected readonly template = signal('');

  protected onTemplate(e: Event): void {
    this.template.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected async addFromTemplate(): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      const name = this.template();
      if (!name) {
        this.error.set('Choose a template.');
        return;
      }
      try {
        await this.sheets.addClaimFromTemplate(this.person().id, name);
      } catch (err) {
        const reason =
          err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
            ? err.error
            : '';
        this.error.set(reason || 'The claim could not be added from the template.');
      }
    } finally {
      this.busy = false;
    }
  }

  protected fid(field: string): string {
    return `claim-form-${field}-${this.person().id}`;
  }

  protected onField(field: ReturnType<typeof signal<string>>, e: Event): void {
    field.set((e.target as HTMLInputElement).value);
    this.typed.add(field);
    this.error.set('');
  }

  protected onSelect(c: ClaimDto, e: Event): void {
    this.sheets.selectClaim(c.id, (e.target as HTMLInputElement).checked);
  }

  protected onRejectReason(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.rejectReasons.update((reasons) => ({ ...reasons, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected onSettleDate(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.settleDates.update((dates) => ({ ...dates, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected onVoidReason(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLSelectElement).value;
    this.voidChoices.update((choices) => ({ ...choices, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  private setRowError(id: number, message: string): void {
    this.rowErrors.update((errors) => {
      const next = { ...errors };
      if (message) next[id] = message;
      else delete next[id];
      return next;
    });
  }

  protected async act(c: ClaimDto, action: ClaimAction): Promise<void> {
    this.setRowError(c.id, '');
    try {
      const reason =
        action === 'reject'
          ? (this.rejectReasons()[c.id] ?? '').trim()
          : action === 'void'
            ? (this.voidChoices()[c.id] ?? '')
            : '';
      if (action === 'void' && this.voidReasons().length && !reason) {
        this.setRowError(c.id, 'Choose the reason the claim is voided.');
        return;
      }
      const date = action === 'settle' ? (this.settleDates()[c.id] ?? '').trim() : '';
      await this.sheets.claimAction(c.id, action, reason, date);
      if (action === 'settle') {
        this.settleDates.update((dates) => {
          const next = { ...dates };
          delete next[c.id];
          return next;
        });
      }
      if (action === 'void') {
        this.voidChoices.update((choices) => {
          const next = { ...choices };
          delete next[c.id];
          return next;
        });
      }
      if (action === 'reject') {
        this.rejectReasons.update((reasons) => {
          const next = { ...reasons };
          delete next[c.id];
          return next;
        });
      }
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim\'s status could not be changed.');
    }
  }

  protected onInlineAmount(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.inlineAmounts.update((amounts) => ({ ...amounts, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  /** Save a draft's new amount in its row: the claim form's edit with the claim's other values kept,
   *  under the same rules (the store refuses a claim that cannot be edited, is locked by another
   *  user's editor, lies in a closed period, or a viewer's change). */
  protected async saveInline(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const amount = (this.inlineAmounts()[c.id] ?? '').trim();
    if (!AMOUNT.test(amount)) {
      this.setRowError(c.id, 'The amount must be a number with up to two decimals.');
      return;
    }
    if (c.status !== 'DRAFT') {
      this.setRowError(c.id, 'Only a draft claim can be edited; void it and add a new one.');
      return;
    }
    try {
      await this.sheets.editClaim(c.id, { amount, date: c.date, note: c.note, corrects: c.corrects, ref: c.ref, tags: c.tags });
      this.inlineAmounts.update((amounts) => {
        const next = { ...amounts };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be saved.');
    }
  }

  protected onShareWith(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLSelectElement).value;
    this.shareWith.update((chosen) => {
      const next = { ...chosen };
      if (value) next[c.id] = Number(value);
      else delete next[c.id];
      return next;
    });
    this.setRowError(c.id, '');
  }

  protected onSharePct(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.sharePcts.update((pcts) => ({ ...pcts, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async share(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const to = this.shareWith()[c.id];
    if (to === undefined) {
      this.setRowError(c.id, 'Choose the person to share the claim with.');
      return;
    }
    const pct = (this.sharePcts()[c.id] ?? '').trim();
    if (!AMOUNT.test(pct) || pct.startsWith('-')) {
      this.setRowError(c.id, 'The share must be a number with up to two decimals.');
      return;
    }
    try {
      await this.sheets.shareClaim(c.id, to, pct);
      this.shareWith.update((chosen) => {
        const next = { ...chosen };
        delete next[c.id];
        return next;
      });
      this.sharePcts.update((pcts) => {
        const next = { ...pcts };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be shared.');
    }
  }

  protected onReassignTo(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLSelectElement).value;
    this.reassignTo.update((chosen) => {
      const next = { ...chosen };
      if (value) next[c.id] = Number(value);
      else delete next[c.id];
      return next;
    });
    this.setRowError(c.id, '');
  }

  protected async reassign(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const to = this.reassignTo()[c.id];
    if (to === undefined) {
      this.setRowError(c.id, 'Choose the person the claim moves to.');
      return;
    }
    try {
      await this.sheets.reassignClaim(c.id, to);
      this.reassignTo.update((chosen) => {
        const next = { ...chosen };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be moved.');
    }
  }

  protected onDueByDate(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.dueByDates.update((dates) => ({ ...dates, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async setDueBy(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const dueBy = (this.dueByDates()[c.id] ?? '').trim();
    if (!dueBy) {
      this.setRowError(c.id, "Give the claim's new due-by.");
      return;
    }
    try {
      await this.sheets.setClaimDueBy(c.id, dueBy);
      this.dueByDates.update((dates) => {
        const next = { ...dates };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || "The claim's due-by could not be set.");
    }
  }

  protected onDeferDate(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.deferDates.update((dates) => ({ ...dates, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async defer(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const until = (this.deferDates()[c.id] ?? '').trim();
    if (!until) {
      this.setRowError(c.id, 'Give the date the claim is deferred until.');
      return;
    }
    try {
      await this.sheets.deferClaim(c.id, until);
      this.deferDates.update((dates) => {
        const next = { ...dates };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be deferred.');
    }
  }

  protected async remind(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    try {
      await this.sheets.remindClaim(c.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be reminded.');
    }
  }

  protected async toggleHold(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    try {
      await this.sheets.holdClaim(c.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be held or released.');
    }
  }

  protected async waive(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    try {
      await this.sheets.waiveClaim(c.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The late charge could not be waived.');
    }
  }

  /** Show the claim's timeline afresh: the old lines go at once, the new ones once read. */
  protected async timeline(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const mine = (this.timelineSeq[c.id] = (this.timelineSeq[c.id] ?? 0) + 1);
    this.timelines.update((all) => ({ ...all, [c.id]: [] }));
    try {
      const lines = await this.sheets.claimTimeline(c.id);
      if (mine === this.timelineSeq[c.id]) this.timelines.update((all) => ({ ...all, [c.id]: lines }));
    } catch {
      if (mine === this.timelineSeq[c.id]) this.setRowError(c.id, 'The timeline could not be read.');
    }
  }

  protected onRedate(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.redates.update((dates) => ({ ...dates, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async redate(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const date = (this.redates()[c.id] ?? '').trim();
    if (!date) {
      this.setRowError(c.id, 'Give the new date of the claim.');
      return;
    }
    try {
      await this.sheets.redateClaim(c.id, date);
      this.redates.update((dates) => {
        const next = { ...dates };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be re-dated.');
    }
  }

  protected onSplitAmount(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.splitAmounts.update((amounts) => ({ ...amounts, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async split(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const amount = (this.splitAmounts()[c.id] ?? '').trim();
    if (!AMOUNT.test(amount) || amount.startsWith('-')) {
      this.setRowError(c.id, 'The amount to split off must be a number with up to two decimals.');
      return;
    }
    try {
      await this.sheets.splitClaim(c.id, amount);
      this.splitAmounts.update((amounts) => {
        const next = { ...amounts };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be split.');
    }
  }

  protected onPartAmount(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.partAmounts.update((amounts) => ({ ...amounts, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async settlePart(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const amount = (this.partAmounts()[c.id] ?? '').trim();
    if (!AMOUNT.test(amount) || amount.startsWith('-')) {
      this.setRowError(c.id, 'The amount to part-settle must be a number with up to two decimals.');
      return;
    }
    try {
      await this.sheets.settlePartClaim(c.id, amount);
      this.partAmounts.update((amounts) => {
        const next = { ...amounts };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be part-settled.');
    }
  }

  protected onLineField(c: ClaimDto, key: 'label' | 'qty' | 'unit', e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.lineFields.update((fields) => ({
      ...fields,
      [c.id]: { ...(fields[c.id] ?? { label: '', qty: '', unit: '' }), [key]: value },
    }));
    this.setRowError(c.id, '');
  }

  /** Add a line to a draft claim (the store checks it and refuses a claim that cannot be edited). */
  protected async addLine(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const f = this.lineFields()[c.id] ?? { label: '', qty: '', unit: '' };
    const line = { label: f.label.trim(), qty: f.qty.trim(), unit: f.unit.trim() };
    if (!line.label) {
      this.setRowError(c.id, 'Give the line a label.');
      return;
    }
    if (!/^\d+$/.test(line.qty) || Number(line.qty) < 1) {
      this.setRowError(c.id, 'The quantity must be a whole number, at least 1.');
      return;
    }
    if (!/^\d+(\.\d{1,2})?$/.test(line.unit)) {
      this.setRowError(c.id, 'The unit amount must be a number with up to two decimals.');
      return;
    }
    try {
      await this.sheets.addClaimLine(c.id, line);
      this.lineFields.update((fields) => {
        const next = { ...fields };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The line could not be added.');
    }
  }

  protected onReviewUser(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.reviewUsers.update((users) => ({ ...users, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async assignReview(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const user = (this.reviewUsers()[c.id] ?? '').trim();
    if (!user) {
      this.setRowError(c.id, 'Give the user the review is assigned to.');
      return;
    }
    try {
      await this.sheets.assignReview(c.id, user);
      this.reviewUsers.update((users) => {
        const next = { ...users };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The review could not be assigned.');
    }
  }

  protected onCommentText(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLInputElement).value;
    this.commentTexts.update((texts) => ({ ...texts, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async addComment(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    const text = (this.commentTexts()[c.id] ?? '').trim();
    if (!text) {
      this.setRowError(c.id, 'A comment cannot be empty.');
      return;
    }
    try {
      await this.sheets.addComment(c.id, text);
      this.commentTexts.update((texts) => {
        const next = { ...texts };
        delete next[c.id];
        return next;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The comment could not be added.');
    }
  }

  protected onProofKind(c: ClaimDto, e: Event): void {
    const value = (e.target as HTMLSelectElement).value;
    this.proofKinds.update((kinds) => ({ ...kinds, [c.id]: value }));
    this.setRowError(c.id, '');
  }

  protected async addProof(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    try {
      await this.sheets.addProof(c.id, this.proofKinds()[c.id] ?? '');
      this.proofKinds.update((kinds) => {
        const { [c.id]: _, ...rest } = kinds;
        return rest;
      });
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The proof could not be added.');
    }
  }

  protected async resettle(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    try {
      await this.sheets.resettleClaim(c.id);
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim could not be re-settled.');
    }
  }

  /** Open the claim's editor: it opens at once on the claim, and the claim is locked for the
   *  signed-in user; its values fill the form once the lock is held. A claim that cannot be edited,
   *  or that another user's editor locks, is refused with the row's error (the editor, already open,
   *  then refuses to save and is closed with its cancel button). */
  protected openEditor(c: ClaimDto): void {
    this.setRowError(c.id, '');
    if (c.status !== 'DRAFT') {
      // only a draft can be edited: to change an open claim, void it and add a new one
      this.setRowError(c.id, 'Only a draft claim can be edited; void it and add a new one.');
      return;
    }
    const previous = this.editingId();
    if (previous !== null && previous !== c.id && this.lockState === 'held') {
      // the editor moves to this claim: the one it leaves is no longer locked
      this.sheets.unlockClaim(previous).catch(() => undefined);
    }
    if (previous === c.id && this.lockState === 'held') return;
    this.editingId.set(c.id);
    this.lockState = 'pending';
    this.typed.clear();
    this.error.set('');
    this.locking = this.takeLock(c);
  }

  private async takeLock(c: ClaimDto): Promise<boolean> {
    let held = false;
    let reason = '';
    await this.releasing; // a cancel of this editor still releasing its lock goes first
    try {
      await this.sheets.lockClaim(c.id);
      held = true;
    } catch (err) {
      reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
    }
    if (this.editingId() !== c.id || this.lockState !== 'pending') return held;
    if (held) {
      this.lockState = 'held';
      const fresh = this.person().claims.find((x) => x.id === c.id) ?? c;
      const fields: [ReturnType<typeof signal<string>>, string][] = [
        [this.amount, fresh.amount],
        [this.date, fresh.date],
        [this.note, fresh.note],
        [this.corrects, fresh.corrects],
        [this.ref, fresh.ref],
        [this.tags, fresh.tags],
      ];
      for (const [field, value] of fields) if (!this.typed.has(field)) field.set(value);
    } else {
      this.lockState = 'refused';
      this.setRowError(c.id, reason || 'The claim\'s editor could not be opened.');
    }
    return held;
  }

  private fillEditor(c: ClaimDto): void {
    this.editingId.set(c.id);
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects);
    this.ref.set(c.ref);
    this.tags.set(c.tags);
    this.error.set('');
  }

  /** Cancel the claim's editor: release this user's lock on the claim, then close the editor. */
  protected async cancelEditor(c: ClaimDto): Promise<void> {
    this.setRowError(c.id, '');
    if (this.editingId() === c.id && this.lockState !== 'held') {
      // the lock was never held (refused, or still being taken): wait for it, release it if taken
      const state = this.lockState;
      const locking = this.locking;
      this.reset();
      if (state === 'pending') {
        await this.release(c.id, locking.then((held) => (held ? this.sheets.unlockClaim(c.id) : undefined)))
          .catch(() => undefined);
      }
      return;
    }
    // the editor closes at once; the store's lock is not taken as an editor to re-open meanwhile
    if (this.editingId() === c.id) this.reset();
    try {
      await this.release(c.id, this.sheets.unlockClaim(c.id));
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.setRowError(c.id, reason || 'The claim\'s editor could not be cancelled.');
    }
  }

  /** Track the release of claim {@code id}'s lock until it settles. */
  private async release(id: number, release: Promise<unknown>): Promise<void> {
    const settled = release.catch(() => undefined);
    this.releasingId = id;
    this.releasing = settled;
    try {
      await release;
    } finally {
      if (this.releasing === settled) this.releasingId = null;
    }
  }

  protected reset(): void {
    this.lockState = 'held';
    this.locking = Promise.resolve(true);
    this.typed.clear();
    this.editingId.set(null);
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
    if (this.busy) return;
    this.busy = true;
    try {
      await this.save();
    } finally {
      this.busy = false;
    }
  }

  private async save(): Promise<void> {
    this.error.set('');
    const editing = this.editingId();
    // an editor whose lock is still being taken saves once it is held (its values are then filled)
    if (editing !== null && !(await this.locking)) {
      // the editor's claim was refused at its edit button: nothing is saved, shown on the claim's
      // row and on the form (a submit of the form must always show its outcome)
      const reason = this.rowErrors()[editing] || 'The claim\'s editor could not be opened.';
      this.setRowError(editing, reason);
      this.error.set(reason);
      return;
    }
    const claim = {
      amount: this.amount().trim(),
      date: this.date().trim(),
      note: this.note().trim(),
      corrects: this.corrects().trim(),
      ref: this.ref().trim(),
      tags: this.tags().trim(),
    };
    if (!AMOUNT.test(claim.amount)) {
      this.error.set('The amount must be a number with up to two decimals.');
      return;
    }
    if (claim.corrects !== '' && !CORRECTS.test(claim.corrects)) {
      this.error.set('The claim corrected must be given by its number.');
      return;
    }
    if (claim.date !== '' && !DATE.test(claim.date)) {
      this.error.set('The date must be a real date (yyyy-mm-dd).');
      return;
    }
    const id = this.editingId();
    if (id !== null) this.setRowError(id, '');
    const edited = id === null ? undefined : this.person().claims.find((x) => x.id === id);
    if (id !== null && edited && edited.lines.length > 0 && Number(claim.amount) !== Number(edited.amount)) {
      // a claim with lines takes its amount from them: no typed amount can ever be saved, so the
      // editor closes (its lock released) and the refusal shows on the claim's row; nothing is saved
      this.reset();
      this.setRowError(id, "The claim's amount is the sum of its lines; it cannot be typed.");
      this.release(id, this.sheets.unlockClaim(id)).catch(() => undefined);
      return;
    }
    try {
      if (id === null) {
        await this.sheets.addClaim(this.person().id, claim);
      } else {
        await this.sheets.editClaim(id, claim);
      }
      this.reset();
    } catch (err) {
      const reason =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string'
          ? err.error
          : '';
      this.error.set(
        reason || (id === null ? 'The claim could not be added.' : 'The claim could not be saved.'),
      );
    }
  }
}
