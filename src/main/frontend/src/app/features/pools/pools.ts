import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { csvField, downloadCsv } from '../../core/csv';
import { PEOPLE_READ, Person } from '../people/people-api';
import { SETTINGS_READ } from '../settings/settings-api';
import { POOLS_READ, Pool, PoolMember, PoolsApi, memberKey } from './pools-api';
import { formatCents, heldOnIds, inDates, poolCuts, toHundredths, totalShareOf } from './pool-cuts';
import { validFrom } from '../rates/rates-api';

const SHARE = /^\d{1,3}(\.\d{1,2})?$/;

function formatHundredths(n: number): string {
  return `${Math.floor(n / 100)}.${String(n % 100).padStart(2, '0')}`;
}

/** The entry on a pool's row for adding a member. */
interface Draft {
  member: string;
  share: string;
  from: string;
  to: string;
}

interface PoolView {
  pool: Pool;
  total: string;
  balanced: boolean;
  /**
   * Each member's cut (two decimals) by member key; empty when the pool is unbalanced or has no pot (a pool that is
   * a member of another has as its pot its cut there; one that is a member of none has the sheet's pot).
   */
  cuts: Map<string, string>;
  /**
   * Each period whose to-date is on or before the sheet's today, with each member's cut at the end of it by member
   * key (absent: none then).
   */
  past: { period: string; cuts: Map<string, string> }[];
}

// The sheet's pools: a form to add one; each pool's members, total share and whether it is balanced,
// and an entry on its row to add a member.
@Component({
  selector: 'app-pools',
  template: `
    <section aria-labelledby="pools-heading">
      <h2 id="pools-heading">Pools</h2>
      <form data-testid="pool-form" (submit)="submit($event)">
        <label for="pool-form-name">Pool name</label>
        <input
          id="pool-form-name"
          data-testid="pool-form-name"
          [value]="name()"
          (input)="name.set(asValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="pool-form-submit">Add pool</button>
        @if (error(); as err) {
          <p role="alert" data-testid="pool-form-error">{{ err }}</p>
        }
      </form>
      <button type="button" data-testid="export-pools" (click)="exportPools()">Export pools (CSV)</button>
      <ul data-testid="pool-list">
        @for (v of views(); track v.pool.name) {
          <li [attr.data-testid]="'pool-row-' + v.pool.name">
            <strong>{{ v.pool.name }}</strong>
            — total share <span data-testid="pool-total-share">{{ v.total }}</span>,
            balanced <span data-testid="pool-balanced">{{ v.balanced ? 'yes' : 'no' }}</span>
            <ul>
              @for (m of v.pool.members; track key(m)) {
                <li [attr.data-testid]="'pool-member-' + v.pool.name + '-' + key(m)">
                  {{ m.pool !== null ? 'pool ' + m.pool : nameOf(m.personId, m.name) }}:
                  <span data-testid="pool-share">{{ m.share }}</span>%,
                  cut <span data-testid="pool-cut">{{ v.cuts.get(key(m)) ?? '' }}</span>
                  @for (h of v.past; track h.period) {
                    , {{ h.period }}
                    <span [attr.data-testid]="'pool-cut-' + h.period">{{ h.cuts.get(key(m)) ?? '' }}</span>
                  }
                  @if (m.from !== null || m.to !== null) {
                    ({{ m.from ?? '…' }} to {{ m.to ?? '…' }}{{ inDates(m) ? '' : ', not today' }})
                  }
                  @if (isRetired(m.personId)) {
                    (retired)
                  }
                </li>
              }
            </ul>
            <form (submit)="addMember($event, v.pool.name)">
              <label [attr.for]="'pool-member-select-' + $index">Member</label>
              <select
                [id]="'pool-member-select-' + $index"
                data-testid="pool-member-select"
                (change)="setDraft(v.pool.name, { member: asValue($event) })"
              >
                <option value="" [selected]="draft(v.pool.name).member === ''">Choose a person or pool</option>
                @for (p of people(); track p.id) {
                  <option [value]="'' + p.id" [selected]="draft(v.pool.name).member === '' + p.id">{{ p.name }}</option>
                }
                @for (o of pools.list(); track o.name) {
                  <option [value]="'pool:' + o.name" [selected]="draft(v.pool.name).member === 'pool:' + o.name">{{ 'pool:' + o.name }}</option>
                }
              </select>
              <label [attr.for]="'pool-member-share-' + $index">Share %</label>
              <input
                [id]="'pool-member-share-' + $index"
                data-testid="pool-member-share"
                inputmode="decimal"
                [value]="draft(v.pool.name).share"
                (input)="setDraft(v.pool.name, { share: asValue($event) })"
              />
              <label [attr.for]="'pool-member-from-' + $index">From (yyyy-mm-dd, optional)</label>
              <input
                [id]="'pool-member-from-' + $index"
                data-testid="pool-member-from"
                inputmode="numeric"
                placeholder="yyyy-mm-dd"
                [value]="draft(v.pool.name).from"
                (input)="setDraft(v.pool.name, { from: asValue($event) })"
              />
              <label [attr.for]="'pool-member-to-' + $index">To (yyyy-mm-dd, optional)</label>
              <input
                [id]="'pool-member-to-' + $index"
                data-testid="pool-member-to"
                inputmode="numeric"
                placeholder="yyyy-mm-dd"
                [value]="draft(v.pool.name).to"
                (input)="setDraft(v.pool.name, { to: asValue($event) })"
              />
              <button type="submit" data-testid="pool-member-add">Add member</button>
              @if (rowError()?.pool === v.pool.name) {
                <p role="alert" data-testid="pool-error">{{ rowError()?.text }}</p>
              }
            </form>
          </li>
        }
      </ul>
    </section>
  `,
})
export class Pools {
  private readonly session = inject(Session);
  protected readonly pools = inject(PoolsApi);
  readonly people = input<readonly Person[]>([]);

  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly rowError = signal<{ pool: string; text: string } | null>(null);
  private readonly drafts = signal<Record<string, Draft>>({});
  private busy = false;
  private memberBusy = false;

