import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, output, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { AMOUNT_PATTERN, Claim, ClaimAction, ClaimsService, claimDueCents, formatCents, tagsText, isDeferred, isOverdue, isReviewLate, isPendingLate, toCents } from '../../core/claims.service';
import { Rate } from '../../core/rates.service';
import { Person, gradeOn } from '../../core/people.service';
import { PeriodsService, periodOf } from '../../core/periods.service';
import { SettingsService } from '../../core/settings.service';
import { TemplatesService } from '../../core/templates.service';

// One person's claims: a form to add a claim (or edit one, chosen with its edit button) and the
// claims listed newest first.
@Component({
  selector: 'app-person-claims',
  template: `
    <form (submit)="submit($event)" [attr.aria-label]="'Claim for ' + person().name" class="claim-form">
      <label [for]="fid('amount')">Amount</label>
      <input
        [id]="fid('amount')"
        data-testid="claim-form-amount"
        inputmode="decimal"
        [value]="amount()"
        (input)="amount.set(value($event)); typed()"
      />
      <label [for]="fid('date')">Date</label>
      <input
        [id]="fid('date')"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="date.set(value($event)); typed()"
      />
      <label [for]="fid('note')">Note</label>
      <input
        [id]="fid('note')"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set(value($event)); typed()"
      />
      <label [for]="fid('corrects')">Corrects claim no.</label>
      <input
        [id]="fid('corrects')"
        data-testid="claim-form-corrects"
        inputmode="numeric"
        [value]="corrects()"
        (input)="corrects.set(value($event)); typed()"
      />
      <label [for]="fid('ref')">Reference</label>
      <input
        [id]="fid('ref')"
        data-testid="claim-form-ref"
        [value]="ref()"
        (input)="ref.set(value($event)); typed()"
      />
      <label [for]="fid('tags')">Tags (comma separated)</label>
      <input
        [id]="fid('tags')"
        data-testid="claim-form-tags"
        [value]="tags()"
        (input)="tags.set(value($event)); typed()"
      />
      <button type="submit" data-testid="claim-form-submit">
        {{ editingId() ? 'Save claim' : 'Add claim' }}
      </button>
    </form>
    <div class="claim-template">
      <label [for]="fid('template')">Template</label>
      <select
        [id]="fid('template')"
        data-testid="claim-template-select"
        [value]="template()"
        (change)="template.set(value($event)); error.set(null)"
      >
        <option value="">Choose a template</option>
        @for (t of templates.templates(); track t.name) {
          <option [value]="t.name" [selected]="t.name === template()">{{ t.name }}</option>
        }
      </select>
      <button type="button" data-testid="claim-template-add" (click)="addFromTemplate()">Add from template</button>
    </div>
    @if (error(); as err) {
      <p role="alert" data-testid="claim-form-error">{{ err }}</p>
    }
    <ul class="claims" [attr.aria-label]="'Claims of ' + person().name">
      @for (c of claims(); track c.id) {
        <li [attr.data-testid]="'claim-row-' + c.id">
          <input
            type="checkbox"
            data-testid="claim-select"
            [attr.aria-label]="'Select claim of ' + c.amount + ' on ' + c.date"
            [checked]="selected().has(c.id)"
            (change)="toggled.emit({ id: c.id, checked: checkedOf($event) })"
          />
          <span class="claim-number">no. <span data-testid="claim-number">{{ c.number }}</span></span>
          <span data-testid="claim-amount">{{ c.amount }}</span>
          <span data-testid="claim-date">{{ c.date }}</span>
          <span>due <span data-testid="claim-due">{{ due(c) }}</span></span>
          <span class="claim-policy">policy <span data-testid="claim-policy">{{ policyOn()(c.date) }}</span></span>
          <span class="claim-due-by">due by <span data-testid="claim-due-by">{{ c.dueBy }}</span></span>
          <span class="claim-overdue">overdue <span data-testid="claim-overdue">{{ overdue(c) ? 'yes' : 'no' }}</span></span>
          <span class="claim-review-late">review late <span data-testid="claim-review-late">{{ reviewLate(c) ? 'yes' : 'no' }}</span></span>
          <span class="claim-pending-late">pending late <span data-testid="claim-pending-late">{{ pendingLate(c) ? 'yes' : 'no' }}</span></span>
          <span class="claim-late-entry">late entry <span data-testid="claim-late-entry">{{ c.lateEntry ? 'yes' : 'no' }}</span></span>
          <span class="claim-period">period <span data-testid="claim-period">{{ periodName(c) }}</span></span>
          <span class="claim-corrects">corrects <span data-testid="claim-corrects">{{ c.corrects }}</span></span>
          <span class="claim-ref">ref <span data-testid="claim-ref">{{ c.ref ?? '' }}</span></span>
          <span class="claim-tags">tags <span data-testid="claim-tags">{{ c.tags ?? '' }}</span></span>
          <span class="claim-shares">shared with <span data-testid="claim-shares">{{ sharesShown(c) }}</span></span>
          <span data-testid="claim-note">{{ c.note }}</span>
          <span class="claim-status">status <span data-testid="claim-status">{{ c.status }}</span></span>
          <span class="claim-batch">batch <span data-testid="claim-batch">{{ c.batch ?? '' }}</span></span>
          <span class="claim-stated">stated <span data-testid="claim-stated">{{ c.stated ? 'yes' : 'no' }}</span></span>
          <span class="claim-deferred">deferred <span data-testid="claim-deferred">{{ deferred(c) ? 'yes' : 'no' }}</span></span>
          <span class="claim-deferred-until">until <span data-testid="claim-deferred-until">{{ c.deferredUntil }}</span></span>
          <span class="claim-waived">waived <span data-testid="claim-waived">{{ c.waived ? 'yes' : 'no' }}</span></span>
          <span class="claim-review-assigned">review by <span data-testid="claim-review-assigned">{{ c.reviewAssigned ?? '' }}</span></span>
          <span class="claim-held">held <span data-testid="claim-held">{{ c.held ? 'yes' : 'no' }}</span></span>
          <span class="claim-reminded">reminded <span data-testid="claim-reminded">{{ c.remindedOn ?? '' }}</span></span>
          <span class="claim-proofs">proofs <span data-testid="claim-proofs">{{ c.proofs ?? 0 }}</span></span>
          <span class="claim-proofs-receipt">receipts <span data-testid="claim-proofs-receipt">{{ c.proofsReceipt ?? 0 }}</span></span>
          <span class="claim-proofs-photo">photos <span data-testid="claim-proofs-photo">{{ c.proofsPhoto ?? 0 }}</span></span>
          <span class="claim-split-from">split from <span data-testid="claim-split-from">{{ c.splitFrom ?? '' }}</span></span>
          <span class="claim-opened-by">opened by <span data-testid="claim-opened-by">{{ c.openedBy }}</span></span>
          <ol class="claim-log" [attr.aria-label]="'Status log of claim of ' + c.amount + ' on ' + c.date">
            @for (line of c.log; track $index) {
              <li data-testid="claim-log-line">{{ line }}</li>
            }
          </ol>
          <ol class="claim-comments" [attr.aria-label]="'Comments on claim of ' + c.amount + ' on ' + c.date">
            @for (line of c.comments ?? []; track $index) {
              <li data-testid="claim-comments-line">{{ line }}</li>
            }
          </ol>
          <ol class="claim-lines" [attr.aria-label]="'Lines of claim of ' + c.amount + ' on ' + c.date">
            @for (line of c.lines ?? []; track $index) {
              <li data-testid="claim-lines-line">{{ line }}</li>
            }
          </ol>
          <label class="claim-line-label">
            Line
            <input
              data-testid="claim-line-label"
              [value]="lineFields()[c.id]?.label ?? ''"
              (input)="setLineField(c.id, 'label', value($event))"
            />
          </label>
          <label class="claim-line-qty">
            Qty
            <input
              data-testid="claim-line-qty"
              inputmode="numeric"
              [value]="lineFields()[c.id]?.qty ?? ''"
              (input)="setLineField(c.id, 'qty', value($event))"
            />
          </label>
          <label class="claim-line-unit">
            Unit
            <input
              data-testid="claim-line-unit"
              inputmode="decimal"
              [value]="lineFields()[c.id]?.unit ?? ''"
              (input)="setLineField(c.id, 'unit', value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-line-add"
            [attr.aria-label]="'Add a line to claim of ' + c.amount + ' on ' + c.date"
            [disabled]="busyId() === c.id"
            (click)="addLine(c)"
          >
            Add line
          </button>
          <label class="claim-comment-text">
            Comment
            <input
              data-testid="claim-comment-text"
              [value]="commentTexts()[c.id] ?? ''"
              (input)="setCommentText(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-comment-add"
            [attr.aria-label]="'Add a comment to claim of ' + c.amount + ' on ' + c.date"
            [disabled]="busyId() === c.id"
            (click)="addComment(c)"
          >
            Add comment
          </button>
          <label class="claim-settle-date">
            Settle as of
            <input
              type="date"
              data-testid="claim-settle-date"
              [value]="settleDates()[c.id] ?? ''"
              (input)="setSettleDate(c.id, value($event))"
            />
          </label>
          @for (a of actions; track a.action) {
            <button
              type="button"
              [attr.data-testid]="'claim-' + a.action"
              [attr.aria-label]="a.label + ' claim of ' + c.amount + ' on ' + c.date"
              [disabled]="busyId() === c.id"
              (click)="act(c, a.action)"
            >
              {{ a.label }}
            </button>
          }
          <select
            data-testid="claim-proof-kind"
            [attr.aria-label]="'Kind of the proof to add to claim of ' + c.amount + ' on ' + c.date"
            [value]="proofKinds()[c.id] ?? ''"
            (change)="setProofKind(c.id, value($event))"
          >
            <option value="">(receipt)</option>
            <option value="receipt">receipt</option>
            <option value="photo">photo</option>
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
            [attr.aria-label]="'Show the timeline of claim of ' + c.amount + ' on ' + c.date"
            (click)="showTimeline(c)"
          >
            Timeline
          </button>
          @if (timelines()[c.id]; as lines) {
            <ol class="claim-timeline" [attr.aria-label]="'Timeline of claim of ' + c.amount + ' on ' + c.date">
              @for (line of lines; track $index) {
                <li data-testid="claim-timeline-line">{{ line }}</li>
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
          <label class="claim-review-user">
            Assign review to
            <input
              type="text"
              data-testid="claim-review-user"
              [value]="reviewUsers()[c.id] ?? ''"
              (input)="setReviewUser(c.id, value($event))"
            />
          </label>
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
            [attr.aria-pressed]="!!c.held"
            [disabled]="busyId() === c.id"
            (click)="hold(c)"
          >
            {{ c.held ? 'Release' : 'Hold' }}
          </button>
          <label class="claim-defer-date">
            Defer until
            <input
              type="date"
              data-testid="claim-defer-date"
              [value]="deferDates()[c.id] ?? ''"
              (input)="setDeferDate(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-defer"
            [attr.aria-label]="'Defer claim of ' + c.amount + ' on ' + c.date"
            [disabled]="busyId() === c.id"
            (click)="defer(c)"
          >
            Defer
          </button>
          <label class="claim-date-new">
            Re-date to
            <input
              type="date"
              data-testid="claim-date-new"
              [value]="redateDates()[c.id] ?? ''"
              (input)="setRedateDate(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-redate"
            [attr.aria-label]="'Re-date claim of ' + c.amount + ' on ' + c.date"
            [disabled]="busyId() === c.id"
            (click)="redate(c)"
          >
            Re-date
          </button>
          <label class="claim-due-by-new">
            Due by
            <input
              type="date"
              data-testid="claim-due-by-new"
              [value]="dueByDates()[c.id] ?? ''"
              (input)="setDueByDate(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-set-due-by"
            [attr.aria-label]="'Set due-by of claim of ' + c.amount + ' on ' + c.date"
            [disabled]="busyId() === c.id"
            (click)="setDueBy(c)"
          >
            Set due-by
          </button>
          <button
            type="button"
            data-testid="claim-resettle"
            [attr.aria-label]="'Re-settle claim of ' + c.amount + ' on ' + c.date"
            [disabled]="busyId() === c.id"
            (click)="resettle(c)"
          >
            Re-settle
          </button>
          <label class="claim-split-amount">
            Split off
            <input
              data-testid="claim-split-amount"
              inputmode="decimal"
              [value]="splitAmounts()[c.id] ?? ''"
              (input)="setSplitAmount(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-split"
            [attr.aria-label]="'Split claim of ' + c.amount + ' on ' + c.date"
            [disabled]="busyId() === c.id"
            (click)="split(c)"
          >
            Split
          </button>
          <label class="claim-settle-part-amount">
            Settle part
            <input
              data-testid="claim-settle-part-amount"
              inputmode="decimal"
              [value]="settlePartAmounts()[c.id] ?? ''"
              (input)="setSettlePartAmount(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-settle-part"
            [attr.aria-label]="'Part-settle claim of ' + c.amount + ' on ' + c.date"
            [disabled]="busyId() === c.id"
            (click)="settlePart(c)"
          >
            Settle part
          </button>
          <label class="claim-reject-reason">
            Reject reason
            <input
              data-testid="claim-reject-reason"
              [value]="reasons()[c.id] ?? ''"
              (input)="setReason(c.id, value($event))"
            />
          </label>
          <label class="claim-void-reason">
            Void reason
            <select
              data-testid="claim-void-reason"
              [value]="voidChoices()[c.id] ?? ''"
              (change)="setVoidChoice(c.id, value($event))"
            >
              <option value="">No reason</option>
              @for (r of voidReasons(); track r) {
                <option [value]="r" [selected]="voidChoices()[c.id] === r">{{ r }}</option>
              }
            </select>
          </label>
          <label class="claim-reassign-to">
            Move to
            <select
              data-testid="claim-reassign-to"
              [value]="reassignTo()[c.id] ?? ''"
              (change)="setReassignTo(c.id, value($event))"
            >
              <option value="">Choose a person</option>
              @for (o of others(); track o.id) {
                <option [value]="o.id" [selected]="reassignTo()[c.id] === o.id">{{ o.name }}</option>
              }
            </select>
          </label>
          <label class="claim-share-with">
            Share with
            <select
              data-testid="claim-share-select"
              [value]="shareWith()[c.id] ?? ''"
              (change)="setShareWith(c.id, value($event))"
            >
              <option value="">Choose a person</option>
              @for (o of others(); track o.id) {
                <option [value]="o.id" [selected]="shareWith()[c.id] === o.id">{{ o.name }}</option>
              }
            </select>
          </label>
          <label class="claim-share-pct">
            Share %
            <input
              data-testid="claim-share-pct"
              inputmode="decimal"
              [value]="sharePct()[c.id] ?? ''"
              (input)="setSharePct(c.id, value($event))"
            />
          </label>
          <button
            type="button"
            data-testid="claim-share-add"
            [attr.aria-label]="'Share claim of ' + c.amount + ' on ' + c.date + ' with another person'"
            [disabled]="busyId() === c.id"
            (click)="share(c)"
          >
            Share
          </button>
          <button
            type="button"
            data-testid="claim-reassign"
            [attr.aria-label]="'Move claim of ' + c.amount + ' on ' + c.date + ' to another person'"
            [disabled]="busyId() === c.id"
            (click)="reassign(c)"
          >
            Move
          </button>
          @if (rowError()?.id === c.id) {
            <span role="alert" data-testid="claim-error">{{ rowError()?.message }}</span>
          }
          <label class="claim-inline-amount">
            New amount
            <input
              data-testid="claim-inline-amount"
              inputmode="decimal"
              [value]="inlineAmounts()[c.id] ?? ''"
              (input)="setInlineAmount(c.id, value($event))"
            />
          </label>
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
              (click)="rowError.set(null); edit(c)"
            >
              Edit
            </button>
          }
        </li>
      }
    </ul>
  `,
})
export class PersonClaims {
  private readonly session = inject(Session);
  private readonly sheets = inject(SheetService);
  private readonly service = inject(ClaimsService);
  private readonly periods = inject(PeriodsService);
  private readonly settings = inject(SettingsService);
  /** The policy version in force on a date. */
  protected readonly policyOn = this.settings.policyVersionOn;
  protected readonly templates = inject(TemplatesService);

