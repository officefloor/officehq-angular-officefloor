import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { People } from '../../core/people';
import { Pool, Pools } from '../../core/pools';
import { Session } from '../../core/session';
import { Settings } from '../../core/settings';

/** A share percent with at most two decimals, as hundredths; null when it is not one. */
function cents(share: string): number | null {
  const m = /^(\d{1,3})(?:\.(\d{1,2}))?$/.exec(share.trim());
  if (!m) return null;
  return Number(m[1]) * 100 + Number((m[2] ?? '').padEnd(2, '0'));
}

/** Cents as money with two decimals. */
function money(c: bigint): string {
  const neg = c < 0n;
  const a = neg ? -c : c;
  return `${neg ? '-' : ''}${a / 100n}.${String(a % 100n).padStart(2, '0')}`;
}

/** The pot (cents) times a share (hundredths of a percent) divided by 100, in cents rounded half to even. */
function cutOf(pot: bigint, share: number): bigint {
  const n = pot * BigInt(share);
  let q = n / 10000n;
  const r2 = (n % 10000n) * 2n;
  if (r2 > 10000n || (r2 === 10000n && q % 2n === 1n)) q += 1n;
  return q;
}

/**
 * Each member's cut of the pot, by person id, as money: their share of it rounded half to even (a retired
 * member's is 0.00), with the remainder going to the member with the largest share (the earliest added on a
 * tie) so the cuts total exactly the pot.
 */
function cuts(pool: Pool, pot: bigint, retired: Set<string>): Record<string, string> {
  const out: Record<string, bigint> = {};
  let total = 0n;
  let top: { id: string; share: number } | null = null;
  for (const m of pool.members) {
    const share = retired.has(m.personId) ? 0 : (cents(m.share) ?? 0);
    const cut = share === 0 ? 0n : cutOf(pot, share);
    out[m.personId] = cut;
    total += cut;
    if (!retired.has(m.personId) && (top === null || share > top.share)) top = { id: m.personId, share };
  }
  if (top) out[top.id] += pot - total;
  return Object.fromEntries(Object.entries(out).map(([id, c]) => [id, money(c)]));
}

function percent(c: number): string {
  return `${Math.floor(c / 100)}.${String(c % 100).padStart(2, '0')}`;
}

