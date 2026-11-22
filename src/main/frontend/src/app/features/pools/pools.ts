import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { Person, heldOn } from '../../core/people.service';
import { formatCents, toCents } from '../../core/claims.service';
import { Pool, PoolMember, PoolsService, memberKey, memberOn } from '../../core/pools.service';
import { SettingsService } from '../../core/settings.service';
import { StoreReads } from '../../core/reads';
import { PeriodsService } from '../../core/periods.service';
import { PoolRow } from './pool-row';

/** A CSV value: wrapped in double quotes (inner quotes doubled) when it holds a comma, quote or line break. */
function csvField(value: string): string {
  return /[",\r\n]/.test(value) ? '"' + value.replace(/"/g, '""') + '"' : value;
}

/**
 * The pools as CSV: a header, then one line per member, pools and members in the order added, a pool member as
 * pool:<name>, its share, and its cut as shown (empty when none).
 */
export function poolsCsv(views: readonly PoolView[]): string {
  const lines = ['pool,member,share,cut'];
  for (const v of views) {
    for (const m of v.pool.members) {
      const member = m.pool ? `pool:${m.pool}` : m.name;
      lines.push([v.pool.name, member, m.share, v.cuts[memberKey(m)] ?? ''].map(csvField).join(','));
    }
  }
  return lines.map((l) => l + '\n').join('');
}

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

/** A pool as shown: each member's share, the total (a retired member's share counts as given) and whether it is 100.00. */
export interface PoolView {
  pool: Pool;
  total: string;
  balanced: boolean;
  /**
   * Each member's cut of the pool's pot, by member key (a person's id, or pool-<name>); empty when the pool is
   * unbalanced or has no pot. A pool that is a member of another has the cut it gets there as its pot; a pool that is
   * a member of none has the sheet's pot.
   */
  cuts: Record<string, string>;
  /**
   * For every period of the sheet, in order: each member's cut as it stood at the end of the period (by member key),
   * for an open period whose to-date is on or before the sheet's today; for a closed or soft-closed period, the cuts
   * fixed when it was closed; empty when there was none.
   */
  periodCuts?: { period: string; cuts: Record<string, string> }[];
}

/** pot * share / divisor, rounded half to even, in whole cents. */
function cutCents(potCents: number, shareHundredths: number, divisor: number): bigint {
  const d = BigInt(divisor);
  const n = BigInt(potCents) * BigInt(shareHundredths);
  const q = n / d;
  const r = n % d;
  if (r * 2n > d || (r * 2n === d && q % 2n === 1n)) return q + 1n;
  return q;
}

/**
 * The pot cut among the members with a cut in a balanced pool: a retired member, or a person on a hold in force on
 * the sheet's today, is left out and cuts 0.00 (their share spread over the others in proportion to their shares); each other member the pot times their share / the shares of the members with a cut,
 * half to even; what is left over (the pot less the cuts) goes to the smallest non-zero cut, the latest added on a
 * tie (a member with no cut gets none; when no cut is non-zero it goes to the last member with a share), so the cuts
 * total the pot (all 0.00 when no member has a cut).
 */
function cuts(members: readonly PoolMember[], hasNoCut: (m: PoolMember) => boolean, potCents: number): Map<string, bigint> {
  const result = new Map<string, bigint>();
  let divisor = 0;
  for (const m of members) if (!hasNoCut(m)) divisor += toCents(m.share);
  let total = 0n;
  let smallest: PoolMember | null = null;
  let lastWithShare: PoolMember | null = null;
  for (const m of members) {
    if (divisor <= 0 || hasNoCut(m)) {
      result.set(memberKey(m), 0n);
      continue;
    }
    const share = toCents(m.share);
    const cut = cutCents(potCents, share, divisor);
    result.set(memberKey(m), cut);
    total += cut;
    if (share > 0) lastWithShare = m;
    if (cut > 0n && (!smallest || cut <= result.get(memberKey(smallest))!)) smallest = m;
  }
  const to = smallest ?? lastWithShare;
  if (to) result.set(memberKey(to), (result.get(memberKey(to)) ?? 0n) + BigInt(potCents) - total);
  return result;
}

/**
 * Each pool with its total: a member whose dates do not include today is left out (no share, no cut); a member
 * retired now (as the people list says, else as the store read it) counts its share in the total but has no cut, its
 * share spread over the others; a pool whose every member is retired shows no cuts; a pool member is never retired. Cuts flow down: a pool that is a member of none shares out the sheet's pot, and a
 * member pool shares out its cut in the pool above (none when that pool has no cuts).
 */
export function poolViews(
  pools: readonly Pool[],
  people: readonly Person[],
  sheetPot: string | null | undefined,
  today: string,
): PoolView[] {
  const retired = new Map(people.map((p) => [p.id, p.retired]));
  const isRetired = (m: PoolMember) => !m.pool && (retired.get(m.personId) ?? m.retired);
  const heldToday = new Set(people.filter((p) => today !== '' && heldOn(p, today)).map((p) => p.id));
  const hasNoCut = (m: PoolMember) => isRetired(m) || (!m.pool && heldToday.has(m.personId));
  // A member whose dates do not include today is left out entirely: no share in the total, no cut. A pool that is
  // such a member still has its parent, so it gets no pot.
  const parent = new Map<string, string>();
  for (const p of pools) for (const m of p.members) if (m.pool) parent.set(m.pool, p.name);
  const current = pools.map((p) => ({ ...p, members: p.members.filter((m) => memberOn(m, today)) }));
  const byName = new Map(current.map((p) => [p.name, p]));
  const totals = new Map<string, number>();
  for (const p of current) {
    let cents = 0;
    for (const m of p.members) cents += toCents(m.share);
    totals.set(p.name, cents);
  }
  const cutsOf = new Map<string, Map<string, bigint> | null>();
  const visiting = new Set<string>();
  const cutsFor = (name: string): Map<string, bigint> | null => {
    if (cutsOf.has(name)) return cutsOf.get(name)!;
    if (visiting.has(name)) return null;
    visiting.add(name);
    const pool = byName.get(name)!;
    let pot: number | null = null;
    const above = parent.get(name);
    if (above === undefined) {
      pot = sheetPot ? toCents(sheetPot) : null;
    } else if (byName.has(above)) {
      const c = cutsFor(above)?.get(`pool-${name}`);
      pot = c === undefined ? null : Number(c);
    }
    const allRetired = pool.members.length > 0 && pool.members.every(isRetired);
    const result = pot !== null && totals.get(name) === 10000 && !allRetired ? cuts(pool.members, hasNoCut, pot) : null;
    visiting.delete(name);
    cutsOf.set(name, result);
    return result;
  };
  return pools.map((pool) => {
    const cents = totals.get(pool.name) ?? 0;
    const shown: Record<string, string> = {};
    for (const [k, c] of cutsFor(pool.name) ?? []) shown[k] = formatCents(Number(c));
    return { pool, total: formatCents(cents), balanced: cents === 10000, cuts: shown };
  });
}

// The sheet's pools: a form to add one, and each pool with its members, total share and whether it is balanced.
@Component({
  selector: 'app-pools',
  imports: [PoolRow],
  template: `
    <section aria-labelledby="pool-heading">
      <h2 id="pool-heading">Pools</h2>
      <form (submit)="add($event)" aria-labelledby="pool-heading">
        <label for="pool-form-name">Pool name</label>
        <input id="pool-form-name" data-testid="pool-form-name" [value]="name()"
          (input)="name.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="pool-form-submit">Add pool</button>
        @if (error(); as err) {
          <p role="alert" data-testid="pool-form-error">{{ err }}</p>
        }
      </form>
      <button type="button" data-testid="export-pools" (click)="exportCsv()">Export pools (CSV)</button>
      @for (v of views(); track v.pool.name) {
        <app-pool-row [view]="v" [people]="people()" [poolNames]="poolNames()" />
      }
    </section>
  `,
})
export class Pools {
  private readonly sheets = inject(SheetService);
  protected readonly service = inject(PoolsService);
  private readonly session = inject(Session);
  private readonly settings = inject(SettingsService);
  private readonly reads = inject(StoreReads);

  /** The sheet's people, to choose members from and to know who is retired now. */
  readonly people = input<Person[]>([]);

  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  private busy = false;

  /** The sheet's pools that can be a member of another (a crew cannot). */
  protected readonly poolNames = computed(() => this.service.pools().filter((p) => !p.crew).map((p) => p.name));

  private readonly periods = inject(PeriodsService);

  /** Each pool's cuts at the end of each period ended by the sheet's today: by period name, by pool name. */
  private readonly history = signal<Record<string, Record<string, Record<string, string>>>>({});
  private historySeq = 0;

  /** Each pool as shown (see {@link poolViews}), with its members' cuts at the end of each ended period. */
  protected readonly views = computed<PoolView[]>(() => {
    const history = this.history();
    const periods = this.periods.periods();
    return poolViews(this.service.pools(), this.people(), this.settings.pot(), this.sheets.current()?.today ?? '').map(
      (v) => ({
        ...v,
        periodCuts: periods.map((p) => ({
          period: p.name,
          // a closed or soft-closed period shows the cuts fixed then; an open one, its cuts at the end of its last day
          cuts: p.closed || p.soft ? (p.poolCuts?.[v.pool.name] ?? {}) : (history[p.name]?.[v.pool.name] ?? {}),
        })),
      }),
    );
  });

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      if (sheet) {
        this.service.reload(sheet.id).catch(() => this.error.set('The pools could not be loaded.'));
      }
    });
    // Re-read the cuts at the end of each ended period whenever what the screen shows changes (a change made today
    // can move the cut of a period ending today).
    effect(() => {
      const sheet = this.sheets.current();
      const pools = this.service.pools();
      this.people();
      this.settings.pot();
      const ended = this.periods.periods().filter((p) => sheet && p.to <= sheet.today && !p.closed && !p.soft);
      const seq = ++this.historySeq;
      untracked(() => {
        if (!sheet || pools.length === 0 || ended.length === 0) {
          this.history.set({});
          return;
        }
        setTimeout(async () => {
          // after the screen's own reads, so the history never holds them up
          await this.reads.idle();
          if (seq === this.historySeq) void this.loadHistory(seq, sheet.id, ended.map((p) => ({ name: p.name, to: p.to })));
        }, 50);
      });
    });
  }

  private async loadHistory(seq: number, sheetId: string, ended: { name: string; to: string }[]): Promise<void> {
    try {
      const out: Record<string, Record<string, Record<string, string>>> = {};
      const dates = [...new Set(ended.map((p) => p.to))];
      const read = await Promise.all(dates.map((d) => this.service.asOf(sheetId, d)));
      const byDate = new Map(dates.map((d, i) => [d, read[i]]));
      for (const p of ended) {
        const then = byDate.get(p.to)!;
        const byPool: Record<string, Record<string, string>> = {};
        for (const v of poolViews(then.pools, then.people, then.pot, p.to)) byPool[v.pool.name] = v.cuts;
        out[p.name] = byPool;
      }
      if (seq === this.historySeq) this.history.set(out);
    } catch {
      if (seq === this.historySeq) this.history.set({});
    }
  }

  /** Download the pools as a CSV file (see {@link poolsCsv}), once the screen's reads (as of its date) are in. */
  protected async exportCsv(): Promise<void> {
    await this.reads.idle();
    const blob = new Blob([poolsCsv(this.views())], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'pools.csv';
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name().trim();
    if (!name) {
      this.error.set('A pool needs a name.');
      return;
    }
    if (this.service.pools().some((p) => p.name === name)) {
      this.error.set(`There is already a pool ${name}.`);
      return;
    }
    this.busy = true;
    try {
      await this.service.add(sheet.id, user, name);
      this.name.set('');
    } catch (e) {
      this.error.set(messageOf(e) ?? 'The pool could not be added.');
    } finally {
      this.busy = false;
    }
  }
}
