import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { AMOUNT, NUMBER, Claim, ClaimAction, ClaimsStore, claimDueCents, tagsOf, isDeferred, isOverdue } from './claims-store';
import { Session } from '../../core/session';
import { NA, RatesStore, fixed2, hundredths } from '../rates/rates-store';
import { SettingsStore } from '../settings/settings-store';
import { PeriodsStore } from '../periods/periods-store';
import { PeopleStore, Person, gradeOn } from '../people/people-store';
import { DueTotals } from '../summary/due-totals';
import { VoidReasonsStore } from '../void-reasons/void-reasons-store';
import { TemplatesStore } from '../templates/templates-store';
import { FigurePipe } from '../../core/figure';

// One person's claims: a form that adds a claim, or edits one when its editor is open, and the
// person's claims listed newest first.
@Component({
  selector: 'app-person-claims',
  imports: [FigurePipe],
  template: `
    <form (submit)="submit($event)" class="inline" [attr.aria-label]="(editing() ? 'Edit claim of ' : 'Add claim for ') + personName()">
      <label [for]="ids.amount">Amount</label>
      <input
        [id]="ids.amount"
        data-testid="claim-form-amount"
        inputmode="decimal"
        size="8"
        [value]="amount()"
        (input)="amount.set($any($event.target).value); error.set(null)"
      />
      <label [for]="ids.date">Date</label>
      <input
        [id]="ids.date"
        type="date"
        data-testid="claim-form-date"
        [value]="date()"
        (input)="date.set($any($event.target).value); error.set(null)"
      />
      <label [for]="ids.note">Note</label>
      <input
        [id]="ids.note"
        data-testid="claim-form-note"
        [value]="note()"
        (input)="note.set($any($event.target).value); error.set(null)"
      />
      <label [for]="ids.corrects">Corrects No.</label>
      <input
        [id]="ids.corrects"
        data-testid="claim-form-corrects"
        size="4"
        [value]="corrects()"
        (input)="corrects.set($any($event.target).value); error.set(null)"
      />
      <label [for]="ids.ref">Reference</label>
      <input
        [id]="ids.ref"
        data-testid="claim-form-ref"
        size="10"
        [value]="ref()"
        (input)="ref.set($any($event.target).value); error.set(null)"
      />
      <label [for]="ids.tags">Tags</label>
      <input
        [id]="ids.tags"
        data-testid="claim-form-tags"
        size="12"
        [value]="tags()"
        (input)="tags.set($any($event.target).value); error.set(null)"
      />
      <button type="submit" data-testid="claim-form-submit" [disabled]="busy()">
        {{ editing() ? 'Save claim' : 'Add claim' }}
      </button>
    </form>
    <div class="inline" role="group" [attr.aria-label]="'Add claim from template for ' + personName()">
      <select data-testid="claim-template-select" [attr.aria-label]="'Template for a claim of ' + personName()"
        (change)="template.set($any($event.target).value); error.set(null)">
        <option value="" [selected]="!template()">Template…</option>
        @for (t of templates.templates(); track t.name) {
          <option [value]="t.name" [selected]="template() === t.name">{{ t.name }}</option>
        }
      </select>
      <button type="button" data-testid="claim-template-add" (click)="addFromTemplate()" [disabled]="busy()">
        Add from template
      </button>
    </div>
    @if (error(); as err) {
      <p role="alert" class="error" data-testid="claim-form-error">{{ err }}</p>
    }
    @if (claims().length) {
      <table class="claims" [attr.aria-label]="'Claims of ' + personName()">
        <thead>
          <tr><th scope="col"><span class="sr-only">Select</span></th><th scope="col">No.</th><th scope="col">Amount</th><th scope="col">Date</th><th scope="col">Note</th><th scope="col">Corrects</th><th scope="col">Reference</th><th scope="col">Tags</th><th scope="col">Due</th><th scope="col">Status</th><th scope="col">Policy</th><th scope="col">Review late</th><th scope="col">Pending late</th><th scope="col">Review assigned to</th><th scope="col">Batch</th><th scope="col">Log</th><th scope="col">Opened by</th><th scope="col">Stated</th><th scope="col">Period</th><th scope="col">Due by</th><th scope="col">Overdue</th><th scope="col">Waived</th><th scope="col">Held</th><th scope="col">Deferred</th><th scope="col">Deferred until</th><th scope="col">Proofs</th><th scope="col">Receipts</th><th scope="col">Photos</th><th scope="col">Split from</th><th scope="col">Late entry</th><th scope="col">Reminded</th><th scope="col">Shared with</th><th scope="col">Comments</th><th scope="col">Lines</th><th scope="col">Timeline</th><th scope="col"><span class="sr-only">Actions</span></th></tr>
        </thead>
        <tbody>
          @for (c of claims(); track c.id) {
            <tr [attr.data-testid]="'claim-row-' + c.id" [class.editing]="c.id === editing()?.id">
              <td>
                <input type="checkbox" data-testid="claim-select" [checked]="store.selected().has(c.id)"
                  (change)="store.select(c.id, $any($event.target).checked)"
                  [attr.aria-label]="'Select claim of ' + c.amount + ' on ' + c.date" />
              </td>
              <td data-testid="claim-number" class="num">{{ c.number ?? '' }}</td>
              <td data-testid="claim-amount" class="num">{{ (c.amount) | figure: figLocale() }}</td>
              <td data-testid="claim-date">{{ c.date }}</td>
              <td data-testid="claim-note">{{ c.note }}</td>
              <td data-testid="claim-corrects" class="num">{{ c.corrects ?? '' }}</td>
              <td data-testid="claim-ref">{{ c.ref ?? '' }}</td>
              <td data-testid="claim-tags">{{ shownTags(c) }}</td>
              <td data-testid="claim-due" class="num">{{ (due(c)) | figure: figLocale() }}</td>
              <td data-testid="claim-status">{{ c.status }}</td>
              <td data-testid="claim-policy" class="num">{{ settings.policyVersionOn(c.date) }}</td>
              <td data-testid="claim-review-late">{{ reviewLate()(c) ? 'yes' : 'no' }}</td>
              <td data-testid="claim-pending-late">{{ pendingLate()(c) ? 'yes' : 'no' }}</td>
              <td data-testid="claim-review-assigned">{{ c.reviewAssigned ?? '' }}</td>
              <td data-testid="claim-batch" class="num">{{ c.batch ?? '' }}</td>
              <td>
                @if (c.log?.length) {
                  <ol class="claim-log" [attr.aria-label]="'Status log of claim of ' + c.amount + ' on ' + c.date">
                    @for (line of c.log; track $index) {
                      <li data-testid="claim-log-line">{{ line }}</li>
                    }
                  </ol>
                }
              </td>
              <td data-testid="claim-opened-by">{{ c.openedBy ?? '' }}</td>
              <td data-testid="claim-stated">{{ c.stated ? 'yes' : 'no' }}</td>
              <td data-testid="claim-period">{{ periods.periodOf(c.dueBy)?.name ?? '' }}</td>
              <td data-testid="claim-due-by">{{ dueByOf(c) }}</td>
              <td data-testid="claim-overdue">{{ overdue(c) ? 'yes' : 'no' }}</td>
              <td data-testid="claim-waived">{{ c.waived ? 'yes' : 'no' }}</td>
              <td data-testid="claim-held">{{ c.held ? 'yes' : 'no' }}</td>
              <td data-testid="claim-deferred">{{ deferred(c) ? 'yes' : 'no' }}</td>
              <td data-testid="claim-deferred-until">{{ c.deferredUntil ?? '' }}</td>
              <td data-testid="claim-proofs">{{ c.proofs ?? 0 }}</td>
              <td data-testid="claim-proofs-receipt">{{ (c.proofs ?? 0) - (c.proofPhotos ?? 0) }}</td>
              <td data-testid="claim-proofs-photo">{{ c.proofPhotos ?? 0 }}</td>
              <td data-testid="claim-split-from">{{ c.splitFrom ?? '' }}</td>
              <td data-testid="claim-late-entry">{{ c.lateEntry ? 'yes' : 'no' }}</td>
              <td data-testid="claim-reminded">{{ c.reminded ?? '' }}</td>
              <td data-testid="claim-shares">{{ sharesText(c) }}</td>
              <td>
                @if (c.comments?.length) {
                  <ol class="claim-log" [attr.aria-label]="'Comments on claim of ' + c.amount + ' on ' + c.date">
                    @for (line of c.comments; track $index) {
                      <li data-testid="claim-comments-line">{{ line }}</li>
                    }
                  </ol>
                }
                <input data-testid="claim-comment-text" size="12" [value]="commentTexts().get(c.id) ?? ''"
                  (input)="setCommentText(c.id, $any($event.target).value)"
                  [attr.aria-label]="'Comment on claim of ' + c.amount + ' on ' + c.date" />
                <button type="button" data-testid="claim-comment-add" (click)="addComment(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Add comment to claim of ' + c.amount + ' on ' + c.date">Comment</button>
              </td>
              <td>
                @if (c.lines?.length) {
                  <ol class="claim-log" [attr.aria-label]="'Lines of claim of ' + c.amount + ' on ' + c.date">
                    @for (line of c.lines; track $index) {
                      <li data-testid="claim-lines-line">{{ line }}</li>
                    }
                  </ol>
                }
                <input data-testid="claim-line-label" size="8" [value]="lineField(c.id, 'label')"
                  (input)="setLineField(c.id, 'label', $any($event.target).value)"
                  [attr.aria-label]="'Label of new line on claim of ' + c.amount + ' on ' + c.date" />
                <input data-testid="claim-line-qty" inputmode="numeric" size="3" [value]="lineField(c.id, 'qty')"
                  (input)="setLineField(c.id, 'qty', $any($event.target).value)"
                  [attr.aria-label]="'Quantity of new line on claim of ' + c.amount + ' on ' + c.date" />
                <input data-testid="claim-line-unit" inputmode="decimal" size="6" [value]="lineField(c.id, 'unit')"
                  (input)="setLineField(c.id, 'unit', $any($event.target).value)"
                  [attr.aria-label]="'Unit amount of new line on claim of ' + c.amount + ' on ' + c.date" />
                <button type="button" data-testid="claim-line-add" (click)="addLine(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Add line to claim of ' + c.amount + ' on ' + c.date">Add line</button>
              </td>
              <td>
                <button type="button" data-testid="claim-timeline" (click)="showTimeline(c)"
                  [attr.aria-label]="'Show timeline of claim of ' + c.amount + ' on ' + c.date">Timeline</button>
                @if (timelines().get(c.id); as lines) {
                  <ol class="claim-log" [attr.aria-label]="'Timeline of claim of ' + c.amount + ' on ' + c.date + ', newest first'">
                    @for (line of lines; track $index) {
                      <li data-testid="claim-timeline-line">{{ line }}</li>
                    }
                  </ol>
                }
              </td>
              <td>
                <button type="button" data-testid="claim-open" (click)="change(c, 'open')" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Open claim of ' + c.amount + ' on ' + c.date">Open</button>
                <input type="date" data-testid="claim-settle-date" [value]="settleDates().get(c.id) ?? ''"
                  (input)="setSettleDate(c.id, $any($event.target).value)"
                  [attr.aria-label]="'Date to settle claim of ' + c.amount + ' on ' + c.date + ' as of'" />
                <button type="button" data-testid="claim-settle" (click)="change(c, 'settle')" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Settle claim of ' + c.amount + ' on ' + c.date">Settle</button>
                @if (voidReasons.required()) {
                  <select data-testid="claim-void-reason" (change)="setVoidReason(c.id, $any($event.target).value)"
                    [attr.aria-label]="'Reason for voiding claim of ' + c.amount + ' on ' + c.date">
                    <option value="" [selected]="!voidReasonOf(c.id)">Void reason…</option>
                    @for (r of voidReasons.reasons(); track r.reason) {
                      <option [value]="r.reason" [selected]="voidReasonOf(c.id) === r.reason">{{ r.reason }}</option>
                    }
                  </select>
                }
                <button type="button" data-testid="claim-void" (click)="change(c, 'void')" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Void claim of ' + c.amount + ' on ' + c.date">Void</button>
                <button type="button" data-testid="claim-approve" (click)="change(c, 'approve')" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Approve claim of ' + c.amount + ' on ' + c.date">Approve</button>
                <button type="button" data-testid="claim-review" (click)="change(c, 'review')" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Review claim of ' + c.amount + ' on ' + c.date">Review</button>
                <input data-testid="claim-review-user" size="8" [value]="reviewUsers().get(c.id) ?? ''"
                  (input)="setReviewUser(c.id, $any($event.target).value)"
                  [attr.aria-label]="'User to assign the review of claim of ' + c.amount + ' on ' + c.date + ' to'" />
                <button type="button" data-testid="claim-review-assign" (click)="assignReview(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Assign the review of claim of ' + c.amount + ' on ' + c.date">Assign review</button>
                <input type="date" data-testid="claim-due-by-new" [value]="dueByDates().get(c.id) ?? ''"
                  (input)="setDueByDate(c.id, $any($event.target).value)"
                  [attr.aria-label]="'New due-by of claim of ' + c.amount + ' on ' + c.date" />
                <button type="button" data-testid="claim-set-due-by" (click)="setDueBy(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Set the due-by of claim of ' + c.amount + ' on ' + c.date">Set due-by</button>
                <button type="button" data-testid="claim-resettle" (click)="change(c, 'resettle')" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Re-settle claim of ' + c.amount + ' on ' + c.date">Re-settle</button>
                <button type="button" data-testid="claim-delete" (click)="change(c, 'delete')" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Delete claim of ' + c.amount + ' on ' + c.date">Delete</button>
                <button type="button" data-testid="claim-restore" (click)="change(c, 'restore')" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Restore claim of ' + c.amount + ' on ' + c.date">Restore</button>
                <input data-testid="claim-reject-reason" size="10" [value]="rejectReasons().get(c.id) ?? ''"
                  (input)="setRejectReason(c.id, $any($event.target).value)"
                  [attr.aria-label]="'Reason for rejecting claim of ' + c.amount + ' on ' + c.date" />
                <button type="button" data-testid="claim-reject" (click)="change(c, 'reject')" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Reject claim of ' + c.amount + ' on ' + c.date">Reject</button>
                <select data-testid="claim-reassign-to" [value]="reassignTo().get(c.id) ?? ''"
                  (change)="setReassignTo(c.id, $any($event.target).value)"
                  [attr.aria-label]="'Person to move claim of ' + c.amount + ' on ' + c.date + ' to'">
                  <option value="">Move to…</option>
                  @for (p of others(); track p.id) {
                    <option [value]="'' + p.id" [selected]="reassignTo().get(c.id) === '' + p.id">{{ p.name }}</option>
                  }
                </select>
                <button type="button" data-testid="claim-reassign" (click)="reassign(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Move claim of ' + c.amount + ' on ' + c.date + ' to another person'">Move</button>
                <input type="date" data-testid="claim-defer-date" [value]="deferDates().get(c.id) ?? ''"
                  (input)="setDeferDate(c.id, $any($event.target).value)"
                  [attr.aria-label]="'Date to defer claim of ' + c.amount + ' on ' + c.date + ' until'" />
                <button type="button" data-testid="claim-defer" (click)="defer(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Defer claim of ' + c.amount + ' on ' + c.date">Defer</button>
                <input type="date" data-testid="claim-date-new" [value]="redateDates().get(c.id) ?? ''"
                  (input)="setRedateDate(c.id, $any($event.target).value)"
                  [attr.aria-label]="'New date for claim of ' + c.amount + ' on ' + c.date" />
                <button type="button" data-testid="claim-redate" (click)="redate(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Re-date claim of ' + c.amount + ' on ' + c.date">Re-date</button>
                <input data-testid="claim-split-amount" inputmode="decimal" size="6" [value]="splitAmounts().get(c.id) ?? ''"
                  (input)="setSplitAmount(c.id, $any($event.target).value)"
                  [attr.aria-label]="'Amount to split off claim of ' + c.amount + ' on ' + c.date" />
                <button type="button" data-testid="claim-split" (click)="split(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Split claim of ' + c.amount + ' on ' + c.date">Split</button>
                <input data-testid="claim-settle-part-amount" inputmode="decimal" size="6" [value]="settlePartAmounts().get(c.id) ?? ''"
                  (input)="setSettlePartAmount(c.id, $any($event.target).value)"
                  [attr.aria-label]="'Amount to settle of claim of ' + c.amount + ' on ' + c.date" />
                <button type="button" data-testid="claim-settle-part" (click)="settlePart(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Part-settle claim of ' + c.amount + ' on ' + c.date">Settle part</button>
                <select data-testid="claim-proof-kind" (change)="setProofKind(c.id, $any($event.target).value)"
                  [attr.aria-label]="'Kind of proof to add to claim of ' + c.amount + ' on ' + c.date">
                  <option value="" [selected]="!proofKinds().get(c.id)">Kind: receipt (default)</option>
                  <option value="receipt" [selected]="proofKinds().get(c.id) === 'receipt'">Receipt</option>
                  <option value="photo" [selected]="proofKinds().get(c.id) === 'photo'">Photo</option>
                </select>
                <button type="button" data-testid="claim-proof" (click)="addProof(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Add a proof to claim of ' + c.amount + ' on ' + c.date">Add proof</button>
                <button type="button" data-testid="claim-remind" (click)="remind(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Remind claim of ' + c.amount + ' on ' + c.date">Remind</button>
                <select data-testid="claim-share-select" (change)="setShareWith(c.id, $any($event.target).value)"
                  [attr.aria-label]="'Person to share claim of ' + c.amount + ' on ' + c.date + ' with'">
                  <option value="" [selected]="!shareWith().get(c.id)">Share with…</option>
                  @for (p of people.people(); track p.id) {
                    <option [value]="p.id" [selected]="shareWith().get(c.id) === '' + p.id">{{ p.name }}</option>
                  }
                </select>
                <input data-testid="claim-share-pct" inputmode="decimal" size="6" [value]="sharePcts().get(c.id) ?? ''"
                  (input)="setSharePct(c.id, $any($event.target).value)"
                  [attr.aria-label]="'Share percent of claim of ' + c.amount + ' on ' + c.date" />
                <button type="button" data-testid="claim-share-add" (click)="share(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Share claim of ' + c.amount + ' on ' + c.date">Share</button>
                <button type="button" data-testid="claim-waive" (click)="waive(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Waive late charge of claim of ' + c.amount + ' on ' + c.date">Waive late charge</button>
                <button type="button" data-testid="claim-hold" (click)="hold(c)" [disabled]="changing() === c.id"
                  [attr.aria-pressed]="!!c.held"
                  [attr.aria-label]="(c.held ? 'Release' : 'Hold') + ' claim of ' + c.amount + ' on ' + c.date">{{ c.held ? 'Release' : 'Hold' }}</button>
                <input data-testid="claim-inline-amount" inputmode="decimal" size="6" [value]="inlineAmounts().get(c.id) ?? ''"
                  (input)="setInlineAmount(c.id, $any($event.target).value)"
                  [attr.aria-label]="'New amount for claim of ' + c.amount + ' on ' + c.date" />
                <button type="button" data-testid="claim-inline-save" (click)="saveInline(c)" [disabled]="changing() === c.id"
                  [attr.aria-label]="'Save new amount of claim of ' + c.amount + ' on ' + c.date">Save amount</button>
                @if (c.id === editing()?.id) {
                  <button type="button" data-testid="claim-cancel" (click)="cancel()">Cancel</button>
                } @else {
                  <button type="button" data-testid="claim-edit" (click)="open(c)"
                    [attr.aria-label]="'Edit claim of ' + c.amount + ' on ' + c.date">Edit</button>
                }
                @if (c.lockedBy && c.lockedBy !== session.user()) {
                  <span class="locked">Being edited by {{ c.lockedBy }}</span>
                }
                @if (rowErrors().get(c.id); as err) {
                  <p role="alert" class="error" data-testid="claim-error">{{ err }}</p>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    }
  `,
  styles: `
    .claim-log { margin: 0; padding-left: 1.2em; font-size: 0.85em; white-space: nowrap; }
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; }
    .locked { font-size: 0.85em; color: #555; }
    table { border-collapse: collapse; margin-top: 0.5rem; }
    th, td { text-align: left; padding: 0.15rem 0.5rem; border-bottom: 1px solid #ddd; }
    td.num { text-align: right; }
    td[data-testid='claim-note'] { white-space: pre; }
    tr.editing { background: #fff8d6; }
    .sr-only { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); white-space: nowrap; }
  `,
})
export class PersonClaims {
  /** The signed-in user\'s locale: how figures are shown. */
  protected readonly figLocale = inject(Session).locale;
  protected readonly store = inject(ClaimsStore);
  readonly personId = input.required<number>();
  readonly personName = input.required<string>();
  private readonly rates = inject(RatesStore);
  protected readonly settings = inject(SettingsStore);
  protected readonly periods = inject(PeriodsStore);
  protected readonly session = inject(Session);
  /** The person: each claim's due uses the rate, in force on the claim's date, of their grade in force on that date. */
  readonly person = input.required<Person>();

