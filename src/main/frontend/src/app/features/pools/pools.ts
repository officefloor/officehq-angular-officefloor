import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** A person as the pools need them: a retired person (any retirement date) counts 0.00 toward a pool. */
export interface PoolPerson {
  id: number;
  name: string;
  retiredFrom: string | null;
}

interface PoolMember {
  personId: number;
  share: string;
}

interface Pool {
  id: number;
  name: string;
  members: PoolMember[];
}

interface PoolView {
  pool: Pool;
  /** Each member's cut is '' when the pool is unbalanced or the sheet has no pot. */
  members: { personId: number; name: string; share: string; retired: boolean; cut: string }[];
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
 * Each member's cut in cents: the pot times their share / 100, rounded half to even; a retired member
 * 0. The remainder (the pot minus the cuts) goes to the active member with the largest share, the
 * earliest added on a tie, so the cuts total the pot.
 */
function cuts(potCents: number, members: { share: number; retired: boolean }[]): number[] {
  const out = members.map((m) => (m.retired ? 0 : Number(divHalfEven(BigInt(potCents) * BigInt(m.share), 10000n))));
  let top = -1;
  members.forEach((m, i) => {
    if (!m.retired && (top < 0 || m.share > members[top].share)) top = i;
  });
  if (top >= 0) out[top] += potCents - out.reduce((a, b) => a + b, 0);
  return out;
}

function moneyText(c: number): string {
  return c < 0 ? `-${centsText(-c)}` : centsText(c);
}

function errorText(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== '' ? err.error : fallback;
}

// The sheet's pools: each has members (people with a share percent); balanced when the shares total 100.00.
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
      <ul aria-label="Pools">
        @for (v of views(); track v.pool.id) {
          <li [attr.data-testid]="'pool-row-' + v.pool.name">
            <strong>{{ v.pool.name }}</strong>
            — total share <span data-testid="pool-total-share">{{ v.total }}</span>
            — balanced <span data-testid="pool-balanced">{{ v.balanced ? 'yes' : 'no' }}</span>
            <ul [attr.aria-label]="'Members of ' + v.pool.name">
              @for (m of v.members; track m.personId) {
                <li [attr.data-testid]="'pool-member-' + v.pool.name + '-' + m.personId">
                  {{ m.name }}: <span data-testid="pool-share">{{ m.share }}</span>%
                  — cut <span data-testid="pool-cut">{{ m.cut }}</span>
                  @if (m.retired) { (retired) }
                </li>
              }
            </ul>
            <label [attr.for]="'pool-member-select-' + v.pool.id">Member</label>
            <select [id]="'pool-member-select-' + v.pool.id" data-testid="pool-member-select"
              (change)="setChoice(v.pool.id, inputValue($event))">
              <option value="" [selected]="(choices().get(v.pool.id) ?? '') === ''">Choose a person</option>
              @for (p of people(); track p.id) {
                <option [value]="p.id" [selected]="choices().get(v.pool.id) === '' + p.id">{{ p.name }}</option>
              }
            </select>
            <label [attr.for]="'pool-member-share-' + v.pool.id">Share %</label>
            <input [id]="'pool-member-share-' + v.pool.id" data-testid="pool-member-share"
              [value]="shares().get(v.pool.id) ?? ''" (input)="setShare(v.pool.id, inputValue($event))" />
            <button type="button" data-testid="pool-member-add" [disabled]="adding() === v.pool.id"
              (click)="addMember(v.pool)">Add member</button>
            @if (memberError(); as err) {
              @if (err.id === v.pool.id) {
                <p role="alert" data-testid="pool-error">{{ err.message }}</p>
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
  /** The pool a member is being added to. */
  protected readonly adding = signal<number | null>(null);
  /** The refusal of the last member added to a pool, shown on that pool's row. */
  protected readonly memberError = signal<{ id: number; message: string } | null>(null);
  private fetches = 0;

  protected readonly views = computed<PoolView[]>(() => {
    const people = new Map(this.people().map((p) => [p.id, p]));
    const pot = this.session.pot();
    return this.pools().map((pool) => {
      let total = 0;
      const members = pool.members.map((m) => {
        const p = people.get(m.personId);
        const retired = p !== undefined && p.retiredFrom !== null;
        if (!retired) total += cents(m.share);
        return { personId: m.personId, name: p?.name ?? '', share: m.share, retired, cut: '' };
      });
      const balanced = total === 10000;
      if (balanced && pot !== null && pot !== '') {
        const c = cuts(cents(pot), members.map((m) => ({ share: cents(m.share), retired: m.retired })));
        members.forEach((m, i) => (m.cut = moneyText(c[i])));
      }
      return { pool, members, total: centsText(total), balanced };
    });
  });

  constructor() {
    effect(() => {
      const sheet = this.session.sheet();
      this.session.loads();
      untracked(() => {
        this.pools.set([]);
        this.memberError.set(null);
        if (sheet !== null) void this.fetch(sheet);
      });
    });
    // Re-read the members when the people change (a merge moves a person's memberships to another).
    effect(() => {
      this.people();
      untracked(() => {
        const sheet = this.session.sheet();
        if (sheet !== null) void this.fetch(sheet);
      });
    });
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
      this.memberError.set({ id: pool.id, message: 'Choose a person.' });
      return;
    }
    const share = (this.shares().get(pool.id) ?? '').trim();
    this.adding.set(pool.id);
    try {
      const res = await firstValueFrom(
        this.http.post<Pool[]>(`${this.url(sheet)}/${pool.id}/members`, { by, personId: Number(choice), share }),
      );
      this.fetches++;
      if (this.session.sheet() === sheet) this.pools.set(res ?? []);
      this.shares.update((m) => new Map(m).set(pool.id, ''));
      this.choices.update((m) => new Map(m).set(pool.id, ''));
    } catch (err) {
      this.memberError.set({ id: pool.id, message: errorText(err, 'The member could not be added.') });
    } finally {
      this.adding.set(null);
    }
  }
}