  private readonly retiredIds = computed(
    () => new Set(this.people().filter((p) => p.retiredFrom !== null).map((p) => p.id)),
  );

  protected readonly views = computed<PoolView[]>(() => {
    const retired = this.retiredIds();
    const pot = this.session.pot();
    const list = this.pools.list();
    const today = this.session.today();
    const all = poolCuts(list, pot, retired, heldOnIds(this.people(), today), today);
    // each past period's cuts, worked out from the pools, pot and people as they stood at its end
    const past = this.pools.history().map((h) => ({
      period: h.period,
      all: poolCuts(
        h.pools,
        h.pot,
        new Set(h.people.filter((p) => p.retiredFrom !== null).map((p) => p.id)),
        heldOnIds(h.people, h.date),
        h.date,
      ),
    }));
    return list.map((pool) => {
      const total = totalShareOf(pool, retired, today);
      const cuts = new Map<string, string>();
      for (const [key, c] of all.get(pool.name) ?? []) cuts.set(key, formatCents(c));
      const history = past.map((h) => {
        const then = new Map<string, string>();
        for (const [key, c] of h.all.get(pool.name) ?? []) then.set(key, formatCents(c));
        return { period: h.period, cuts: then };
      });
      return { pool, total: formatHundredths(total), balanced: total === 10000, cuts, past: history };
    });
  });