  protected readonly ids = {
    amount: `claim-amount-${crypto.randomUUID()}`,
    date: `claim-date-${crypto.randomUUID()}`,
    note: `claim-note-${crypto.randomUUID()}`,
    corrects: `claim-corrects-${crypto.randomUUID()}`,
    ref: `claim-ref-${crypto.randomUUID()}`,
    tags: `claim-tags-${crypto.randomUUID()}`,
  };
  protected readonly amount = signal('');
  protected readonly date = signal('');
  protected readonly note = signal('');
  protected readonly corrects = signal('');
  protected readonly ref = signal('');
  protected readonly tags = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly templates = inject(TemplatesStore);
  /** The template chosen in the row's template select. */
  protected readonly template = signal('');
  private readonly editingId = signal<number | null>(null);
  /** The refusal of the last action on each claim's row, until the next action on that row. */
  protected readonly rowErrors = signal<ReadonlyMap<number, string>>(new Map());
  /** The reason typed for rejecting each pending claim, until the claim is rejected. */
  protected readonly rejectReasons = signal<ReadonlyMap<number, string>>(new Map());
  protected readonly voidReasons = inject(VoidReasonsStore);
  /** The void reason chosen for each claim, until the claim is voided. */
  protected readonly chosenVoidReasons = signal<ReadonlyMap<number, string>>(new Map());
  /** The claim whose status change is in flight. */
  protected readonly changing = signal<number | null>(null);

