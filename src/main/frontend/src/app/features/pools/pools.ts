import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, DOCUMENT, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/**
 * A person as the pools need them: a retired person (any retirement date) is left out of a pool's cuts,
 * their share spread over the other members; their share still counts toward the pool's total.
 */
export interface PoolPerson {
  id: number;
  name: string;
  retiredFrom: string | null;
  /** The person's holds (inclusive; to null: open-ended): one in force on the sheet's today pauses their cuts. */
  holds?: { from: string; to: string | null }[];
}

/** Whether one of the person's holds includes the date. */
function heldOn(p: PoolPerson | undefined, date: string | null): boolean {
  return date !== null && (p?.holds ?? []).some((h) => date >= h.from && (h.to === null || date <= h.to));
}

/** A member: a person (personId) or another pool (poolId), with the dates of the membership (null: open-ended). */
interface PoolMember {
  personId: number | null;
  poolId: number | null;
  share: string;
  from?: string | null;
  to?: string | null;
}

/** Whether the membership's dates (inclusive) include the date (no date: always). */
function memberOn(m: PoolMember, date: string | null): boolean {
  if (date === null) return true;
  return (m.from == null || date >= m.from) && (m.to == null || date <= m.to);
}

/** A pool; a crew is also a pool (crew true): its lead and members at equal shares, added to through the crew. */
interface Pool {
  id: number;
  name: string;
  members: PoolMember[];
  crew?: boolean;
}

/**
 * A period whose to-date is on or before the sheet's today, with the pools, people and pot as at its end;
 * a closed or soft-closed period (whatever its to-date) with them as they stood when it was closed.
 */
interface CutHistory {
  period: string;
  to: string;
  pot: string | null;
  pools: Pool[];
  people: PoolPerson[];
}

interface PoolView {
  pool: Pool;
  /** Each member's cut is '' when the pool is unbalanced, it has no pot, or every member is retired. */
  members: { key: string; name: string; share: string; retired: boolean; cut: string }[];
  /** Each person member's cut in cents (only those with a cut shown), by person id. */
  personCuts: { personId: number; cents: number }[];
  total: string;
  balanced: boolean;
}

