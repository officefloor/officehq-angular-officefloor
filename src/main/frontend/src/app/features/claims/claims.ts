import { SheetReads } from '../../core/sheet-reads';
import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Hold, People } from '../people/people';

export interface Claim {
  id: number;
  personId: number;
  /** Two decimals, e.g. "10.00". */
  amount: string;
  /** yyyy-mm-dd */
  date: string;
  note: string;
  status: ClaimStatus;
  /** The claim's number on the sheet, given when opened ("3", or "P1-2" / "X-1" under period numbering); null while a draft; a voided claim keeps it. */
  number: string | null;
  /** The due fixed when the claim was settled (two decimals); null when not settled, or settled
   *  while its grade had no rate (its due then stays live). */
  due: string | null;
  /** Who opened the claim; null when it was never opened. */
  openedBy: string | null;
  /** True while the claim is bound by its person's latest statement. */
  stated: boolean;
  /** The figure the statement bound it to (two decimals); null when unbound or bound with no rate. */
  statedDue: string | null;
  /** True when the bound figure is the claim's whole due as shown (late charge and floor included):
   *  while bound it shows and totals that figure, its late charge no longer following the sheet's today. */
  statedWhole?: boolean;
  /** The number of the settled claim this correction (a negative amount) corrects; null when it is not a correction. */
  corrects: string | null;
  /** The date its rounding goes by (yyyy-mm-dd): its own date, or a correction's corrected claim's date. */
  roundOn: string;
  /** The claim's due-by (yyyy-mm-dd), fixed when it was created: its date plus the terms in force on
   *  the day it was created (the sheet's today then): its person's own, else their grade's, else the sheet's. It does not move when the terms or its date change. */
  dueBy: string;
  /** Every status the claim has had, oldest first (the DRAFT line written when it was added first). */
  log: ClaimLogEntry[];
  /** The date (yyyy-mm-dd) the claim was last deferred until; null when never deferred. */
  deferredUntil: string | null;
  /** How many proofs the claim carries: one with none cannot be settled or approved while its due
   *  is above the proof threshold in force on its date. */
  proofs: number;
  /** How many of the claim's proofs are photos; the rest are receipts. */
  photoProofs: number;
  /** The number of the claim this one was split off; null unless it was split off another claim. */
  splitFrom: string | null;
  /** Who holds the claim's editor open, locking it for every other user; null when no one does. */
  lockedBy: string | null;
  /** Added while its period was soft-closed. */
  lateEntry: boolean;
  /** The last day (the sheet's today, yyyy-mm-dd) a reminder was written for the claim; null when never reminded. */
  remindedOn: string | null;
  /** The claim's external reference (trimmed), unique on the sheet without regard to case; null when it has none. */
  ref: string | null;
  /** The claim's tags: trimmed, lower-cased, without repeats, sorted; empty when it has none. */
  tags: string[];
  /** The claim's comments, oldest first. */
  comments: ClaimComment[];
  /** The number of the settle batch (a bulk settle) that settled it; null when settled one at a time or never settled. */
  batch: number | null;
  /** The claim's lines, in the order added; empty when it has none. With lines its amount is their total. */
  lines: ClaimLine[];
  /** When it was added (the id it was first added under): a forward-only rate applies only to
   *  claims added after it was saved. */
  added: number;
  /** Whether a steward waived its late charge: a waived claim bears no late charge from then on. */
  waived: boolean;
  /** Whether the claim is held: a held OPEN or PENDING claim, unless a statement binds it, counts in no live total. */
  held: boolean;
  /** The claim's shares held by other people on the sheet, in the order added; empty when none. */
  shares?: ClaimShare[];
  /** The user a steward assigned the claim's review to; null when never assigned. */
  reviewUser?: string | null;
}

/** A share of a claim held by another person: the holder's id and name, and the share (a percent, two decimals). */
export interface ClaimShare {
  personId: number;
  name: string;
  share: string;
}

/** A holder's part of a claim's due of {@code cents}: the due times the share divided by 100,
 *  rounded half to even. */
export function sharePart(s: ClaimShare, cents: number): number {
  const n = cents * toCents(s.share);
  const neg = n < 0;
  const a = Math.abs(n);
  let q = Math.floor(a / 10000);
  const r = a - q * 10000;
  if (r > 5000 || (r === 5000 && q % 2 === 1)) q++;
  return neg ? -q : q;
}