  protected readonly people = inject(PeopleStore);
  /** The other people on the sheet a claim can move to. */
  protected readonly others = computed(() => this.people.people().filter((p) => p.id !== this.personId()));
  /** The person chosen to move each claim to (their id), until the claim is moved. */
  protected readonly reassignTo = signal<ReadonlyMap<number, string>>(new Map());

  protected readonly claims = computed(() => this.store.byPerson().get(this.personId()) ?? []);
  /** The claim whose editor is open, while it is still on the sheet. */
  protected readonly editing = computed(() => {
    const id = this.editingId();
    return id === null ? null : (this.claims().find((c) => c.id === id) ?? null);
  });

  /**
   * The claim's due with two decimals: fixed when it was settled, else the figure a statement bound
   * it to, otherwise at the grade's rate in force on the claim's date, or n/a when no rate of the
   * grade applies on that date; the floor in force on its date is applied, and an overdue claim's late charge is added on top of the floored figure.
   */
  protected due(claim: Claim): string {
    const cents = claimDueCents(claim, this.rates.rateOn(gradeOn(this.person(), claim.date), claim.date, claim), this.settings.floorCentsOn(claim.date), this.late());
    return cents === null ? NA : fixed2(cents);
  }

  /** The sheet's today and late percent: what a late charge follows; and how each claim rounds. */
  private readonly late = inject(DueTotals).late;