  readonly person = input.required<Person>();
  /** This person's claims, newest first. */
  readonly claims = input.required<Claim[]>();
  /** For a date, the rates (each with its from-date) of the grade this person holds on it. */
  readonly ratesOn = input<(date: string) => readonly Rate[]>(() => []);
  /** The ids of the claims selected for a bulk action. */
  readonly selected = input<ReadonlySet<string>>(new Set());
  /** A claim's checkbox was ticked or cleared. */
  readonly toggled = output<{ id: string; checked: boolean }>();
  /** Everyone on the sheet, in the order they were added: the people a claim can be moved to. */
  readonly people = input<readonly Person[]>([]);
  /** A claim that was added or changed in the store. */
  readonly saved = output<Claim>();
  /** A claim that was moved to another person in the store (now that person's newest claim). */
  readonly moved = output<Claim>();

  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  /** The claim's external reference; blank for none. */
  protected readonly ref = signal('');
  /** The claim's tags, comma separated; blank for none. */
  protected readonly tags = signal('');
  /** The number of the settled claim a negative amount corrects. */
  protected readonly corrects = signal('');
  /** The template chosen to add a claim from. */
  protected readonly template = signal('');
  protected readonly editingId = signal<string | null>(null);
  protected readonly error = signal<string | null>(null);
  /** The error of the last action taken on a claim's row, shown on that row. */
  protected readonly rowError = signal<{ id: string; message: string } | null>(null);
  protected readonly busyId = signal<string | null>(null);
  /** The timeline shown on each claim's row (newest first), by claim id. */
  protected readonly timelines = signal<Record<string, string[]>>({});
  /** The latest timeline request of each claim: an older answer is not shown. */
  private readonly timelineSeq: Record<string, number> = {};
  /** A submit is waiting for the store: a second one is ignored, so one record is stored. */
  private submitting = false;
  /** The lock the open editor asked the store for, while the store has not answered: resolves true when taken. */
  private locking: Promise<boolean> | null = null;
  /** Whether the form was typed in since the editor opened: the claim's values, once the lock is taken, do not overwrite it. */
  private touched = false;
  /** Whether the editor this user left open (the claim's lock is theirs) was reopened when the claims first showed. */
  private restored = false;
  protected readonly actions: { action: ClaimAction; label: string }[] = [
    { action: 'open', label: 'Open' },
    { action: 'settle', label: 'Settle' },
    { action: 'void', label: 'Void' },
    { action: 'approve', label: 'Approve' },
    { action: 'reject', label: 'Reject' },
    { action: 'delete', label: 'Delete' },
    { action: 'restore', label: 'Restore' },
    { action: 'review', label: 'Review' },
  ];
  /** The person (id) chosen to move each claim to, by claim id. */
  protected readonly reassignTo = signal<Record<string, string>>({});
  /** The people a claim of this person can be moved to. */
  protected readonly others = computed(() => this.people().filter((p) => p.id !== this.person().id));
  /** The date typed to defer each claim until, by claim id. */
  protected readonly deferDates = signal<Record<string, string>>({});
  /** The user typed to assign each claim's review to, by claim id. */
  protected readonly reviewUsers = signal<Record<string, string>>({});
  /** The date typed to settle each claim as of, by claim id ('' or none: as of the sheet's today). */
  protected readonly settleDates = signal<Record<string, string>>({});
  /** The new date typed to re-date each claim to, by claim id. */
  protected readonly redateDates = signal<Record<string, string>>({});
  protected readonly dueByDates = signal<Record<string, string>>({});
  /** The amount typed to part-settle each claim, by claim id. */
  protected readonly settlePartAmounts = signal<Record<string, string>>({});
  /** The amount typed to split off each claim, by claim id. */
  protected readonly splitAmounts = signal<Record<string, string>>({});
  /** The new amount typed in each claim's row, by claim id. */
  protected readonly inlineAmounts = signal<Record<string, string>>({});
  /** The comment typed on each claim's row, by claim id. */
  protected readonly commentTexts = signal<Record<string, string>>({});
  /** The line typed on each claim's row, by claim id. */
  protected readonly lineFields = signal<Record<string, { label: string; qty: string; unit: string }>>({});
  /** The reason typed for rejecting each claim, by claim id. */
  protected readonly reasons = signal<Record<string, string>>({});
  /** The void reason chosen on each claim's row, by claim id ('' or absent: none). */
  protected readonly voidChoices = signal<Record<string, string>>({});
  /** The sheet's void reasons: while any, a claim is voided only with one of them. */
  protected readonly voidReasons = this.settings.voidReasons;
  private readonly idPrefix = computed(() => `claim-${this.person().id}-`);