  constructor() {
    effect(() => {
      this.session.loads();
      this.session.sheetId();
      this.error.set(null);
      this.rowError.set(null);
      this.drafts.set({});
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected draft(pool: string): Draft {
    return this.drafts()[pool] ?? { member: '', share: '', from: '', to: '' };
  }

  protected setDraft(pool: string, change: Partial<Draft>): void {
    this.drafts.update((d) => ({ ...d, [pool]: { ...this.draft(pool), ...change } }));
    if (this.rowError()?.pool === pool) this.rowError.set(null);
  }

  protected nameOf(id: number | null, fallback: string): string {
    return this.people().find((p) => p.id === id)?.name ?? fallback;
  }

  protected isRetired(id: number | null): boolean {
    return id !== null && this.retiredIds().has(id);
  }

  protected inDates(m: PoolMember): boolean {
    return inDates(m, this.session.today());
  }

  protected key(m: PoolMember): string {
    return memberKey(m);
  }

  /** The pools above (and including) the given one, nearest first. */
  private chainUp(pool: string): string[] {
    const list = this.pools.list();
    const out: string[] = [];
    for (let p: string | undefined = pool; p !== undefined && out.length <= 10; ) {
      out.push(p);
      const name: string = p;
      p = list.find((o) => o.members.some((m) => m.pool === name))?.name;
    }
    return out;
  }

  /** How many pools deep the chain below the given one runs, itself counted. */
  private height(pool: string, guard = 0): number {
    const p = this.pools.list().find((o) => o.name === pool);
    if (!p || guard > 10) return 1;
    return 1 + Math.max(0, ...p.members.filter((m) => m.pool !== null).map((m) => this.height(m.pool as string, guard + 1)));
  }

  /** Why a pool may not become a member of another; null: it may. */
  private poolRefusal(pool: string, member: string): string | null {
    const list = this.pools.list();
    if (!list.some((p) => p.name === member)) return `There is no pool "${member}".`;
    if (member === pool) return 'A pool cannot be a member of itself.';
    const parent = list.find((p) => p.members.some((m) => m.pool === member));
    if (parent) return `Pool "${member}" is already a member of pool "${parent.name}".`;
    const up = this.chainUp(pool);
    if (up.includes(member)) return `Pool "${pool}" cannot contain itself through pool "${member}".`;
    if (up.length + this.height(member) > 3) return 'A chain of pools is at most 3 deep.';
    return null;
  }

  /**
   * Download every pool member as CSV: pool, member, share, cut — pools and members in the order added, a pool
   * member as pool:<name>, the cut as shown (empty when none).
   */
  protected exportPools(): void {
    this.session.whenRead([POOLS_READ, PEOPLE_READ, SETTINGS_READ], () => this.downloadPools());
  }

  private downloadPools(): void {
    const lines = ['pool,member,share,cut'];
    for (const v of this.views()) {
      for (const m of v.pool.members) {
        const member = m.pool !== null ? 'pool:' + m.pool : this.nameOf(m.personId, m.name);
        lines.push([v.pool.name, member, m.share, v.cuts.get(this.key(m)) ?? ''].map(csvField).join(','));
      }
    }
    downloadCsv(lines, 'pools.csv');
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const name = this.name().trim();
    if (!name) {
      this.error.set('Enter a pool name.');
      return;
    }
    const existing = this.pools.list().find((p) => p.name === name);
    if (existing) {
      this.error.set(existing.crew ? `"${name}" is already a crew.` : `"${name}" is already a pool.`);
      return;
    }
    this.busy = true;
    this.pools.add(sheet, name).subscribe({
      next: () => (this.busy = false),
      error: (e: unknown) => {
        this.busy = false;
        if (this.session.sheetId() !== sheet) return;
        this.error.set(errorText(e));
      },
    });
  }

  protected addMember(event: Event, pool: string): void {
    event.preventDefault();
    if (this.memberBusy) return;
    this.rowError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) return;
    const d = this.draft(pool);
    const fail = (text: string) => this.rowError.set({ pool, text });
    if (this.pools.list().find((p) => p.name === pool)?.crew) {
      fail(`Pool "${pool}" is a crew: add members to the crew.`);
      return;
    }
    const memberPool = d.member.startsWith('pool:') ? d.member.slice('pool:'.length) : null;
    const personId = Number(d.member);
    if (memberPool === null && (!d.member || !this.people().some((p) => p.id === personId))) {
      fail('Choose a person or a pool.');
      return;
    }
    const share = d.share.trim();
    if (!SHARE.test(share)) {
      fail('Enter the share as a percent with at most two decimals.');
      return;
    }
    const h = toHundredths(share);
    if (h <= 0 || h > 10000) {
      fail('A share is more than 0.00 and at most 100.00.');
      return;
    }
    const from = d.from.trim();
    const to = d.to.trim();
    if (!validFrom(from)) {
      fail('Enter the from-date as yyyy-mm-dd.');
      return;
    }
    if (!validFrom(to)) {
      fail('Enter the to-date as yyyy-mm-dd.');
      return;
    }
    if (from && to && to < from) {
      fail('The to-date must be on or after the from-date.');
      return;
    }
    if (memberPool !== null) {
      const refusal = this.poolRefusal(pool, memberPool);
      if (refusal !== null) {
        fail(refusal);
        return;
      }
    } else {
      const current = this.pools.list().find((p) => p.name === pool);
      if (current?.members.some((m) => m.personId === personId)) {
        fail(`${this.nameOf(personId, '')} is already in pool "${pool}".`);
        return;
      }
    }
    this.memberBusy = true;
    const member = memberPool !== null ? { memberPool } : { personId };
    this.pools.addMember(sheet, pool, member, share, from || null, to || null).subscribe({
      next: () => (this.memberBusy = false),
      error: (e: unknown) => {
        this.memberBusy = false;
        if (this.session.sheetId() !== sheet) return;
        fail(errorText(e));
      },
    });
  }
}
