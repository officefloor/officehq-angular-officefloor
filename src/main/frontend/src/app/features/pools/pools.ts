import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { Person } from '../people/people-api';
import { Pool, PoolsApi } from './pools-api';

const SHARE = /^\d{1,3}(\.\d{1,2})?$/;

/** Hundredths of a share percent written with at most two decimals. */
function toHundredths(share: string): number {
  const [whole, frac = ''] = share.split('.');
  return Number(whole) * 100 + Number((frac + '00').slice(0, 2));
}

function formatHundredths(n: number): string {
  return `${Math.floor(n / 100)}.${String(n % 100).padStart(2, '0')}`;
}

/** Cents of an amount written with at most two decimals. */
function toCents(amount: string): bigint {
  const [whole, frac = ''] = amount.split('.');
  return BigInt(whole) * 100n + BigInt((frac + '00').slice(0, 2));
}

function formatCents(n: bigint): string {
  const neg = n < 0n;
  const a = neg ? -n : n;
  return `${neg ? '-' : ''}${a / 100n}.${String(a % 100n).padStart(2, '0')}`;
}

/** num / den rounded half to even (den > 0, num >= 0). */
function divHalfEven(num: bigint, den: bigint): bigint {
  const q = num / den;
  const twice = (num % den) * 2n;
  if (twice > den || (twice === den && q % 2n === 1n)) return q + 1n;
  return q;
}

/**
 * Each member's cut of the pot in cents, by person id: the pot times their share / 100, rounded half to even;
 * a retired member cuts 0; the remainder goes to the (non-retired) member with the largest share, the earliest
 * added on a tie, so the cuts total exactly the pot.
 */
function cutsOf(pool: Pool, potCents: bigint, retired: ReadonlySet<number>): Map<number, bigint> {
  const cuts = new Map<number, bigint>();
  let sum = 0n;
  let top: { id: number; share: number } | null = null;
  for (const m of pool.members) {
    if (retired.has(m.personId)) {
      cuts.set(m.personId, 0n);
      continue;
    }
    const share = toHundredths(m.share);
    const cut = divHalfEven(potCents * BigInt(share), 10000n);
    cuts.set(m.personId, cut);
    sum += cut;
    if (top === null || share > top.share) top = { id: m.personId, share };
  }
  if (top !== null) cuts.set(top.id, (cuts.get(top.id) ?? 0n) + potCents - sum);
  return cuts;
}

interface PoolView {
  pool: Pool;
  total: string;
  balanced: boolean;
  /** Each member's cut (two decimals) by person id; empty when the pool is unbalanced or there is no pot. */
  cuts: Map<number, string>;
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
      <ul data-testid="pool-list">
        @for (v of views(); track v.pool.name) {
          <li [attr.data-testid]="'pool-row-' + v.pool.name">
            <strong>{{ v.pool.name }}</strong>
            — total share <span data-testid="pool-total-share">{{ v.total }}</span>,
            balanced <span data-testid="pool-balanced">{{ v.balanced ? 'yes' : 'no' }}</span>
            <ul>
              @for (m of v.pool.members; track m.personId) {
                <li [attr.data-testid]="'pool-member-' + v.pool.name + '-' + m.personId">
                  {{ nameOf(m.personId, m.name) }}: <span data-testid="pool-share">{{ m.share }}</span>%,
                  cut <span data-testid="pool-cut">{{ v.cuts.get(m.personId) ?? '' }}</span>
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
                (change)="setDraft(v.pool.name, { personId: asValue($event) })"
              >
                <option value="" [selected]="draft(v.pool.name).personId === ''">Choose a person</option>
                @for (p of people(); track p.id) {
                  <option [value]="'' + p.id" [selected]="draft(v.pool.name).personId === '' + p.id">{{ p.name }}</option>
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
  private readonly drafts = signal<Record<string, { personId: string; share: string }>>({});
  private busy = false;
  private memberBusy = false;

  private readonly retiredIds = computed(
    () => new Set(this.people().filter((p) => p.retiredFrom !== null).map((p) => p.id)),
  );

  protected readonly views = computed<PoolView[]>(() => {
    const retired = this.retiredIds();
    const pot = this.session.pot();
    return this.pools.list().map((pool) => {
      const total = pool.members.reduce((s, m) => s + (retired.has(m.personId) ? 0 : toHundredths(m.share)), 0);
      const balanced = total === 10000;
      const cuts = new Map<number, string>();
      if (balanced && pot !== null) {
        for (const [id, c] of cutsOf(pool, toCents(pot), retired)) cuts.set(id, formatCents(c));
      }
      return { pool, total: formatHundredths(total), balanced, cuts };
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

  protected draft(pool: string): { personId: string; share: string } {
    return this.drafts()[pool] ?? { personId: '', share: '' };
  }

  protected setDraft(pool: string, change: Partial<{ personId: string; share: string }>): void {
    this.drafts.update((d) => ({ ...d, [pool]: { ...this.draft(pool), ...change } }));
    if (this.rowError()?.pool === pool) this.rowError.set(null);
  }

  protected nameOf(id: number, fallback: string): string {
    return this.people().find((p) => p.id === id)?.name ?? fallback;
  }

  protected isRetired(id: number): boolean {
    return this.retiredIds().has(id);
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
    if (this.pools.list().some((p) => p.name === name)) {
      this.error.set(`"${name}" is already a pool.`);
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
    const personId = Number(d.personId);
    if (!d.personId || !this.people().some((p) => p.id === personId)) {
      fail('Choose a person.');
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
    const current = this.pools.list().find((p) => p.name === pool);
    if (current?.members.some((m) => m.personId === personId)) {
      fail(`${this.nameOf(personId, '')} is already in pool "${pool}".`);
      return;
    }
    this.memberBusy = true;
    this.pools.addMember(sheet, pool, personId, share).subscribe({
      next: () => (this.memberBusy = false),
      error: (e: unknown) => {
        this.memberBusy = false;
        if (this.session.sheetId() !== sheet) return;
        fail(errorText(e));
      },
    });
  }
}