  constructor() {
    // A sheet re-read while this user's editor held a claim's lock: the editor is open again on that claim.
    effect(() => {
      const list = this.claims();
      const me = this.session.user();
      if (this.restored || list.length === 0 || !me) return;
      this.restored = true;
      const mine = list.find((c) => c.lockedBy === me && c.status === 'DRAFT');
      if (mine) untracked(() => {
        if (this.editingId() === null) this.fill(mine);
      });
    });
    // A change of the sheet's today releases every lock in the store: the open editor closes.
    let today: string | undefined;
    effect(() => {
      const now = this.sheets.current()?.realToday ?? '';
      if (today !== undefined && now !== today) untracked(() => this.reset());
      today = now;
    });
  }

  /**
   * What is due on a claim: the figure fixed when it was settled, otherwise the figure the person's
   * last statement bound it to, otherwise at the rate of this person's grade in force on the
   * claim's date, or n/a when none is in force then.
   */
  /** The name of the period the claim's due-by falls in; '' when none. */
  protected periodName(c: Claim): string {
    return periodOf(this.periods.periods(), c.dueBy || c.date)?.name ?? '';
  }

  protected due(c: Claim): string {
    const cents = claimDueCents(c, this.ratesOn()(c.date), this.settings.floorCentsOn(), {
      today: this.sheets.current()?.today ?? '',
      pct: this.settings.latePctOn(),
      policy: this.settings.policyDate() || (this.sheets.current()?.today ?? ''),
    mode: this.settings.roundingOn(),
      grace: (claim) => this.grace(claim),
    });
    return cents === null ? 'n/a' : formatCents(cents);
  }