  /** Whether a claim is late in review (in REVIEW past the sheet's review SLA). */
  protected readonly reviewLate = inject(DueTotals).reviewLate;
  protected readonly pendingLate = inject(DueTotals).pendingLate;

  /** The claim's due-by: fixed when it was created, from the terms in force on the day it was created (its person's own, their grade's that day, else the sheet's). */
  protected dueByOf(claim: Claim): string {
    return claim.dueBy;
  }

  /** Whether the claim is open with its due-by, plus its grade's grace days, before the sheet's today. */
  protected overdue(claim: Claim): boolean {
    return isOverdue(claim, this.session.today(), this.late().overdueFrom(claim));
  }

  /**
   * Whether the row shows the claim as deferred: its deferred-until date is after the sheet's today.
   * A deferral is shown even once the claim has left OPEN (voided while deferred); only an open one
   * is held out of the totals (isDeferred). A claim a statement binds is not shown deferred until unbound.
   */
  protected deferred(claim: Claim): boolean {
    const today = this.session.today();
    return isDeferred(claim, today) || (!claim.stated && claim.deferredUntil !== null && today !== null && today < claim.deferredUntil);
  }

  /** The date typed to settle each claim as of (blank: as it stands now), until the claim is settled. */
  protected readonly settleDates = signal<ReadonlyMap<number, string>>(new Map());