/** The part of a claim's due its own person holds: the due less its holders' parts. */
export function ownPart(c: Claim, cents: number): number {
  let own = cents;
  for (const s of c.shares ?? []) own -= sharePart(s, cents);
  return own;
}

/** A line of a claim: its label, quantity (a whole number, at least 1) and unit amount (two decimals). */
export interface ClaimLine {
  label: string;
  qty: number;
  unit: string;
}

/** A comment on a claim: who wrote it, the sheet's today when it was written (yyyy-mm-dd), and its text. */
export interface ClaimComment {
  by: string;
  on: string;
  text: string;
}

/** One line of a claim's status log. */
export interface ClaimLogEntry {
  status: ClaimStatus;
  /** Who set the status. */
  by: string;
  /** The sheet's today when the status was set (yyyy-mm-dd). */
  on: string;
  /** The claim's due as computed at that moment (two decimals, or "n/a"). */
  due: string;
}

export type ClaimStatus = 'DRAFT' | 'OPEN' | 'PENDING' | 'SETTLED' | 'VOID' | 'DELETED' | 'REVIEW';

/** A status change a claim's buttons ask for. */
export type ClaimAction = 'open' | 'review' | 'settle' | 'resettle' | 'approve' | 'reject' | 'void' | 'delete' | 'restore';

/** True when the claim is OPEN or PENDING: open in every total, overdue and late-charged alike. */
export function isOpen(c: Claim): boolean {
  return c.status === 'OPEN' || c.status === 'PENDING';
}

/** True when the claim is OPEN and deferred until a date after the sheet's today: it then counts in
 *  no total, is not overdue and cannot be settled. A claim a statement binds is not deferred while
 *  bound: it counts and can be settled; the deferral takes effect only once the binding ends,
 *  when it holds the claim (OPEN, PENDING or SETTLED) out of every total until its date. */
export function deferred(c: Claim, today: string | null): boolean {
  return (c.status === 'OPEN' || c.status === 'PENDING' || c.status === 'SETTLED') && !c.stated && c.deferredUntil !== null && today !== null && today < c.deferredUntil;
}

/** Only OPEN, PENDING and SETTLED claims count toward claimed, due-total and every total; a deferred
 *  OPEN claim counts in none, nor does an OPEN or PENDING claim of a person retired on or before the
 *  sheet's today, unless a statement binds it. A hold (the claim's own or its person's) takes a claim
 *  out of no total; holds only matter to pool cuts. */
export function counts(
  c: Claim,
  _holds: ReadonlyMap<number, readonly Hold[]>,
  today: string | null,
  retired: ReadonlyMap<number, string | null> = new Map(),
): boolean {
  if (deferred(c, today)) return false;
  if (c.status === 'SETTLED') return true;
  if (!isOpen(c)) return false;
  if (bound(c)) return true;
  return !retiredOn(retired.get(c.personId), today);
}

/** True when the claim counts toward claimed and the claimed-total: as {@link counts}, but a hold
 *  (the claim's own or its person's) does not take it out; only the due figures leave the totals
 *  while held. */
export function countsClaimed(
  c: Claim,
  today: string | null,
  retired: ReadonlyMap<number, string | null> = new Map(),
): boolean {
  if (deferred(c, today)) return false;
  if (c.status === 'SETTLED') return true;
  if (!isOpen(c)) return false;
  if (bound(c)) return true;
  return !retiredOn(retired.get(c.personId), today);
}

/** The claim's status at the end of the given day (yyyy-mm-dd), as its status log records it: the
 *  last status set on or before that day; null when the claim was added after it. A claim with no
 *  log keeps its status now. */
export function statusAsOf(c: Claim, end: string): ClaimStatus | null {
  if (!c.log || c.log.length === 0) return c.status;
  let status: ClaimStatus | null = null;
  for (const e of c.log) if (e.on <= end) status = e.status;
  return status;
}

/** True when the claim counts in a period ending on {@code end}: by the status it had at the end of
 *  that day (see {@link statusAsOf}), with the live rules for deferred and held claims applied to
 *  the claim as it is now (they leave out only a claim that is OPEN or PENDING now). */