  /** REVIEW and its review day plus the sheet's review SLA is before the sheet's today. */
  protected reviewLate(c: Claim): boolean {
    return isReviewLate(c, this.sheets.current()?.today ?? '', this.settings.settings()?.reviewSla ?? '');
  }

  /** PENDING and its pending day plus the sheet's pending SLA is before the sheet's today. */
  protected pendingLate(c: Claim): boolean {
    return isPendingLate(c, this.sheets.current()?.today ?? '', this.settings.settings()?.pendingSla ?? '');
  }

  /** OPEN and due by a date before the sheet's today. */
  protected overdue(c: Claim): boolean {
    return isOverdue(c, this.sheets.current()?.today ?? '', this.grace(c));
  }

  /** The claim's grace days: those of this person's grade in force on its date, in force on that date. */
  private grace(c: Claim): number {
    return this.settings.graceOn()(gradeOn(this.person(), c.date), c.date);
  }

  /**
   * Whether the claim shows as deferred: not bound by a statement and its deferral reaches past the sheet's today, whatever
   * its status (a claim voided while deferred still shows the deferral). Only an OPEN or SETTLED one is left out of totals
   * ({@link isDeferred}); a bound claim's deferral takes effect only once the binding ends.
   */
  protected deferred(c: Claim): boolean {
    const today = this.sheets.current()?.today ?? '';
    return isDeferred(c, today) || (!c.stated && !!c.deferredUntil && !!today && today < c.deferredUntil);
  }

