import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { People } from '../people/people.service';
import { Settings } from '../settings/settings.service';
import { Pool, Pools } from './pools.service';

const SHARE_PATTERN = /^\d{1,3}(\.\d{1,2})?$/;

function refusal(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && (err.status === 400 || err.status === 403 || err.status === 409)
    && typeof err.error === 'string' && err.error
    ? err.error
    : fallback;
}

/** A non-negative figure with up to two decimals, in hundredths. */
function toHundredths(text: string): bigint {
  const [whole, frac = ''] = text.trim().split('.');
  return BigInt(whole || '0') * 100n + BigInt((frac + '00').slice(0, 2));
}

/** Hundredths written with two decimals. */
function fromHundredths(v: bigint): string {
  const sign = v < 0n ? '-' : '';
  const a = v < 0n ? -v : v;
  return `${sign}${a / 100n}.${(a % 100n).toString().padStart(2, '0')}`;
}

/** n / d (both non-negative, d > 0) rounded half to even. */
function roundHalfEven(n: bigint, d: bigint): bigint {
  const q = n / d;
  const r = (n % d) * 2n;
  if (r > d || (r === d && q % 2n === 1n)) return q + 1n;
  return q;
}

/** One pool: its total share, whether it is balanced, its members with their shares, and adding a member. */
@Component({
  selector: 'app-pool-row',
  template: `
    @let p = pool();
    <h3>{{ p.name }}</h3>
    <p>
      Total share <strong data-testid="pool-total-share">{{ total() }}</strong>
      — balanced <strong data-testid="pool-balanced">{{ total() === '100.00' ? 'yes' : 'no' }}</strong>
    </p>
    <ul [attr.aria-label]="'Members of ' + p.name">
      @for (m of p.members; track m.personId) {
        <li [attr.data-testid]="'pool-member-' + p.name + '-' + m.personId">
          <span data-testid="pool-member-name">{{ nameOf(m.personId, m.name) }}</span>:
          <span data-testid="pool-share">{{ m.share }}</span>%
          — cut <span data-testid="pool-cut">{{ cuts().get(m.personId) ?? '' }}</span>
          @if (retired(m.personId, m.retired)) {
            <span>(retired, counts as 0.00)</span>
          }
        </li>
      }
    </ul>
    <form (submit)="submit($event)" [attr.aria-label]="'Add a member to ' + p.name">
      <label [for]="'pool-member-select-' + p.name">Person</label>
      <select
        [id]="'pool-member-select-' + p.name"
        data-testid="pool-member-select"
        [value]="personId()"
        (change)="onPerson($event)"
      >
        <option value="">Choose a person</option>
        @for (person of people.list(); track person.id) {
          <option [value]="'' + person.id">{{ person.name }}</option>
        }
      </select>
      <label [for]="'pool-member-share-' + p.name">Share %</label>
      <input
        [id]="'pool-member-share-' + p.name"
        data-testid="pool-member-share"
        inputmode="decimal"
        [value]="share()"
        (input)="onShare($event)"
      />
      <button type="submit" data-testid="pool-member-add" [disabled]="busy()">Add member</button>
      @if (error(); as err) {
        <p role="alert" data-testid="pool-error">{{ err }}</p>
      }
    </form>
  `,
})
export class PoolRow {
  readonly pool = input.required<Pool>();
  protected readonly people = inject(People);
  private readonly pools = inject(Pools);
  protected readonly personId = signal('');
  protected readonly share = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  private readonly settings = inject(Settings);

  private readonly byId = computed(() => new Map(this.people.list().map((p) => [p.id, p])));

  /** The total of the members' shares, a retired member's counting as 0.00 (two decimals). */
  protected readonly total = computed(() => {
    let cents = 0;
    for (const m of this.pool().members) {
      if (this.retired(m.personId, m.retired)) continue;
      cents += Math.round(Number(m.share) * 100);
    }
    return (cents / 100).toFixed(2);
  });