export function countsAsOf(
  c: Claim,
  end: string,
  holds: ReadonlyMap<number, readonly Hold[]>,
  today: string | null,
  retired: ReadonlyMap<number, string | null> = new Map(),
): boolean {
  const status = statusAsOf(c, end);
  if (status !== 'OPEN' && status !== 'PENDING' && status !== 'SETTLED') return false;
  if (deferred(c, today)) return false;
  return !isOpen(c) || counts(c, holds, today, retired);
}

/** True when the claim is bound by its person's latest statement: stated (a PENDING claim is bound
 *  like any other claim that counts, showing and totalling its bound figure). */
export function bound(c: Claim): boolean {
  return c.stated;
}

/** True when the claim is bound to its whole due as shown (see Claim.statedWhole); a settled claim keeps its frozen figure. */
export function boundWhole(c: Claim): boolean {
  const settled = (c.status === 'SETTLED' || c.status === 'VOID') && c.due !== null;
  return !settled && bound(c) && c.statedWhole === true && c.statedDue !== null;
}

export interface ClaimValues {
  amount: string;
  date: string;
  note: string;
  /** The number of the settled claim a correction corrects; blank when not a correction. */
  corrects: string;
  /** The claim's external reference; blank for none. */
  ref: string;
  /** The claim's tags, comma separated; blank for none. */
  tags: string;
}

/** True when the claim is a correction: its amount is negative. */
export function isCorrection(c: Claim): boolean {
  return c.amount.startsWith('-');
}

/** True when the claim is OPEN or PENDING, not deferred, and its due-by (or {@code from}: the due-by
 *  plus its grade's grace, see lateFrom) is before the sheet's today. */
export function overdue(c: Claim, today: string | null, from: string = c.dueBy): boolean {
  return isOpen(c) && today !== null && !deferred(c, today) && from < today;
}

