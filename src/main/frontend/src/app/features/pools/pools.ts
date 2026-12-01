import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { FigurePipe } from '../../core/locale';
import { People } from '../people/people.service';
import { PoolCuts, memberKey } from './pool-cuts';
import { PeriodCuts, PoolHistory } from './pool-history';
import { Pool, PoolMember, Pools, inForce } from './pools.service';

export { memberKey };

const SHARE_PATTERN = /^\d{1,3}(\.\d{1,2})?$/;

function refusal(err: unknown, fallback: string): string {
  return err instanceof HttpErrorResponse && (err.status === 400 || err.status === 403 || err.status === 409)
    && typeof err.error === 'string' && err.error
    ? err.error
    : fallback;
}

/** One pool: its total share, whether it is balanced, its members with their shares, and adding a member. */
@Component({
  selector: 'app-pool-row',
  imports: [FigurePipe],
  template: `
    @let p = pool();
    <h3>{{ p.name }}</h3>
    <p>
      Total share <strong data-testid="pool-total-share">{{ total() | fig }}</strong>
      — balanced <strong data-testid="pool-balanced">{{ total() === '100.00' ? 'yes' : 'no' }}</strong>
    </p>
    <ul [attr.aria-label]="'Members of ' + p.name">
      @for (m of p.members; track key(m)) {
        <li [attr.data-testid]="'pool-member-' + p.name + '-' + key(m)">
          <span data-testid="pool-member-name">{{ m.pool !== null ? 'pool:' + m.pool : nameOf(m.personId, m.name) }}</span>:
          <span data-testid="pool-share">{{ m.share | fig }}</span>%
          — cut <span data-testid="pool-cut">{{ cuts().get(key(m)) ?? '' | fig }}</span>
          @for (h of history(); track h.period) {
            — {{ h.period }} <span [attr.data-testid]="'pool-cut-' + h.period">{{ h.cuts.get(p.name)?.get(key(m)) ?? '' | fig }}</span>
          }
          @if (m.from !== null || m.to !== null) {
            <span>(from {{ m.from ?? '—' }} to {{ m.to ?? '—' }})</span>
          }
          @if (!inForce(m, today())) {
            <span>(not in force today, left out)</span>
          }
          @if (m.pool === null && retired(m.personId, m.retired)) {
            <span>(retired, share spread over the others)</span>
          }
        </li>
      }
    </ul>
    <form (submit)="submit($event)" [attr.aria-label]="'Add a member to ' + p.name">
      <label [for]="'pool-member-select-' + p.name">Member</label>
      <select
        [id]="'pool-member-select-' + p.name"
        data-testid="pool-member-select"
        [value]="personId()"
        (change)="onPerson($event)"
      >
        <option value="">Choose a person or pool</option>
        @for (person of people.list(); track person.id) {
          <option [value]="'' + person.id">{{ person.name }}</option>
        }
        @for (other of allPools(); track other.name) {
          <option [value]="'pool:' + other.name">pool:{{ other.name }}</option>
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
      <label [for]="'pool-member-from-' + p.name">From</label>
      <input
        [id]="'pool-member-from-' + p.name"
        data-testid="pool-member-from"
        type="date"
        [value]="from()"
        (input)="onFrom($event)"
      />
      <label [for]="'pool-member-to-' + p.name">To</label>
      <input
        [id]="'pool-member-to-' + p.name"
        data-testid="pool-member-to"
        type="date"
        [value]="to()"
        (input)="onTo($event)"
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
  protected readonly from = signal('');
  protected readonly to = signal('');
  private readonly session = inject(Session);
  protected readonly today = computed(() => this.session.sheet()?.today ?? null);
  protected readonly inForce = inForce;
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  private readonly byId = computed(() => new Map(this.people.list().map((p) => [p.id, p])));

  /**
   * The total of the members' shares, a retired member's counting as given and a member whose dates do not include
   * the sheet's today left out (two decimals).
   */
  protected readonly total = computed(() => {
    let cents = 0;
    const today = this.today();
    for (const m of this.pool().members) {
      if (!inForce(m, today)) continue;
      cents += Math.round(Number(m.share) * 100);
    }
    return (cents / 100).toFixed(2);
  });

  /** Each member's cut of this pool's pot (two decimals), by member key; empty when it has none. */
  readonly cuts = input<Map<string, string>>(new Map());
  /** The periods ended by the sheet's today, each with every pool's members' cuts as they stood at its end. */
  readonly history = input<PeriodCuts[]>([]);

  protected readonly allPools = computed(() => this.pools.list());

  protected key(m: PoolMember): string {
    return memberKey(m);
  }

  protected nameOf(id: number | null, fallback: string): string {
    return (id !== null ? this.byId().get(id)?.name : undefined) ?? fallback;
  }

  protected retired(id: number | null, fallback: boolean): boolean {
    const person = id !== null ? this.byId().get(id) : undefined;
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

  protected onFrom(e: Event): void {
    this.from.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected onTo(e: Event): void {
    this.to.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const chosen = this.personId();
    const memberPool = chosen.startsWith('pool:') ? chosen.slice('pool:'.length) : null;
    const id = Number(chosen);
    const share = this.share().trim();
    if (!chosen || (memberPool === null && !Number.isInteger(id))) {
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
    const from = this.from().trim() || null;
    const to = this.to().trim() || null;
    if (from !== null && to !== null && to < from) {
      this.error.set('The to-date must not be before the from-date.');
      return;
    }
    if (memberPool === null && this.pool().members.some((m) => m.personId === id)) {
      this.error.set(`${this.nameOf(id, 'The person')} is already in the pool.`);
      return;
    }
    this.busy.set(true);
    try {
      await this.pools.addMember(this.pool().name, memberPool !== null ? { memberPool } : { personId: id }, share, {
        from,
        to,
      });
      this.share.set('');
      this.from.set('');
      this.to.set('');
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
      <p>
        <button type="button" data-testid="export-pools" (click)="exportCsv()">Export pools as CSV</button>
      </p>
      @for (p of pools.list(); track p.name) {
        <app-pool-row [attr.data-testid]="'pool-row-' + p.name" [pool]="p" [cuts]="cuts().get(p.name) ?? noCuts" [history]="history.periods()" />
      }
    </section>
  `,
})
export class PoolsSection {
  protected readonly pools = inject(Pools);
  protected readonly noCuts = new Map<string, string>();

  private readonly poolCuts = inject(PoolCuts);
  protected readonly cuts = this.poolCuts.byPool;
  protected readonly history = inject(PoolHistory);
  private readonly session = inject(Session);
  private readonly people = inject(People);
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

  /**
   * Download the pools as CSV: a header, then one line per member, pools and members in the order added, a pool
   * member as pool:<name>, and the cut as shown (empty when none).
   */
  protected async exportCsv(): Promise<void> {
    await this.session.settled();
    const byId = new Map(this.people.list().map((p) => [p.id, p.name]));
    const lines = [['pool', 'member', 'share', 'cut']];
    for (const p of this.pools.list()) {
      const cuts = this.cuts().get(p.name) ?? this.noCuts;
      for (const m of p.members) {
        const name = m.pool !== null ? `pool:${m.pool}` : ((m.personId !== null ? byId.get(m.personId) : undefined) ?? m.name);
        lines.push([p.name, name, m.share, cuts.get(memberKey(m)) ?? '']);
      }
    }
    const field = (v: string) => (/[",\r\n]/.test(v) ? `"${v.replace(/"/g, '""')}"` : v);
    const csv = lines.map((l) => l.map(field).join(',') + '\n').join('');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `pools-${this.session.sheet()?.id ?? 'sheet'}.csv`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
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