  /**
   * Each member's cut of the sheet's pot, by person id (two decimals), while the pool is balanced and the sheet
   * has a pot: the pot times their share over 100, rounded half to even to the cent; a retired member cuts 0.00.
   * The remainder (the pot less the cuts) goes to the member with the largest share, the earliest added on a tie,
   * so the cuts total exactly the pot. Empty when the pool is unbalanced or there is no pot.
   */
  protected readonly cuts = computed(() => {
    const out = new Map<number, string>();
    const pot = this.settings.pot();
    if (pot === null || this.total() !== '100.00') return out;
    const potCents = toHundredths(pot);
    const cents = new Map<number, bigint>();
    let sum = 0n;
    let largest: { id: number; share: bigint } | null = null;
    for (const m of this.pool().members) {
      const share = this.retired(m.personId, m.retired) ? 0n : toHundredths(m.share);
      const cut = share === 0n ? 0n : roundHalfEven(potCents * share, 10000n);
      cents.set(m.personId, cut);
      sum += cut;
      if (share > 0n && (largest === null || share > largest.share)) largest = { id: m.personId, share };
    }
    if (largest !== null) cents.set(largest.id, (cents.get(largest.id) ?? 0n) + potCents - sum);
    for (const [id, c] of cents) out.set(id, fromHundredths(c));
    return out;
  });

  protected nameOf(id: number, fallback: string): string {
    return this.byId().get(id)?.name ?? fallback;
  }

  protected retired(id: number, fallback: boolean): boolean {
    const person = this.byId().get(id);
    return person ? person.retiredFrom !== null : fallback;
  }

  protected onPerson(e: Event): void {
    this.personId.set((e.target as HTMLSelectElement).value);
    this.error.set(null);
  }

  protected onShare(e: Event): void {
    this.share.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const id = Number(this.personId());
    const share = this.share().trim();
    if (!this.personId() || !Number.isInteger(id)) {
      this.error.set('Choose the person to add to the pool.');
      return;
    }
    if (!SHARE_PATTERN.test(share)) {
      this.error.set('The share must be a percent with up to two decimals.');
      return;
    }
    const value = Number(share);
    if (value <= 0 || value > 100) {
      this.error.set('The share must be more than 0.00 and at most 100.00.');
      return;
    }
    if (this.pool().members.some((m) => m.personId === id)) {
      this.error.set(`${this.nameOf(id, 'The person')} is already in the pool.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.pools.addMember(this.pool().name, id, share);
      this.share.set('');
    } catch (err: unknown) {
      this.error.set(refusal(err, 'The member could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }
}

/** The sheet's pools: add one by name, and each pool's row. */
@Component({
  selector: 'app-pools',
  imports: [PoolRow],
  template: `
    <section aria-labelledby="pools-heading">
      <h2 id="pools-heading">Pools</h2>
      <form (submit)="submit($event)" aria-label="Add a pool">
        <label for="pool-form-name">Name</label>
        <input id="pool-form-name" data-testid="pool-form-name" [value]="name()" (input)="onName($event)" />
        <button type="submit" data-testid="pool-form-submit" [disabled]="busy()">Add pool</button>
        @if (error(); as err) {
          <p role="alert" data-testid="pool-form-error">{{ err }}</p>
        }
      </form>
      @for (p of pools.list(); track p.name) {
        <app-pool-row [attr.data-testid]="'pool-row-' + p.name" [pool]="p" />
      }
    </section>
  `,
})
export class PoolsSection {
  protected readonly pools = inject(Pools);
  private readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.name.set('');
        this.error.set(null);
      });
    });
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const name = this.name().trim();
    if (!name) {
      this.error.set('Give the pool a name.');
      return;
    }
    if (this.pools.list().some((p) => p.name.toLowerCase() === name.toLowerCase())) {
      this.error.set(`The sheet already has a pool named ${name}.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.pools.add(name);
      this.name.set('');
    } catch (err: unknown) {
      this.error.set(refusal(err, 'The pool could not be added.'));
    } finally {
      this.busy.set(false);
    }
  }
}