function cents(share: string): number {
  const [whole, frac = ''] = share.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

function centsText(c: number): string {
  return `${Math.floor(c / 100)}.${String(c % 100).padStart(2, '0')}`;
}

/** a / b rounded half to even (b > 0, a >= 0). */
function divHalfEven(a: bigint, b: bigint): bigint {
  const q = a / b;
  const r2 = (a % b) * 2n;
  return r2 > b || (r2 === b && q % 2n === 1n) ? q + 1n : q;
}

/**
 * Each member's cut in cents. A member without a cut (retired, or held on the sheet's today) gets 0;
 * each member with a cut gets the pot times their share / the shares of the members with a cut, added
 * up, rounded half to even. The remainder (the pot minus the cuts) goes to the member with the smallest
 * non-zero cut, the latest added on a tie; when no member has a non-zero cut it goes to the last member
 * with a share (and a cut), so the cuts total the pot (all 0 when none has a cut).
 */
function cuts(potCents: number, members: { share: number; excluded: boolean }[]): number[] {
  const base = members.reduce((a, m) => (m.excluded ? a : a + m.share), 0);
  const out = members.map((m) =>
    m.excluded || base <= 0 ? 0 : Number(divHalfEven(BigInt(potCents) * BigInt(m.share), BigInt(base))),
  );
  if (base <= 0) return out;
  let target = -1;
  out.forEach((c, i) => {
    if (!members[i].excluded && c > 0 && (target < 0 || c <= out[target])) target = i;
  });
  if (target < 0) {
    members.forEach((m, i) => {
      if (!m.excluded && m.share > 0) target = i;
    });
  }
  if (target >= 0) out[target] += potCents - out.reduce((a, b) => a + b, 0);
  return out;
}

function moneyText(c: number): string {
  return c < 0 ? `-${centsText(-c)}` : centsText(c);
}

function csvField(v: string): string {
  return /[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
}

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

/**
 * Each pool's view on a day (the sheet's today), from the pools, the people and the pot. A pool that is a
 * member of none has the sheet's pot; a pool that is a member of another has its cut there as its pot
 * (none when the pool above is unbalanced or has no pot).
 */
function buildViews(pools: Pool[], peopleList: PoolPerson[], sheetPot: string | null, today: string | null): PoolView[] {
  const people = new Map(peopleList.map((p) => [p.id, p]));
  const byId = new Map(pools.map((p) => [p.id, p]));
  const views = new Map<number, PoolView>();
  const build = (pool: Pool, pot: number | null): void => {
    let total = 0;
    // A member whose dates do not include today is left out entirely: no share counted, no cut.
    const members = pool.members.map((m) => {
      const outside = !memberOn(m, today);
      if (m.poolId !== null) {
        const sub = byId.get(m.poolId);
        if (!outside) total += cents(m.share);
        return { key: 'pool-' + (sub?.name ?? ''), poolId: m.poolId, name: 'pool:' + (sub?.name ?? ''), share: m.share, retired: false, held: false, outside, cut: '' };
      }
      const p = m.personId === null ? undefined : people.get(m.personId);
      const retired = p !== undefined && p.retiredFrom !== null;
      if (!outside) total += cents(m.share);
      return { key: '' + m.personId, poolId: null, name: p?.name ?? '', share: m.share, retired, held: heldOn(p, today), outside, cut: '' };
    });
    const balanced = total === 10000;
    // A pool whose every member (in its dates) is retired shows no cuts.
    const inside = members.filter((m) => !m.outside);
    const allRetired = inside.length > 0 && inside.every((m) => m.retired);
    let c: number[] | null = null;
    const personCuts: { personId: number; cents: number }[] = [];
    if (balanced && pot !== null && !allRetired) {
      c = cuts(pot, members.map((m) => ({ share: cents(m.share), excluded: m.retired || m.held || m.outside })));
      members.forEach((m, i) => (m.cut = m.outside ? '' : moneyText(c![i])));
      pool.members.forEach((m, i) => {
        if (m.personId !== null && !members[i].outside) personCuts.push({ personId: m.personId, cents: c![i] });
      });
    }
    views.set(pool.id, {
      pool,
      members: members.map(({ key, name, share, retired, cut }) => ({ key, name, share, retired, cut })),
      personCuts,
      total: centsText(total),
      balanced,
    });
    members.forEach((m, i) => {
      const sub = m.poolId === null ? undefined : byId.get(m.poolId);
      if (sub !== undefined && !views.has(sub.id)) build(sub, c === null || m.outside ? null : c[i]);
    });
  };
  const inner = new Set(pools.flatMap((p) => p.members.map((m) => m.poolId).filter((id) => id !== null)));
  const top = sheetPot !== null && sheetPot !== '' ? cents(sheetPot) : null;
  for (const pool of pools) if (!inner.has(pool.id)) build(pool, top);
  // Anything not reached (never expected: the store refuses cycles) shows without cuts.
  for (const pool of pools) if (!views.has(pool.id)) build(pool, null);
  return pools.map((p) => views.get(p.id)!);
}

// The sheet's pools: each has members (people with a share percent); balanced when the shares total 100.00.
// Each crew is also a pool, listed after the pools added here.
@Component({
  selector: 'app-pools',
  template: `
    <section aria-labelledby="pools-heading">
      <h2 id="pools-heading">Pools</h2>
      <form aria-label="Add a pool" (submit)="submit($event)">
        <label for="pool-form-name">Pool name</label>
        <input id="pool-form-name" data-testid="pool-form-name" [value]="name()"
          (input)="name.set(inputValue($event)); error.set(null)" />
        <button type="submit" data-testid="pool-form-submit" [disabled]="busy()">Add pool</button>
        @if (error(); as err) {
          <p role="alert" data-testid="pool-form-error">{{ err }}</p>
        }
      </form>
      <button type="button" data-testid="export-pools" (click)="exportCsv()">Export pools (CSV)</button>
      <ul aria-label="Pools">
        @for (v of views(); track v.pool.id) {
          <li [attr.data-testid]="'pool-row-' + v.pool.name">
            <strong>{{ v.pool.name }}</strong>
            — total share <span data-testid="pool-total-share">{{ v.total }}</span>
            — balanced <span data-testid="pool-balanced">{{ v.balanced ? 'yes' : 'no' }}</span>
            <ul [attr.aria-label]="'Members of ' + v.pool.name">
              @for (m of v.members; track m.key) {
                <li [attr.data-testid]="'pool-member-' + v.pool.name + '-' + m.key">
                  {{ m.name }}: <span data-testid="pool-share">{{ m.share }}</span>%
                  — cut <span data-testid="pool-cut">{{ m.cut }}</span>
                  @if (m.retired) { (retired) }
                  @for (h of history(); track h.period) {
                    — {{ h.period }} cut <span [attr.data-testid]="'pool-cut-' + h.period">{{ h.cuts.get(v.pool.id)?.get(m.key) ?? '' }}</span>
                  }
                </li>
              }
            </ul>
            @if (v.pool.crew) {
              <p>Crew {{ v.pool.name }}: its lead and members at equal shares (add members through the crew).</p>
            } @else {
              <label [attr.for]="'pool-member-select-' + v.pool.id">Member</label>
              <select [id]="'pool-member-select-' + v.pool.id" data-testid="pool-member-select"
                (change)="setChoice(v.pool.id, inputValue($event))">
                <option value="" [selected]="(choices().get(v.pool.id) ?? '') === ''">Choose a person or pool</option>
                @for (p of people(); track p.id) {
                  <option [value]="p.id" [selected]="choices().get(v.pool.id) === '' + p.id">{{ p.name }}</option>
                }
                @for (o of memberPools(); track o.id) {
                  <option [value]="'pool:' + o.id" [selected]="choices().get(v.pool.id) === 'pool:' + o.id">pool:{{ o.name }}</option>
                }
              </select>
              <label [attr.for]="'pool-member-share-' + v.pool.id">Share %</label>
              <input [id]="'pool-member-share-' + v.pool.id" data-testid="pool-member-share"
                [value]="shares().get(v.pool.id) ?? ''" (input)="setShare(v.pool.id, inputValue($event))" />
              <button type="button" data-testid="pool-member-add" [disabled]="adding() === v.pool.id"
                (click)="addMember(v.pool)">Add member</button>
              <label [attr.for]="'pool-member-from-' + v.pool.id">From (optional)</label>
              <input [id]="'pool-member-from-' + v.pool.id" data-testid="pool-member-from" placeholder="yyyy-mm-dd"
                [value]="froms().get(v.pool.id) ?? ''" (input)="setFrom(v.pool.id, inputValue($event))" />
              <label [attr.for]="'pool-member-to-' + v.pool.id">To (optional)</label>
              <input [id]="'pool-member-to-' + v.pool.id" data-testid="pool-member-to" placeholder="yyyy-mm-dd"
                [value]="tos().get(v.pool.id) ?? ''" (input)="setTo(v.pool.id, inputValue($event))" />
              @if (memberError(); as err) {
                @if (err.id === v.pool.id) {
                  <p role="alert" data-testid="pool-error">{{ err.message }}</p>
                }
              }
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class Pools {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly document = inject(DOCUMENT);
  /** The people on the sheet (retired ones too). */
  readonly people = input<PoolPerson[]>([]);

  protected readonly pools = signal<Pool[]>([]);
  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  /** The person chosen on each pool's row, by pool id (blank: none). */
  protected readonly choices = signal<Map<number, string>>(new Map());
  /** The share typed on each pool's row, by pool id. */
  protected readonly shares = signal<Map<number, string>>(new Map());
  /** The from-date typed on each pool's row, by pool id (blank: none). */
  protected readonly froms = signal<Map<number, string>>(new Map());
  /** The to-date typed on each pool's row, by pool id (blank: none). */
  protected readonly tos = signal<Map<number, string>>(new Map());
  /** The pool a member is being added to. */
  protected readonly adding = signal<number | null>(null);
  /** The refusal of the last member added to a pool, shown on that pool's row. */
  protected readonly memberError = signal<{ id: number; message: string } | null>(null);
  private fetches = 0;
  /** The cut history as read: each ended period with the pools, people and pot as they stood at its end. */
  protected readonly cutHistory = signal<CutHistory[]>([]);
  private historyFetches = 0;
  /** The pools that may be chosen as a member of another (not a crew's pool). */
  protected readonly memberPools = computed(() => this.pools().filter((p) => !p.crew));

  /**
   * Each pool's view. A pool that is a member of none has the sheet's pot; a pool that is a member of
   * another has its cut there as its pot (none when the pool above is unbalanced or has no pot).
   */
  /** Each pool's view on the sheet's today. */
  protected readonly views = computed<PoolView[]>(() =>
    buildViews(this.pools(), this.people(), this.session.pot(), this.session.today()),
  );

  /**
   * For every period whose to-date is on or before the sheet's today (earliest first), its name and each
   * member's cut as it stood at the end of it (as fixed when it was closed, for a closed or soft-closed
   * period), by pool id then member key ('' when there was none).
   */
  protected readonly history = computed<{ period: string; cuts: Map<number, Map<string, string>> }[]>(() =>
    this.cutHistory().map((h) => {
      const cuts = new Map<number, Map<string, string>>();
      for (const v of buildViews(h.pools ?? [], h.people ?? [], h.pot, h.to)) {
        cuts.set(v.pool.id, new Map(v.members.map((m) => [m.key, m.cut])));
      }
      return { period: h.period, cuts };
    }),
  );

  /**
   * Each person's cut total in cents, by person id: their cuts across every pool they are a member of
   * (a pool showing no cuts adds nothing).
   */
  readonly personCutTotals = computed<Map<number, number>>(() => {
    const totals = new Map<number, number>();
    for (const v of this.views()) {
      for (const pc of v.personCuts) totals.set(pc.personId, (totals.get(pc.personId) ?? 0) + pc.cents);
    }
    return totals;
  });

  constructor() {
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.pools.set([]);
        this.cutHistory.set([]);
        this.memberError.set(null);
        if (sheet !== null) void this.session.track(this.fetch(sheet));
      });
    });
    // A new today (or as-of date) changes which periods have ended: re-read the cut history.
    effect(() => {
      this.session.today();
      untracked(() => {
        const sheet = this.session.sheet();
        if (sheet !== null) void this.session.track(this.fetchHistory(sheet));
      });
    });
    // Re-read the members when the people change (a merge moves a person's memberships to another).
    effect(() => {
      this.people();
      untracked(() => {
        const sheet = this.session.sheet();
        if (sheet !== null) void this.session.track(this.fetch(sheet));
      });
    });
  }

  /** Re-read the pools (a crew, also a pool, was added or changed). */
  reload(): void {
    const sheet = this.session.sheet();
    if (sheet !== null) void this.session.track(this.fetch(sheet));
  }

  private url(sheet: string): string {
    return `/api/sheets/${encodeURIComponent(sheet)}/pools`;
  }

  private async fetch(sheet: string): Promise<void> {
    const n = ++this.fetches;
    try {
      const res = await firstValueFrom(this.http.get<Pool[]>(this.url(sheet)));
      if (n === this.fetches && this.session.sheet() === sheet) this.pools.set(res ?? []);
    } catch {
      // stays as it is; the next load re-reads it
    }
    await this.fetchHistory(sheet);
  }

  private async fetchHistory(sheet: string): Promise<void> {
    const n = ++this.historyFetches;
    try {
      const res = await firstValueFrom(
        this.http.get<CutHistory[]>(`/api/sheets/${encodeURIComponent(sheet)}/cut-history`),
      );
      if (n === this.historyFetches && this.session.sheet() === sheet) this.cutHistory.set(res ?? []);
    } catch {
      // stays as it is; the next load re-reads it
    }
  }

  /**
   * Download the pools as CSV: a header line, then one line per member, pools in the order added and
   * each pool's members in the order added, a pool member as pool:<name>, the cut as shown (empty when none).
   */
  protected async exportCsv(): Promise<void> {
    // Wait for the sheet's reads, so the export carries the figures now in force (the as-of figures while set, else the preview figures while a preview date is set).
    await this.session.settled();
    const lines = [['pool', 'member', 'share', 'cut']];
    for (const v of this.views()) {
      for (const m of v.members) lines.push([v.pool.name, m.name, m.share, m.cut]);
    }
    const text = lines.map((l) => l.map(csvField).join(',') + '\n').join('');
    const url = URL.createObjectURL(new Blob([text], { type: 'text/csv;charset=utf-8' }));
    const a = this.document.createElement('a');
    a.href = url;
    a.download = `pools-${this.session.sheet() ?? 'sheet'}.csv`;
    this.document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected setChoice(poolId: number, value: string): void {
    this.choices.update((m) => new Map(m).set(poolId, value));
    if (this.memberError()?.id === poolId) this.memberError.set(null);
  }

  protected setShare(poolId: number, value: string): void {
    this.shares.update((m) => new Map(m).set(poolId, value));
    if (this.memberError()?.id === poolId) this.memberError.set(null);
  }

  protected setFrom(poolId: number, value: string): void {
    this.froms.update((m) => new Map(m).set(poolId, value));
    if (this.memberError()?.id === poolId) this.memberError.set(null);
  }

  protected setTo(poolId: number, value: string): void {
    this.tos.update((m) => new Map(m).set(poolId, value));
    if (this.memberError()?.id === poolId) this.memberError.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name().trim();
    if (name === '') {
      this.error.set('Enter a pool name.');
      return;
    }
    this.busy.set(true);
    try {
      const res = await firstValueFrom(this.http.post<Pool[]>(this.url(sheet), { by, name }));
      this.fetches++;
      if (this.session.sheet() === sheet) this.pools.set(res ?? []);
      this.name.set('');
    } catch (err) {
      this.error.set(errorText(err, 'The pool could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }

  protected async addMember(pool: Pool): Promise<void> {
    if (this.adding() !== null) return;
    this.memberError.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.memberError.set({ id: pool.id, message: 'Load a sheet first.' });
      return;
    }
    const choice = this.choices().get(pool.id) ?? '';
    if (choice === '') {
      this.memberError.set({ id: pool.id, message: 'Choose a person or pool.' });
      return;
    }
    const share = (this.shares().get(pool.id) ?? '').trim();
    const from = (this.froms().get(pool.id) ?? '').trim();
    const to = (this.tos().get(pool.id) ?? '').trim();
    this.adding.set(pool.id);
    try {
      const res = await firstValueFrom(
        this.http.post<Pool[]>(`${this.url(sheet)}/${pool.id}/members`, choice.startsWith('pool:')
          ? { by, poolId: Number(choice.slice(5)), share, from, to }
          : { by, personId: Number(choice), share, from, to }),
      );
      this.fetches++;
      if (this.session.sheet() === sheet) this.pools.set(res ?? []);
      void this.session.track(this.fetchHistory(sheet));
      this.shares.update((m) => new Map(m).set(pool.id, ''));
      this.choices.update((m) => new Map(m).set(pool.id, ''));
      this.froms.update((m) => new Map(m).set(pool.id, ''));
      this.tos.update((m) => new Map(m).set(pool.id, ''));
    } catch (err) {
      this.memberError.set({ id: pool.id, message: errorText(err, 'The member could not be added.') });
    } finally {
      this.adding.set(null);
    }
  }
}