  protected setSettleDate(id: number, date: string): void {
    this.setRowError(id, null);
    this.settleDates.update((dates) => {
      const next = new Map(dates);
      if (date) next.set(id, date);
      else next.delete(id);
      return next;
    });
  }

  /** The date typed to defer each claim until, until the claim is deferred. */
  protected readonly deferDates = signal<ReadonlyMap<number, string>>(new Map());

  protected setDeferDate(id: number, date: string): void {
    this.setRowError(id, null);
    this.deferDates.update((dates) => {
      const next = new Map(dates);
      if (date) next.set(id, date);
      else next.delete(id);
      return next;
    });
  }

  protected async defer(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const until = (this.deferDates().get(claim.id) ?? '').trim();
      if (!until) throw new Error('Enter the date to defer the claim until.');
      await this.store.defer(claim.id, until);
      this.setDeferDate(claim.id, '');
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  /** The user typed for each claim's review, until the review is assigned. */
  protected readonly reviewUsers = signal<ReadonlyMap<number, string>>(new Map());

  protected setReviewUser(id: number, user: string): void {
    this.setRowError(id, null);
    this.reviewUsers.update((users) => {
      const next = new Map(users);
      if (user) next.set(id, user);
      else next.delete(id);
      return next;
    });
  }

  /** Assigns a REVIEW claim to a user; only a steward may, and the store refuses anything else. */
  protected async assignReview(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const user = (this.reviewUsers().get(claim.id) ?? '').trim();
      if (!user) throw new Error('Enter the user to assign the review to.');
      await this.store.assignReview(claim.id, user);
      this.setReviewUser(claim.id, '');
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  /** The due-by typed for each claim, until it is set. */
  protected readonly dueByDates = signal<ReadonlyMap<number, string>>(new Map());

  protected setDueByDate(id: number, date: string): void {
    this.setRowError(id, null);
    this.dueByDates.update((dates) => {
      const next = new Map(dates);
      if (date) next.set(id, date);
      else next.delete(id);
      return next;
    });
  }

  /** Sets a claim's due-by directly; only a steward may, and the store refuses anything else. */
  protected async setDueBy(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const date = (this.dueByDates().get(claim.id) ?? '').trim();
      if (!date) throw new Error('Enter the due-by date.');
      await this.store.setDueBy(claim.id, date);
      this.setDueByDate(claim.id, '');
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  /** The new date typed for each claim, until the claim is re-dated. */
  protected readonly redateDates = signal<ReadonlyMap<number, string>>(new Map());

  protected setRedateDate(id: number, date: string): void {
    this.setRowError(id, null);
    this.redateDates.update((dates) => {
      const next = new Map(dates);
      if (date) next.set(id, date);
      else next.delete(id);
      return next;
    });
  }

  protected async redate(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const date = (this.redateDates().get(claim.id) ?? '').trim();
      if (!date) throw new Error("Enter the claim's new date.");
      await this.store.redate(claim.id, date);
      this.setRedateDate(claim.id, '');
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  /** The proof kind chosen for each claim, until its proof is added (none chosen: a receipt). */
  protected readonly proofKinds = signal<ReadonlyMap<number, string>>(new Map());

  protected setProofKind(id: number, kind: string): void {
    this.setRowError(id, null);
    this.proofKinds.update((kinds) => {
      const next = new Map(kinds);
      if (kind) next.set(id, kind);
      else next.delete(id);
      return next;
    });
  }

  /** The amount typed to split off each claim, until the claim is split. */
  protected readonly splitAmounts = signal<ReadonlyMap<number, string>>(new Map());

  protected setSplitAmount(id: number, amount: string): void {
    this.setRowError(id, null);
    this.splitAmounts.update((amounts) => {
      const next = new Map(amounts);
      if (amount) next.set(id, amount);
      else next.delete(id);
      return next;
    });
  }

  protected async split(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const amount = (this.splitAmounts().get(claim.id) ?? '').trim();
      if (!amount) throw new Error('Enter the amount to split off.');
      await this.store.split(claim.id, amount);
      this.setSplitAmount(claim.id, '');
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  /** The amount typed to part-settle each claim, until the claim is part-settled. */
  protected readonly settlePartAmounts = signal<ReadonlyMap<number, string>>(new Map());

  protected setSettlePartAmount(id: number, amount: string): void {
    this.setRowError(id, null);
    this.settlePartAmounts.update((amounts) => {
      const next = new Map(amounts);
      if (amount) next.set(id, amount);
      else next.delete(id);
      return next;
    });
  }

  protected async settlePart(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const amount = (this.settlePartAmounts().get(claim.id) ?? '').trim();
      if (!amount) throw new Error('Enter the amount to settle.');
      await this.store.settlePart(claim.id, amount);
      this.setSettlePartAmount(claim.id, '');
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  /** The amount typed in each claim's row, until it is saved. */
  protected readonly inlineAmounts = signal<ReadonlyMap<number, string>>(new Map());

  protected setInlineAmount(id: number, amount: string): void {
    this.setRowError(id, null);
    this.inlineAmounts.update((amounts) => {
      const next = new Map(amounts);
      if (amount) next.set(id, amount);
      else next.delete(id);
      return next;
    });
  }

  /**
   * Saves the amount typed in the row as an edit of the claim, keeping its date, note and correction:
   * the store applies the claim form's rules (and records the edit as the form does).
   */
  protected async saveInline(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const amount = (this.inlineAmounts().get(claim.id) ?? '').trim();
      if (!amount) throw new Error('Enter an amount.');
      if (!AMOUNT.test(amount)) throw new Error('Enter an amount with at most two decimals.');
      if (amount.startsWith('-') && !claim.corrects) {
        throw new Error('A negative amount is a correction: name the number of the settled claim it corrects.');
      }
      await this.store.edit(claim.id, { amount, date: claim.date, note: claim.note, corrects: claim.corrects ?? '', ref: claim.ref ?? '', tags: claim.tags ?? '' });
      this.setInlineAmount(claim.id, '');
      // The save released this user's lock: an editor open on the claim closes.
      if (this.editingId() === claim.id) this.reset();
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  protected async remind(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      await this.store.remind(claim.id);
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  /** The person (id) chosen to share each claim with, until it is shared. */
  protected readonly shareWith = signal<ReadonlyMap<number, string>>(new Map());
  /** The share percent typed on each claim, until it is shared. */
  protected readonly sharePcts = signal<ReadonlyMap<number, string>>(new Map());

  protected setShareWith(id: number, personId: string): void {
    this.setRowError(id, null);
    this.shareWith.update((m) => {
      const next = new Map(m);
      if (personId) next.set(id, personId);
      else next.delete(id);
      return next;
    });
  }

  protected setSharePct(id: number, pct: string): void {
    this.setRowError(id, null);
    this.sharePcts.update((m) => {
      const next = new Map(m);
      if (pct) next.set(id, pct);
      else next.delete(id);
      return next;
    });
  }

  /** The claim's holders as `<name> <share>`, comma and space separated. */
  protected sharesText(claim: Claim): string {
    const names = new Map(this.people.people().map((p) => [p.id, p.name]));
    return (claim.shares ?? []).map((s) => `${names.get(s.personId) ?? ''} ${s.share}`).join(', ');
  }

  protected async share(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const personId = this.shareWith().get(claim.id) ?? '';
      if (!personId) throw new Error('Choose the person to share the claim with.');
      const pct = (this.sharePcts().get(claim.id) ?? '').trim();
      if (!pct) throw new Error('Enter the share percent.');
      await this.store.share(claim.id, Number(personId), pct);
      this.setShareWith(claim.id, '');
      this.setSharePct(claim.id, '');
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  protected async waive(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      await this.store.waive(claim.id);
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  protected async hold(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      await this.store.hold(claim.id);
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  /** The comment typed on each claim, until it is added. */
  protected readonly commentTexts = signal<ReadonlyMap<number, string>>(new Map());

  protected setCommentText(id: number, text: string): void {
    this.setRowError(id, null);
    this.commentTexts.update((texts) => {
      const next = new Map(texts);
      if (text) next.set(id, text);
      else next.delete(id);
      return next;
    });
  }

  /** Each claim's timeline as last shown: the audit lines about it, newest first. */
  protected readonly timelines = signal<ReadonlyMap<number, readonly string[]>>(new Map());
  private timelineShows = 0;

  /** Shows the claim's timeline afresh: the old lines go at once, the new ones once read. */
  protected async showTimeline(claim: Claim): Promise<void> {
    const show = ++this.timelineShows;
    this.setRowError(claim.id, null);
    this.setTimeline(claim.id, null);
    try {
      const lines = await this.store.timeline(claim.id);
      if (show === this.timelineShows) this.setTimeline(claim.id, lines);
    } catch (e) {
      if (show === this.timelineShows) {
        this.setRowError(claim.id, e instanceof Error ? e.message : 'The timeline could not be shown.');
      }
    }
  }

  private setTimeline(id: number, lines: readonly string[] | null): void {
    this.timelines.update((all) => {
      const next = new Map(all);
      if (lines) next.set(id, lines);
      else next.delete(id);
      return next;
    });
  }

  protected async addComment(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const text = (this.commentTexts().get(claim.id) ?? '').trim();
      if (!text) throw new Error('Enter the comment.');
      await this.store.addComment(claim.id, text);
      this.setCommentText(claim.id, '');
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  /** The line typed on each claim (label, quantity, unit amount), until it is added. */
  protected readonly lineFields = signal<ReadonlyMap<number, { label: string; qty: string; unit: string }>>(new Map());

  protected lineField(id: number, key: 'label' | 'qty' | 'unit'): string {
    return this.lineFields().get(id)?.[key] ?? '';
  }

  protected setLineField(id: number, key: 'label' | 'qty' | 'unit', value: string): void {
    this.setRowError(id, null);
    this.lineFields.update((fields) => {
      const next = new Map(fields);
      next.set(id, { ...(next.get(id) ?? { label: '', qty: '', unit: '' }), [key]: value });
      return next;
    });
  }

  protected async addLine(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const f = this.lineFields().get(claim.id) ?? { label: '', qty: '', unit: '' };
      const label = f.label.trim();
      const qty = f.qty.trim();
      const unit = f.unit.trim();
      if (!label) throw new Error("Enter the line's label.");
      if (!/^\d{1,9}$/.test(qty) || Number(qty) < 1) throw new Error('Enter the quantity as a whole number of at least 1.');
      if (!/^\d{1,13}(\.\d{1,2})?$/.test(unit)) throw new Error('Enter the unit amount with at most two decimals.');
      await this.store.addLine(claim.id, { label, qty, unit });
      this.lineFields.update((fields) => {
        const next = new Map(fields);
        next.delete(claim.id);
        return next;
      });
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  protected async addProof(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      await this.store.addProof(claim.id, this.proofKinds().get(claim.id) ?? null);
      this.setProofKind(claim.id, '');
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  protected async change(claim: Claim, action: ClaimAction): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      if (action === 'reject') {
        const reason = (this.rejectReasons().get(claim.id) ?? '').trim();
        if (!reason) throw new Error('Give a reason for rejecting the claim.');
        await this.store.changeStatus(claim.id, action, reason);
        this.setRejectReason(claim.id, '');
      } else if (action === 'void') {
        const reason = this.voidReasons.required() ? this.voidReasonOf(claim.id) : undefined;
        await this.store.changeStatus(claim.id, action, reason || undefined);
        this.setVoidReason(claim.id, '');
        void this.voidReasons.refresh();
      } else if (action === 'settle') {
        const on = (this.settleDates().get(claim.id) ?? '').trim();
        await this.store.changeStatus(claim.id, action, undefined, on || undefined);
        this.setSettleDate(claim.id, '');
      } else {
        await this.store.changeStatus(claim.id, action);
      }
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  protected setReassignTo(id: number, personId: string): void {
    this.setRowError(id, null);
    this.reassignTo.update((chosen) => {
      const next = new Map(chosen);
      if (personId) next.set(id, personId);
      else next.delete(id);
      return next;
    });
  }

  protected async reassign(claim: Claim): Promise<void> {
    if (this.changing() === claim.id) return;
    this.setRowError(claim.id, null);
    this.changing.set(claim.id);
    try {
      const to = this.reassignTo().get(claim.id);
      if (!to) throw new Error('Choose the person to move the claim to.');
      await this.store.reassign(claim.id, Number(to));
      this.setReassignTo(claim.id, '');
    } catch (e) {
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.changing.set(null);
    }
  }

  protected voidReasonOf(id: number): string {
    return this.chosenVoidReasons().get(id) ?? '';
  }

  protected setVoidReason(id: number, reason: string): void {
    this.setRowError(id, null);
    this.chosenVoidReasons.update((chosen) => {
      const next = new Map(chosen);
      if (reason) next.set(id, reason);
      else next.delete(id);
      return next;
    });
  }

  protected setRejectReason(id: number, reason: string): void {
    this.rejectReasons.update((reasons) => {
      const next = new Map(reasons);
      if (reason) next.set(id, reason);
      else next.delete(id);
      return next;
    });
  }

  private setRowError(id: number, error: string | null): void {
    this.rowErrors.update((errors) => {
      const next = new Map(errors);
      if (error === null) next.delete(id);
      else next.set(id, error);
      return next;
    });
  }

  constructor() {
    // Each load re-reads who locks what: an editor this user left open on one of the person's
    // claims (still locked by them) opens again.
    effect(() => {
      this.store.loaded();
      untracked(() => {
        const me = this.session.user();
        if (this.editingId() !== null || !me) return;
        const mine = this.claims().find((c) => c.lockedBy === me && c.status === 'DRAFT');
        if (mine) this.fill(mine);
      });
    });
    // A new today releases every lock: an open editor closes (a preview date is no new today).
    let today: string | null | undefined;
    effect(() => {
      const now = this.session.realToday();
      untracked(() => {
        if (today !== undefined && today !== null && now !== today) {
          this.store.unlockedAll();
          this.reset();
        }
        today = now;
      });
    });
  }

  protected async open(claim: Claim): Promise<void> {
    this.setRowError(claim.id, null);
    if (claim.status !== 'DRAFT') {
      // Only a draft can be edited: to change an open claim, void it and add a new one.
      this.setRowError(claim.id, 'Only a draft claim can be edited. This claim is ' + claim.status.toLowerCase()
        + '; to change it, void it and add a new one.');
      return;
    }
    const period = this.periods.periodOf(claim.dueBy);
    if (period?.closed && !period.soft) {
      this.setRowError(claim.id, 'Period ' + period.name + ' is closed: its claims cannot change.');
      return;
    }
    const me = this.session.user();
    const today = this.session.sheetToday() ?? '';
    // A delegation of the steward role in force on the sheet's today makes the user a steward, as the store has it.
    const delegated = this.settings.delegations().some((d) => d.user === me && d.from <= today && today <= d.to);
    if (!delegated && this.settings.roles().some((r) => r.user === me && r.role === 'viewer')) {
      // The store refuses a viewer too; refused here at once, as the store would.
      this.setRowError(claim.id, 'A viewer can change nothing on this sheet.');
      return;
    }
    if (claim.lockedBy && claim.lockedBy !== me) {
      this.setRowError(claim.id, 'This claim is being edited by ' + claim.lockedBy + ': try again once they are done.');
      return;
    }
    if (this.busy()) return;
    // The form's save waits for the lock. What is typed meanwhile belongs to the editor: kept when the
    // lock is granted, dropped when it is refused, so it is never added as a new claim.
    const typed = this.formValues();
    const was = this.editingId();
    this.busy.set(true);
    try {
      await this.store.lock(claim.id);
      if (was !== null && was !== claim.id) void this.store.unlock(was).catch(() => undefined);
      const now = this.formValues();
      this.fill(claim);
      if (now.amount !== typed.amount) this.amount.set(now.amount);
      if (now.date !== typed.date) this.date.set(now.date);
      if (now.note !== typed.note) this.note.set(now.note);
      if (now.corrects !== typed.corrects) this.corrects.set(now.corrects);
      if (now.ref !== typed.ref) this.ref.set(now.ref);
      if (now.tags !== typed.tags) this.tags.set(now.tags);
    } catch (e) {
      if (was === null) this.reset();
      else {
        // The editor open on another claim stays, with the values it had.
        this.amount.set(typed.amount);
        this.date.set(typed.date);
        this.note.set(typed.note);
        this.corrects.set(typed.corrects);
        this.ref.set(typed.ref);
        this.tags.set(typed.tags);
      }
      this.setRowError(claim.id, e instanceof Error ? e.message : 'The claim could not be opened.');
    } finally {
      this.busy.set(false);
    }
  }

  private formValues(): { amount: string; date: string; note: string; corrects: string; ref: string; tags: string } {
    return { amount: this.amount(), date: this.date(), note: this.note(), corrects: this.corrects(), ref: this.ref(), tags: this.tags() };
  }

  /** The claim's tags as shown: sorted, comma and space separated. */
  protected shownTags(claim: Claim): string {
    return tagsOf(claim).join(', ');
  }

  /** Fills the form with the claim's values: its editor is open. */
  private fill(claim: Claim): void {
    this.editingId.set(claim.id);
    this.amount.set(claim.amount);
    this.date.set(claim.date);
    this.note.set(claim.note);
    this.corrects.set(claim.corrects ?? '');
    this.ref.set(claim.ref ?? '');
    this.tags.set(claim.tags ?? '');
    this.error.set(null);
  }

  /** Cancels the open editor: its lock is released. */
  protected cancel(): void {
    const id = this.editingId();
    if (id !== null) {
      this.setRowError(id, null);
      void this.store.unlock(id).catch(() => undefined);
    }
    this.reset();
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const values = {
      amount: this.amount().trim(),
      date: this.date().trim(),
      note: this.note(),
      corrects: this.corrects().trim(),
      ref: this.ref().trim(),
      tags: this.tags(),
    };
    if (!values.amount) {
      this.error.set('Enter an amount.');
      return;
    }
    if (!AMOUNT.test(values.amount)) {
      this.error.set('Enter an amount with at most two decimals.');
      return;
    }
    if (values.corrects && !NUMBER.test(values.corrects)) {
      this.error.set('Enter the number of the claim this corrects as a whole number.');
      return;
    }
    if (values.amount.startsWith('-') && !values.corrects) {
      this.error.set('A negative amount is a correction: name the number of the settled claim it corrects.');
      return;
    }
    const open = this.editing();
    if (open && (open.lines?.length ?? 0) > 0 && hundredths(values.amount) !== hundredths(open.amount)) {
      // A claim with lines takes its amount from them: the editor cannot change it. Refused at once, as the
      // store would; the editor is closed (its lock released) so the form is back to adding, the error shown.
      this.cancel();
      this.error.set('This claim has lines: its amount is their total, ' + open.amount + '. Add a line to change it.');
      return;
    }
    this.busy.set(true);
    try {
      const editing = this.editing();
      if (editing) await this.store.edit(editing.id, values);
      else await this.store.add(this.personId(), values);
      this.reset();
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }

  /** Adds a DRAFT claim with the chosen template's amount and note as they are now, by the claim form's rules. */
  protected async addFromTemplate(): Promise<void> {
    if (this.busy()) return;
    this.error.set(null);
    const template = this.template();
    if (!template) {
      this.error.set('Choose a template.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.addFromTemplate(this.personId(), template);
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The claim could not be added.');
    } finally {
      this.busy.set(false);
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
}
