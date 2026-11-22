import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { Person } from '../../core/people.service';
import { formatCents, toCents } from '../../core/claims.service';
import { Pool, PoolMember, PoolsService } from '../../core/pools.service';
import { SettingsService } from '../../core/settings.service';
import { PoolRow } from './pool-row';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

/** A pool as shown: each member's share, the total (a retired member counts 0.00) and whether it is 100.00. */
export interface PoolView {
  pool: Pool;
  total: string;
  balanced: boolean;
  /** Each member's cut of the pot, by person id; empty when the pool is unbalanced or there is no pot. */
  cuts: Record<string, string>;
}

/** a * b / 10000, rounded half to even, in whole cents. */
function cutCents(potCents: number, shareHundredths: number): bigint {
  const n = BigInt(potCents) * BigInt(shareHundredths);
  const q = n / 10000n;
  const r = n % 10000n;
  if (r * 2n > 10000n || (r * 2n === 10000n && q % 2n === 1n)) return q + 1n;
  return q;
}

/**
 * The pot cut among the members still in a balanced pool: each the pot times their share / 100, half to even;
 * a retired member cuts 0.00; what is left over (the pot less the cuts) goes to the largest share, the earliest
 * added on a tie, so the cuts total the pot.
 */
function cuts(members: readonly PoolMember[], isRetired: (m: PoolMember) => boolean, potCents: number): Record<string, string> {
  const result = new Map<string, bigint>();
  let total = 0n;
  let largest: PoolMember | null = null;
  for (const m of members) {
    if (isRetired(m)) {
      result.set(m.personId, 0n);
      continue;
    }
    const share = toCents(m.share);
    const cut = cutCents(potCents, share);
    result.set(m.personId, cut);
    total += cut;
    if (!largest || share > toCents(largest.share)) largest = m;
  }
  if (largest) result.set(largest.personId, (result.get(largest.personId) ?? 0n) + BigInt(potCents) - total);
  const shown: Record<string, string> = {};
  for (const [id, c] of result) shown[id] = formatCents(Number(c));
  return shown;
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
      @for (v of views(); track v.pool.name) {
        <app-pool-row [view]="v" [people]="people()" />
      }
    </section>
  `,
})
export class Pools {
  private readonly sheets = inject(SheetService);
  protected readonly service = inject(PoolsService);
  private readonly session = inject(Session);
  private readonly settings = inject(SettingsService);

  /** The sheet's people, to choose members from and to know who is retired now. */
  readonly people = input<Person[]>([]);

  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  private busy = false;

  /** Each pool with its total: a member retired now (as the people list says, else as the store read it) counts 0.00. */
  protected readonly views = computed<PoolView[]>(() => {
    const retired = new Map(this.people().map((p) => [p.id, p.retired]));
    const isRetired = (m: PoolMember) => retired.get(m.personId) ?? m.retired;
    const pot = this.settings.pot();
    return this.service.pools().map((pool) => {
      let cents = 0;
      for (const m of pool.members) {
        if (!isRetired(m)) cents += toCents(m.share);
      }
      const balanced = cents === 10000;
      return { pool, total: formatCents(cents), balanced, cuts: balanced && pot ? cuts(pool.members, isRetired, toCents(pot)) : {} };
    });
  });

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      if (sheet) {
        this.service.reload(sheet.id).catch(() => this.error.set('The pools could not be loaded.'));
      }
    });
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