// The sheet's pools: a form that adds one, and each pool's members with their shares, total and whether balanced.
@Component({
  selector: 'app-pools-panel',
  template: `
    <section aria-labelledby="pools-heading">
      <h2 id="pools-heading">Pools</h2>
      <form (submit)="submit($event)">
        <label for="pool-form-name">Pool name</label>
        <input
          id="pool-form-name"
          data-testid="pool-form-name"
          [value]="name()"
          (input)="name.set(value($event)); error.set('')"
        />
        <button type="submit" data-testid="pool-form-submit">Add pool</button>
        @if (error()) {
          <p role="alert" data-testid="pool-form-error">{{ error() }}</p>
        }
      </form>
      <ul>
        @for (p of rows(); track p.pool.name) {
          <li [attr.data-testid]="'pool-row-' + p.pool.name">
            <strong>{{ p.pool.name }}</strong>
            — total share <span data-testid="pool-total-share">{{ p.total }}</span>
            — balanced <span data-testid="pool-balanced">{{ p.balanced ? 'yes' : 'no' }}</span>
            <ul>
              @for (m of p.pool.members; track m.personId) {
                <li [attr.data-testid]="'pool-member-' + p.pool.name + '-' + m.personId">
                  <span data-testid="pool-member-name">{{ m.name }}</span>
                  share <span data-testid="pool-share">{{ m.share }}</span>
                  cut <span data-testid="pool-cut">{{ p.cuts[m.personId] ?? '' }}</span>
                </li>
              }
            </ul>
            <label [for]="'pool-member-select-' + $index">Member</label>
            <select
              [id]="'pool-member-select-' + $index"
              data-testid="pool-member-select"
              (change)="setChoice(p.pool.name, 'person', value($event))"
            >
              <option value="" [selected]="!choice(p.pool.name).person">Choose a person</option>
              @for (o of people.list(); track o.id) {
                <option [value]="o.id" [selected]="choice(p.pool.name).person === o.id">{{ o.name }}</option>
              }
            </select>
            <label [for]="'pool-member-share-' + $index">Share %</label>
            <input
              [id]="'pool-member-share-' + $index"
              data-testid="pool-member-share"
              inputmode="decimal"
              [value]="choice(p.pool.name).share"
              (input)="setChoice(p.pool.name, 'share', value($event))"
            />
            <button type="button" data-testid="pool-member-add" (click)="addMember(p.pool.name)">Add member</button>
            @if (rowErrors()[p.pool.name]; as err) {
              <p role="alert" data-testid="pool-error">{{ err }}</p>
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class PoolsPanel {
  protected readonly pools = inject(Pools);
  protected readonly people = inject(People);
  private readonly session = inject(Session);
  private readonly settings = inject(Settings);
  protected readonly name = signal('');
  protected readonly error = signal('');
  protected readonly rowErrors = signal<Record<string, string>>({});
  private readonly choices = signal<Record<string, { person: string; share: string }>>({});
  protected readonly busy = signal(false);

  /**
   * Each pool with its total share (a retired member's share counts as 0.00), whether it totals 100.00, and each
   * member's cut of the pot (none when the pool is unbalanced or there is no pot).
   */
  protected readonly rows = computed(() => {
    const retired = new Set(this.people.list().filter((p) => p.retired).map((p) => p.id));
    const pot = this.settings.potCents();
    return this.pools.list().map((pool: Pool) => {
      const total = pool.members.reduce((s, m) => s + (retired.has(m.personId) ? 0 : (cents(m.share) ?? 0)), 0);
      const balanced = total === 10000;
      const cut: Record<string, string> = balanced && pot !== null ? cuts(pool, BigInt(pot), retired) : {};
      return { pool, total: percent(total), balanced, cuts: cut };
    });
  });

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected choice(pool: string): { person: string; share: string } {
    return this.choices()[pool] ?? { person: '', share: '' };
  }

  protected setChoice(pool: string, field: 'person' | 'share', v: string): void {
    this.choices.update((c) => ({ ...c, [pool]: { ...this.choice(pool), [field]: v } }));
    this.setRowError(pool, '');
  }

  private setRowError(pool: string, msg: string): void {
    this.rowErrors.update((e) => ({ ...e, [pool]: msg }));
  }

  private reason(err: unknown): string {
    return err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const name = this.name().trim();
    if (!name) {
      this.error.set('A pool name cannot be blank.');
      return;
    }
    if (this.pools.list().some((p) => p.name === name)) {
      this.error.set(`"${name}" is already a pool on the sheet.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.pools.add(sheet.id, this.session.user() ?? '', name);
      this.name.set('');
    } catch (err) {
      this.error.set(this.reason(err) || 'The pool could not be added.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async addMember(pool: string): Promise<void> {
    if (this.busy()) return;
    this.setRowError(pool, '');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const { person, share } = this.choice(pool);
    if (!person) {
      this.setRowError(pool, 'Choose a person.');
      return;
    }
    const c = cents(share);
    if (c === null || c <= 0 || c > 10000) {
      this.setRowError(pool, 'A share is more than 0.00 and at most 100.00, with at most two decimals.');
      return;
    }
    if (this.pools.list().find((p) => p.name === pool)?.members.some((m) => m.personId === person)) {
      this.setRowError(pool, 'That person is already in the pool.');
      return;
    }
    this.busy.set(true);
    try {
      await this.pools.addMember(sheet.id, this.session.user() ?? '', pool, person, share.trim());
      this.choices.update((ch) => ({ ...ch, [pool]: { person: '', share: '' } }));
    } catch (err) {
      this.setRowError(pool, this.reason(err) || 'The member could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}