/** A shown amount ("12.34", "-1.50") in whole cents. */
export function toCents(amount: string): number {
  if (amount.startsWith('-')) return -toCents(amount.slice(1));
  const [whole, frac = ''] = amount.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

/** Whole cents as an amount with two decimals. */
export function money(cents: number): string {
  const a = Math.abs(cents);
  return `${cents < 0 ? '-' : ''}${Math.floor(a / 100)}.${String(a % 100).padStart(2, '0')}`;
}

/** The active sheet's claims, newest first; re-read on every sheet load. */
@Injectable({ providedIn: 'root' })
export class Claims {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly reads = inject(SheetReads);
  private readonly people = inject(People);
  private seq = 0;

  readonly list = signal<Claim[]>([]);
  /** Every tag ever used on the sheet's claims, sorted. */
  readonly tagsUsed = signal<string[]>([]);
  /** Bumped each time the list is re-read from the store, so an editor its user holds open can be shown again. */
  readonly loaded = signal(0);

  /** The ids of the claims ticked for a bulk action; cleared on every sheet load. */
  readonly selected = signal<ReadonlySet<number>>(new Set());

  /** The number of the sheet's last settle batch; null when there has been none. */
  readonly lastBatch = computed(() =>
    this.list().reduce<number | null>(
      (n, c) => (c.batch != null && (n === null || c.batch > n) ? c.batch : n),
      this.storedBatch(),
    ),
  );
  /** The sheet's last settle batch as the store last read it: it stays when the claims it settled
   *  have left the sheet. */
  private readonly storedBatch = signal<number | null>(null);

  /** Each person's claims, newest first. */
  readonly byPerson = computed(() => {
    const out = new Map<number, Claim[]>();
    for (const c of this.list()) {
      const l = out.get(c.personId);
      if (l) l.push(c);
      else out.set(c.personId, [c]);
    }
    return out;
  });

  /** Each person's claimed, in cents (OPEN, PENDING and SETTLED claims only, held ones included; corrections left out). */
  readonly claimedCents = computed(() => {
    const out = new Map<number, number>();
    const today = this.session.today();
    for (const c of this.list()) if (!c.corrects && countsClaimed(c, today, this.people.retiredById())) out.set(c.personId, (out.get(c.personId) ?? 0) + toCents(c.amount));
    return out;
  });

  readonly totalCents = computed(() =>
    this.list().reduce((n, c) => (!c.corrects && countsClaimed(c, this.session.today(), this.people.retiredById()) ? n + toCents(c.amount) : n), 0),
  );

  constructor() {
    effect(() => {
      const id = this.session.sheetId();
      this.session.loads();
      void this.reads.track(this.reload(id));
    });
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}`;
  }

  private async reload(sheet: string | null): Promise<void> {
    const seq = ++this.seq;
    this.list.set([]);
    this.tagsUsed.set([]);
    this.storedBatch.set(null);
    this.selected.set(new Set());
    if (!sheet) return;
    try {
      const [claims, tags, batch] = await Promise.all([
        firstValueFrom(this.http.get<Claim[]>(`${this.url(sheet)}/claims`)),
        firstValueFrom(this.http.get<string[]>(`${this.url(sheet)}/tags`)),
        firstValueFrom(this.http.get<{ batch: number | null }>(`${this.url(sheet)}/settle-batch`)),
      ]);
      if (seq === this.seq) {
        this.storedBatch.set(batch.batch);
        this.list.set(claims);
        this.tagsUsed.set(tags);
        this.loaded.update((n) => n + 1);
      }
    } catch {
      /* the list stays empty; the next load tries again */
    }
  }

  async add(personId: number, v: ClaimValues): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.post<Claim>(`${this.url(sheet)}/people/${personId}/claims`, {
        ...v,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => (l.some((x) => x.id === c.id) ? l : [c, ...l]));
      this.useTags(c.tags);
    }
  }

  /** Remember tags as used on the sheet (the store keeps them too). */
  private useTags(tags: readonly string[] | undefined): void {
    if (!tags || tags.every((t) => this.tagsUsed().includes(t))) return;
    this.tagsUsed.update((l) => [...new Set([...l, ...tags])].sort());
  }

  /** Show a claim the server has just added (e.g. by a quick-add) on the sheet it was added to. */
  added(sheet: string, c: Claim): void {
    if (this.session.sheetId() !== sheet) return;
    this.list.update((l) => (l.some((x) => x.id === c.id) ? l : [c, ...l]));
  }

  /** Show the claims a paste went through to: each one updated in place, or listed first when new. */
  pasted(sheet: string, claims: readonly Claim[]): void {
    if (this.session.sheetId() !== sheet) return;
    this.list.update((l) => {
      let next = l;
      for (const c of claims) next = next.some((x) => x.id === c.id) ? next.map((x) => (x.id === c.id ? c : x)) : [c, ...next];
      return next;
    });
  }

  async edit(id: number, v: ClaimValues): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.put<Claim>(`${this.url(sheet)}/claims/${id}`, { ...v, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
      this.useTags(c.tags);
    }
  }

  /** Open a claim's editor: lock the claim for every other user (refused when it cannot be edited). */
  async lock(id: number): Promise<void> {
    await this.lockRequest(id, 'lock');
  }

  /** Cancel a claim's editor: release the lock the signed-in user holds on it. */
  async unlock(id: number): Promise<void> {
    await this.lockRequest(id, 'unlock');
  }

  private async lockRequest(id: number, what: 'lock' | 'unlock'): Promise<void> {
    const sheet = this.requireSheet();
    const user = this.session.user() ?? '';
    if (what === 'unlock') this.list.update((l) => l.map((x) => (x.id === id && x.lockedBy === user ? { ...x, lockedBy: null } : x)));
    const c = await firstValueFrom(this.http.post<Claim>(`${this.url(sheet)}/claims/${id}/${what}`, { user }));
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  async changeStatus(id: number, action: ClaimAction, reason = '', on = ''): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.put<Claim>(`${this.url(sheet)}/claims/${id}/status`, {
        action,
        reason,
        on,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Add one proof of a kind (receipt or photo; blank: a receipt, none chosen) to a claim (not a SETTLED or VOID one). */
  async addProof(id: number, kind = ''): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.post<Claim>(`${this.url(sheet)}/claims/${id}/proofs`, { user: this.session.user() ?? '', kind }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Comment a claim: the comment is kept with the user and the sheet's today. */
  async addComment(id: number, text: string): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.post<Claim>(`${this.url(sheet)}/claims/${id}/comments`, { user: this.session.user() ?? '', text }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Add a line to a DRAFT claim: its amount becomes the total of its lines. */
  async addLine(id: number, line: { label: string; qty: string; unit: string }): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.post<Claim>(`${this.url(sheet)}/claims/${id}/lines`, { user: this.session.user() ?? '', ...line }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Defer an OPEN claim until a date after the sheet's today. */
  async defer(id: number, until: string): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.put<Claim>(`${this.url(sheet)}/claims/${id}/defer`, { until, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** The claim's timeline: the audit lines about it, newest first, as the file holds them. */
  async timeline(id: number): Promise<string[]> {
    const sheet = this.requireSheet();
    return firstValueFrom(this.http.get<string[]>(`${this.url(sheet)}/claims/${id}/timeline`));
  }

  /** Remind an OPEN or PENDING claim (once per sheet-today): it shows the sheet's today as its reminded date. */
  async remind(id: number): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.post<Claim>(`${this.url(sheet)}/claims/${id}/remind`, { user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Share a claim with another person on the sheet at a percent: it then shows the holder. */
  async share(id: number, personId: number, share: string): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.post<Claim>(`${this.url(sheet)}/claims/${id}/shares`, {
        user: this.session.user() ?? '',
        personId: String(personId),
        share,
      }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Hold an OPEN or PENDING claim, or release it when held: it then shows as held or not. */
  async hold(id: number): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.put<Claim>(`${this.url(sheet)}/claims/${id}/hold`, { user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Assign a REVIEW claim's review to a user (a steward only): it then shows the assigned user. */
  async assignReview(id: number, assignee: string): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.put<Claim>(`${this.url(sheet)}/claims/${id}/review-user`, { user: this.session.user() ?? '', assignee }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Waive an OPEN or PENDING claim's late charge (a steward only): it then shows as waived. */
  async waive(id: number): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.post<Claim>(`${this.url(sheet)}/claims/${id}/waive`, { user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Re-date an OPEN or PENDING claim (a steward only). */
  async redate(id: number, date: string): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.put<Claim>(`${this.url(sheet)}/claims/${id}/date`, { date, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Set a DRAFT, OPEN or PENDING claim's due-by directly (a steward only). */
  async setDueBy(id: number, dueBy: string): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.put<Claim>(`${this.url(sheet)}/claims/${id}/due-by`, { dueBy, user: this.session.user() ?? '' }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => l.map((x) => (x.id === c.id ? c : x)));
    }
  }

  /** Split an amount off an OPEN claim: the claim keeps the rest, and the new OPEN claim is listed first. */
  async split(id: number, amount: string): Promise<void> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ original: Claim; claim: Claim }>(`${this.url(sheet)}/claims/${id}/split`, {
        amount,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => [
        r.claim,
        ...l.filter((x) => x.id !== r.claim.id).map((x) => (x.id === r.original.id ? r.original : x)),
      ]);
    }
  }

  /** Part-settle an OPEN claim: split the amount off and settle the new claim at once; it is listed first. */
  async settlePart(id: number, amount: string): Promise<void> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ original: Claim; claim: Claim }>(`${this.url(sheet)}/claims/${id}/settle-part`, {
        amount,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => [
        r.claim,
        ...l.filter((x) => x.id !== r.claim.id).map((x) => (x.id === r.original.id ? r.original : x)),
      ]);
    }
  }

  /** Move a claim to another person; it is listed first under them. */
  async reassign(id: number, personId: number): Promise<void> {
    const sheet = this.requireSheet();
    const c = await firstValueFrom(
      this.http.put<Claim>(`${this.url(sheet)}/claims/${id}/person`, {
        personId,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      this.list.update((l) => [c, ...l.filter((x) => x.id !== c.id)]);
    }
  }

  /** Tick or untick a claim for a bulk action. */
  select(id: number, on: boolean): void {
    this.selected.update((s) => {
      const next = new Set(s);
      if (on) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  /** Open the ticked claims together, in list order; how many were opened and refused. */
  async bulkOpen(): Promise<{ opened: number; refused: number }> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ opened: number; refused: number; claims: Claim[] }>(`${this.url(sheet)}/claims/open`, {
        claimIds: [...this.selected()],
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      const byId = new Map(r.claims.map((c) => [c.id, c]));
      this.list.update((l) => l.map((x) => byId.get(x.id) ?? x));
      this.selected.set(new Set());
    }
    return { opened: r.opened, refused: r.refused };
  }

  /** Settle the ticked claims together, in list order, by the signed-in user; how many were settled
   *  (a claim gone PENDING included) and refused. */
  async bulkSettle(): Promise<{ settled: number; refused: number }> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ settled: number; refused: number; claims: Claim[] }>(`${this.url(sheet)}/claims/settle`, {
        claimIds: [...this.selected()],
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      const byId = new Map(r.claims.map((c) => [c.id, c]));
      this.list.update((l) => l.map((x) => byId.get(x.id) ?? x));
      this.selected.set(new Set());
    }
    return { settled: r.settled, refused: r.refused };
  }

  /** Void the ticked claims together, in list order, by the signed-in user, each as the row's void with
   *  the one reason (blank for none); how many were voided and refused. */
  async bulkVoid(reason: string): Promise<{ voided: number; refused: number }> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ voided: number; refused: number; claims: Claim[] }>(`${this.url(sheet)}/claims/void`, {
        claimIds: [...this.selected()],
        reason,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      const byId = new Map(r.claims.map((c) => [c.id, c]));
      this.list.update((l) => l.map((x) => byId.get(x.id) ?? x));
      this.selected.set(new Set());
    }
    return { voided: r.voided, refused: r.refused };
  }

  /** Move the ticked claims to one person together, in list order, by the signed-in user; how many
   *  were moved and refused. Each moved claim is listed first under its new person. */
  async bulkReassign(personId: number): Promise<{ reassigned: number; refused: number }> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ reassigned: number; refused: number; claims: Claim[] }>(`${this.url(sheet)}/claims/reassign`, {
        claimIds: [...this.selected()],
        personId,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      const moved = new Set(r.claims.map((c) => c.id));
      this.list.update((l) => [...[...r.claims].reverse(), ...l.filter((x) => !moved.has(x.id))]);
      this.selected.set(new Set());
    }
    return { reassigned: r.reassigned, refused: r.refused };
  }

  /** Re-date the ticked claims to one date together, in list order, by the signed-in user; how many
   *  were re-dated and refused. */
  async bulkRedate(date: string): Promise<{ redated: number; refused: number }> {
    const sheet = this.requireSheet();
    const r = await firstValueFrom(
      this.http.post<{ redated: number; refused: number; claims: Claim[] }>(`${this.url(sheet)}/claims/redate`, {
        claimIds: [...this.selected()],
        date,
        user: this.session.user() ?? '',
      }),
    );
    if (this.session.sheetId() === sheet) {
      const byId = new Map(r.claims.map((c) => [c.id, c]));
      this.list.update((l) => l.map((x) => byId.get(x.id) ?? x));
      this.selected.set(new Set());
    }
    return { redated: r.redated, refused: r.refused };
  }

  /** Replace a person's claims with those the server now holds for them. */
  /** Re-read the sheet's claims without clearing the list first. */
  async refetch(sheet: string): Promise<void> {
    const seq = ++this.seq;
    const [claims, batch] = await Promise.all([
      firstValueFrom(this.http.get<Claim[]>(`${this.url(sheet)}/claims`)),
      firstValueFrom(this.http.get<{ batch: number | null }>(`${this.url(sheet)}/settle-batch`)),
    ]);
    if (seq === this.seq && this.session.sheetId() === sheet) {
      this.storedBatch.set(batch.batch);
      this.list.set(claims);
      this.loaded.update((n) => n + 1);
    }
  }

  replacePerson(sheet: string, personId: number, claims: Claim[]): void {
    if (this.session.sheetId() !== sheet) return;
    const byId = new Map(claims.map((c) => [c.id, c]));
    this.list.update((l) => l.map((x) => (x.personId === personId ? (byId.get(x.id) ?? x) : x)));
  }

  private requireSheet(): string {
    const sheet = this.session.sheetId();
    if (!sheet) throw new Error('No sheet loaded.');
    return sheet;
  }
}

/** True when a person retired from {@code retiredFrom} (yyyy-mm-dd; null or undefined when not
 *  retired) is retired on the sheet's {@code today}: today is on or after the date. */
export function retiredOn(retiredFrom: string | null | undefined, today: string | null): boolean {
  return !!retiredFrom && today !== null && today >= retiredFrom;
}