  /** The proof kind chosen for each claim's next proof, by claim id ('' or absent: none chosen, a receipt). */
  protected readonly proofKinds = signal<Record<string, string>>({});

  protected setProofKind(id: string, kind: string): void {
    this.proofKinds.update((r) => ({ ...r, [id]: kind }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  protected setSettleDate(id: string, date: string): void {
    this.settleDates.update((r) => ({ ...r, [id]: date }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  protected setDeferDate(id: string, date: string): void {
    this.deferDates.update((r) => ({ ...r, [id]: date }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Defer an OPEN claim to the typed date; the store refuses any other status, a date not after today or a closed period. */
  protected async defer(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const until = (this.deferDates()[c.id] ?? '').trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(until)) {
      this.rowError.set({ id: c.id, message: 'Pick the date to defer the claim until.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      this.saved.emit(await this.service.defer(sheet.id, c.id, user, until));
      this.deferDates.update((r) => ({ ...r, [c.id]: '' }));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be deferred.' });
    } finally {
      this.busyId.set(null);
    }
  }

  protected setRedateDate(id: string, date: string): void {
    this.redateDates.update((r) => ({ ...r, [id]: date }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /**
   * Re-date an OPEN or PENDING claim to the typed date; the store refuses anyone but a steward, a date after the
   * person's retirement, a claim in a closed period or a new date inside one.
   */
  protected async redate(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const date = (this.redateDates()[c.id] ?? '').trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.rowError.set({ id: c.id, message: 'Pick the new date for the claim.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      this.saved.emit(await this.service.redate(sheet.id, c.id, user, date));
      this.redateDates.update((r) => ({ ...r, [c.id]: '' }));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be re-dated.' });
    } finally {
      this.busyId.set(null);
    }
  }

  protected setDueByDate(id: string, date: string): void {
    this.dueByDates.update((r) => ({ ...r, [id]: date }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /**
   * Set a DRAFT, OPEN or PENDING claim's due-by to the typed date; it then stays as set. The store refuses anyone
   * but a steward, any other status, and a claim or new due-by in a closed period.
   */
  protected async setDueBy(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const dueBy = (this.dueByDates()[c.id] ?? '').trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(dueBy)) {
      this.rowError.set({ id: c.id, message: 'Pick the new due-by for the claim.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      this.saved.emit(await this.service.setDueBy(sheet.id, c.id, user, dueBy));
      this.dueByDates.update((r) => ({ ...r, [c.id]: '' }));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? "The claim's due-by could not be set." });
    } finally {
      this.busyId.set(null);
    }
  }

  /** Show the claim's timeline: the audit lines about it, newest first, read afresh on each press. */
  protected async showTimeline(c: Claim): Promise<void> {
    const seq = (this.timelineSeq[c.id] ?? 0) + 1;
    this.timelineSeq[c.id] = seq;
    this.timelines.update((r) => {
      const { [c.id]: _, ...rest } = r;
      return rest;
    });
    if (this.rowError()?.id === c.id) this.rowError.set(null);
    const sheet = this.sheets.current();
    if (!sheet) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    try {
      const lines = await this.service.timeline(sheet.id, c.id);
      if (this.timelineSeq[c.id] === seq) this.timelines.update((r) => ({ ...r, [c.id]: lines }));
    } catch {
      if (this.timelineSeq[c.id] === seq) {
        this.rowError.set({ id: c.id, message: 'The timeline could not be read.' });
      }
    }
  }

  protected setReviewUser(id: string, user: string): void {
    this.reviewUsers.update((r) => ({ ...r, [id]: user }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** A steward assigns a REVIEW claim to the typed user; the store refuses a blank user, any other status or anyone else. */
  protected async assignReview(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const assignee = (this.reviewUsers()[c.id] ?? '').trim();
    if (!assignee) {
      this.rowError.set({ id: c.id, message: 'Type the user to assign the review to.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      this.saved.emit(await this.service.assignReview(sheet.id, c.id, user, assignee));
      this.reviewUsers.update((r) => ({ ...r, [c.id]: '' }));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be assigned for review.' });
    } finally {
      this.busyId.set(null);
    }
  }

  /** Hold an OPEN or PENDING claim, or release it when held; the store refuses any other status. */
  protected async hold(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      this.saved.emit(await this.service.hold(sheet.id, c.id, user));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be held or released.' });
    } finally {
      this.busyId.set(null);
    }
  }

  /** Waive an OPEN or PENDING claim's late charge; the store refuses anyone but a steward, any other status or a claim already waived. */
  protected async waive(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      this.saved.emit(await this.service.waive(sheet.id, c.id, user));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? "The claim's late charge could not be waived." });
    } finally {
      this.busyId.set(null);
    }
  }

  /** Remind an OPEN or PENDING claim; the store refuses any other status or a second reminder on the sheet's today. */
  protected async remind(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      this.saved.emit(await this.service.remind(sheet.id, c.id, user));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be reminded.' });
    } finally {
      this.busyId.set(null);
    }
  }

  protected setCommentText(id: string, text: string): void {
    this.commentTexts.update((r) => ({ ...r, [id]: text }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Comment the claim with the typed text; an empty comment is refused, as is any change by a viewer, on an archived sheet or as of a date. */
  protected async addComment(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const text = (this.commentTexts()[c.id] ?? '').trim();
    if (!text) {
      this.rowError.set({ id: c.id, message: 'Type a comment first.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      this.saved.emit(await this.service.addComment(sheet.id, c.id, user, text));
      this.commentTexts.update((r) => ({ ...r, [c.id]: '' }));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The comment could not be added.' });
    } finally {
      this.busyId.set(null);
    }
  }

  protected setLineField(id: string, key: 'label' | 'qty' | 'unit', text: string): void {
    this.lineFields.update((r) => ({ ...r, [id]: { ...(r[id] ?? { label: '', qty: '', unit: '' }), [key]: text } }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Add the typed line to a DRAFT claim; the store decides it (a bad line, not a DRAFT, a closed period, a lock). */
  protected async addLine(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const f = this.lineFields()[c.id] ?? { label: '', qty: '', unit: '' };
    const line = { label: f.label.trim(), qty: f.qty.trim(), unit: f.unit.trim() };
    if (!line.label) {
      this.rowError.set({ id: c.id, message: 'Type a label for the line.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      this.saved.emit(await this.service.addLine(sheet.id, c.id, user, line));
      this.lineFields.update((r) => ({ ...r, [c.id]: { label: '', qty: '', unit: '' } }));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The line could not be added.' });
    } finally {
      this.busyId.set(null);
    }
  }

  /** Raise the claim's proofs count by one, of the kind chosen (a receipt when none); the store refuses a SETTLED or VOID claim, or one in a closed period. */
  protected async addProof(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      const kind = this.proofKinds()[c.id] ?? '';
      this.saved.emit(await this.service.addProof(sheet.id, c.id, user, kind || undefined));
      this.proofKinds.update((r) => ({ ...r, [c.id]: '' }));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The proof could not be added.' });
    } finally {
      this.busyId.set(null);
    }
  }

  protected setSplitAmount(id: string, amount: string): void {
    this.splitAmounts.update((r) => ({ ...r, [id]: amount }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Split the typed amount off an OPEN claim into a new OPEN claim; the store refuses anything else. */
  protected async split(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const amount = (this.splitAmounts()[c.id] ?? '').trim();
    if (!/^(\d{1,12}(\.\d{0,2})?|\.\d{1,2})$/.test(amount)) {
      this.rowError.set({ id: c.id, message: 'Type the amount to split off, with at most two decimals.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      const result = await this.service.split(sheet.id, c.id, user, amount);
      this.splitAmounts.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(result.original);
      this.saved.emit(result.created);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be split.' });
    } finally {
      this.busyId.set(null);
    }
  }

  protected setSettlePartAmount(id: string, amount: string): void {
    this.settlePartAmounts.update((r) => ({ ...r, [id]: amount }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Split the typed amount off an OPEN claim and settle the new claim at once; the store refuses the whole otherwise. */
  protected async settlePart(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const amount = (this.settlePartAmounts()[c.id] ?? '').trim();
    if (!/^(\d{1,12}(\.\d{0,2})?|\.\d{1,2})$/.test(amount)) {
      this.rowError.set({ id: c.id, message: 'Type the amount to settle, with at most two decimals.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      const result = await this.service.settlePart(sheet.id, c.id, user, amount);
      this.settlePartAmounts.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(result.original);
      this.saved.emit(result.created);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be part-settled.' });
    } finally {
      this.busyId.set(null);
    }
  }

  protected setInlineAmount(id: string, amount: string): void {
    this.inlineAmounts.update((r) => ({ ...r, [id]: amount }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /**
   * Save a draft's new amount typed in its row, keeping its date, note and correction: the claim form's rules
   * (the amount's form, a claim that cannot be edited, a locked claim, a closed period, the viewer) decide it.
   */
  protected async saveInline(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const amount = (this.inlineAmounts()[c.id] ?? '').trim();
    if (!amount) {
      this.rowError.set({ id: c.id, message: 'Type an amount.' });
      return;
    }
    if (!AMOUNT_PATTERN.test(amount)) {
      this.rowError.set({ id: c.id, message: 'The amount must be a number with at most two decimals.' });
      return;
    }
    if (toCents(amount) < 0 && !c.corrects) {
      this.rowError.set({ id: c.id, message: 'A negative amount is a correction: name the number of the settled claim it corrects in the claim form.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      const claim = await this.service.update(sheet.id, c.id, user, { amount, date: c.date, note: c.note, corrects: c.corrects, ref: c.ref ?? '', tags: tagsText(c) });
      this.inlineAmounts.update((r) => ({ ...r, [c.id]: '' }));
      // The save released this user's lock on the claim: an editor open on it closes.
      if (this.editingId() === c.id) this.reset();
      this.saved.emit(claim);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be saved.' });
    } finally {
      this.busyId.set(null);
    }
  }

  protected setReason(id: string, reason: string): void {
    this.reasons.update((r) => ({ ...r, [id]: reason }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  protected setVoidChoice(id: string, reason: string): void {
    this.voidChoices.update((r) => ({ ...r, [id]: reason }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** The person chosen to share each claim with, by claim id. */
  protected readonly shareWith = signal<Record<string, string>>({});
  /** The share typed for each claim, by claim id. */
  protected readonly sharePct = signal<Record<string, string>>({});

  /** The claim's holders as <name> <share>, comma and space separated, in the order the shares were added. */
  protected sharesShown(c: Claim): string {
    const names = new Map(this.people().map((p) => [p.id, p.name] as const));
    return (c.shares ?? []).map((h) => `${names.get(h.personId) ?? ''} ${h.share}`).join(', ');
  }

  protected setShareWith(id: string, personId: string): void {
    this.shareWith.update((r) => ({ ...r, [id]: personId }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  protected setSharePct(id: string, pct: string): void {
    this.sharePct.update((r) => ({ ...r, [id]: pct }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Share a claim with the chosen person; the store refuses what cannot be shared. */
  protected async share(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const personId = this.shareWith()[c.id] ?? '';
    if (!personId) {
      this.rowError.set({ id: c.id, message: 'Choose the person to share the claim with.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      const claim = await this.service.share(sheet.id, c.id, user, personId, (this.sharePct()[c.id] ?? '').trim());
      this.shareWith.update((r) => ({ ...r, [c.id]: '' }));
      this.sharePct.update((r) => ({ ...r, [c.id]: '' }));
      this.saved.emit(claim);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be shared.' });
    } finally {
      this.busyId.set(null);
    }
  }

  protected setReassignTo(id: string, personId: string): void {
    this.reassignTo.update((r) => ({ ...r, [id]: personId }));
    if (this.rowError()?.id === id) this.rowError.set(null);
  }

  /** Move a claim to the chosen person; the store refuses a move by a non-steward or of a settled or voided claim. */
  protected async reassign(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const personId = this.reassignTo()[c.id] ?? '';
    if (!personId) {
      this.rowError.set({ id: c.id, message: 'Choose the person to move the claim to.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      const claim = await this.service.reassign(sheet.id, c.id, user, personId);
      this.reassignTo.update((r) => ({ ...r, [c.id]: '' }));
      this.moved.emit(claim);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be moved.' });
    } finally {
      this.busyId.set(null);
    }
  }

  protected fid(field: string): string {
    return this.idPrefix() + field;
  }

  protected checkedOf(event: Event): boolean {
    return (event.target as HTMLInputElement).checked;
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  /** The form was typed in: its error goes, and the claim's values no longer fill it. */
  protected typed(): void {
    this.touched = true;
    this.error.set(null);
  }

  /** Close the editor and put the form back to adding (the store's lock is left as it is). */
  protected reset(): void {
    this.editingId.set(null);
    this.locking = null;
    this.touched = false;
    this.amount.set('');
    this.date.set('');
    this.note.set('');
    this.corrects.set('');
    this.ref.set('');
    this.tags.set('');
    this.error.set(null);
  }

  /** The cancel button: close the editor without saving and release the claim's lock for other users. */
  protected cancel(): void {
    const id = this.editingId();
    this.rowError.set(null);
    this.reset();
    if (id) this.release(id);
  }

  /** Release this user's lock on a claim in the store; the row shows it unlocked. */
  private release(id: string): void {
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) return;
    this.service.unlock(sheet.id, id, user).then((claim) => this.saved.emit(claim), () => undefined);
  }

  /** Open the editor on a claim with its values. */
  private fill(c: Claim): void {
    this.editingId.set(c.id);
    this.touched = false;
    this.amount.set(c.amount);
    this.date.set(c.date);
    this.note.set(c.note);
    this.corrects.set(c.corrects);
    this.ref.set(c.ref ?? '');
    this.tags.set(c.tags ?? '');
    this.error.set(null);
  }

  /**
   * The edit button: open the claim's editor, locking the claim for other users. Refused (no editor, no lock) for a claim
   * that cannot be edited, one another user's editor holds, a viewer or an archived sheet.
   */
  protected edit(c: Claim): void {
    if (c.status !== 'DRAFT') {
      // Only a draft can be edited; to change an open claim, void it and add a new one.
      this.rowError.set({ id: c.id, message: `A ${c.status} claim cannot be edited; void it and add a new one.` });
      return;
    }
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    // Refused at once where the screen already knows the store would refuse it; the store decides the rest.
    const known = this.knownRefusal(c, user, sheet.archived, sheet.realToday);
    if (known) {
      this.rowError.set({ id: c.id, message: known });
      return;
    }
    const previous = this.editingId();
    if (previous && previous !== c.id) this.release(previous);
    this.reset();
    // The editor is the claim's while the store is asked for the lock; a save waits for the answer.
    this.editingId.set(c.id);
    const locking: Promise<boolean> = this.service.lock(sheet.id, c.id, user).then(
      (claim) => {
        this.saved.emit(claim);
        if (this.locking === locking && !this.touched) this.fill(claim);
        if (this.locking === locking) this.locking = null;
        return true;
      },
      (e) => {
        if (this.locking !== locking) return false;
        const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
        this.reset();
        this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be edited.' });
        return false;
      },
    );
    this.locking = locking;
  }

  /** Why the store would refuse to open the claim's editor, as far as the loaded sheet shows; null when it would not. */
  private knownRefusal(c: Claim, user: string, archived: boolean, today: string): string | null {
    // A viewer is a steward while the sheet's today is inside a delegation of the steward role to them.
    const delegated = this.settings.delegations().some((d) => d.user === user && d.from <= today && today <= d.to);
    if (!delegated && this.settings.roles().some((r) => r.name === user && r.role === 'viewer')) {
      return 'A viewer can change nothing on this sheet.';
    }
    if (archived) return 'This sheet is archived: nothing on it can be changed.';
    const period = periodOf(this.periods.periods(), c.dueBy || c.date);
    if (period?.closed) return `The claim's due-by ${c.dueBy || c.date} is in the closed period ${period.name}.`;
    if (c.lockedBy && c.lockedBy !== user) return `The claim is being edited by ${c.lockedBy}.`;
    return null;
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.submitting) return;
    this.error.set(null);
    if (this.locking) {
      // the editor's lock is not answered yet: a refused lock closes the editor and saves nothing
      this.submitting = true;
      const taken = await this.locking.finally(() => (this.submitting = false));
      if (!taken) return;
    }
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    const amount = this.amount().trim();
    if (!amount) {
      this.error.set('Type an amount.');
      return;
    }
    if (!AMOUNT_PATTERN.test(amount)) {
      this.error.set('The amount must be a number with at most two decimals.');
      return;
    }
    const date = this.date().trim();
    if (date && !/^\d{4}-\d{2}-\d{2}$/.test(date)) {
      this.error.set('Pick a date, or leave it blank for today.');
      return;
    }
    const corrects = this.corrects().trim();
    if (toCents(amount) < 0) {
      if (!corrects) {
        this.error.set('A negative amount is a correction: name the number of the settled claim it corrects.');
        return;
      }
      if (!/^\S+$/.test(corrects)) {
        this.error.set('The claim it corrects must be a claim number.');
        return;
      }
    }
    const fields = { amount, date, note: this.note().trim(), corrects, ref: this.ref().trim(), tags: this.tags() };
    const id = this.editingId();
    this.submitting = true;
    try {
      const claim = id
        ? await this.service.update(sheet.id, id, user, fields)
        : await this.service.add(sheet.id, this.person().id, user, fields);
      this.saved.emit(claim);
      this.reset();
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      if (id && this.editingId() === id) {
        // The store refused the editor's save: the editor closes (its lock released), the form is back to adding.
        this.reset();
        this.release(id);
      }
      this.error.set(msg ?? (id ? 'The claim could not be saved.' : 'The claim could not be added.'));
    } finally {
      this.submitting = false;
    }
  }

  /** Add a DRAFT claim with the chosen template's amount and note as they are now, by every rule of the claim form. */
  protected async addFromTemplate(): Promise<void> {
    if (this.submitting) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    const template = this.template();
    if (!template) {
      this.error.set('Choose a template.');
      return;
    }
    this.submitting = true;
    try {
      const claim = await this.templates.addClaim(sheet.id, this.person().id, user, template);
      this.saved.emit(claim);
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.error.set(msg ?? 'The claim could not be added.');
    } finally {
      this.submitting = false;
    }
  }

  /** Open, settle, void, approve or reject a claim; the store refuses a change its status does not allow. */
  protected async act(c: Claim, action: ClaimAction): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    const reason = action === 'reject' ? (this.reasons()[c.id] ?? '').trim()
      : action === 'void' ? (this.voidChoices()[c.id] ?? '') || undefined : undefined;
    if (action === 'reject' && !reason) {
      this.rowError.set({ id: c.id, message: 'Type a reason to reject the claim.' });
      return;
    }
    if (action === 'void' && !reason && this.voidReasons().length > 0) {
      this.rowError.set({ id: c.id, message: 'Choose a reason to void the claim.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      const on = action === 'settle' ? (this.settleDates()[c.id] ?? '').trim() || undefined : undefined;
      this.saved.emit(await this.service.changeStatus(sheet.id, c.id, user, action, reason, on));
      if (action === 'settle') this.settleDates.update((r) => ({ ...r, [c.id]: '' }));
      if (action === 'reject') this.reasons.update((r) => ({ ...r, [c.id]: '' }));
      if (action === 'void') this.voidChoices.update((r) => ({ ...r, [c.id]: '' }));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be changed.' });
    } finally {
      this.busyId.set(null);
    }
  }

  /** Re-settle a SETTLED claim at today's figure; the store refuses anyone but a steward, any other status or a closed period. */
  protected async resettle(c: Claim): Promise<void> {
    if (this.busyId() !== null) return;
    this.rowError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.rowError.set({ id: c.id, message: 'Load a sheet first.' });
      return;
    }
    this.busyId.set(c.id);
    try {
      this.saved.emit(await this.service.resettle(sheet.id, c.id, user));
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.rowError.set({ id: c.id, message: msg ?? 'The claim could not be re-settled.' });
    } finally {
      this.busyId.set(null);
    }
  }
}
