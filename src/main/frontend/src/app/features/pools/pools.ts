import { Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { CutHistoryDto, PersonDto, PoolDto, PoolMemberDto, SheetStore } from '../../core/sheet-store';
import { downloadCsv } from '../../core/csv';

const SHARE = /^\d{1,3}(\.\d{1,2})?$/;
const DATE = /^\d{4}-\d{2}-\d{2}$/;

/** The reason a 400 gave, or `fallback`. */
function reasonOf(err: unknown, fallback: string): string {
  const reason =
    err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
  return reason || fallback;
}

// One pool's row: its total share and balanced, its members each with their share, and a form that
// adds a person, or another pool (pool:<name>), to it with a share.
@Component({
  selector: 'app-pool-row',
  template: `
    <h3 data-testid="pool-name">{{ pool().name }}</h3>
    <p>
      Total share: <span data-testid="pool-total-share">{{ pool().totalShare }}</span>
      · Balanced: <span data-testid="pool-balanced">{{ pool().balanced }}</span>
    </p>
    <ul [attr.aria-label]="'Members of ' + pool().name">
      @for (m of pool().members; track memberKey(m)) {
        <li [attr.data-testid]="'pool-member-' + pool().name + '-' + memberKey(m)">
          <span data-testid="pool-member-name">{{ m.name }}</span>:
          <span data-testid="pool-share">{{ m.share }}</span>
          · Cut: <span data-testid="pool-cut">{{ m.cut }}</span>
          @if (m.retired === 'yes') {
            <span> (retired: share spread over the others)</span>
          }
          @for (h of historyOf(m); track h.period) {
            · {{ h.period }}: <span [attr.data-testid]="'pool-cut-' + h.period">{{ h.cut }}</span>
          }
        </li>
      } @empty {
        <li>No members.</li>
      }
    </ul>
    <form (submit)="add($event)" [attr.aria-label]="'Add member to ' + pool().name">
      <label [for]="ids.select">Person or pool</label>
      <select [id]="ids.select" data-testid="pool-member-select" [value]="personId()" (change)="onPerson($event)">
        <option value="">Choose a person or pool</option>
        @for (p of people(); track p.id) {
          <option [value]="'' + p.id" [selected]="'' + p.id === personId()">{{ p.name }}</option>
        }
        @for (name of poolNames(); track name) {
          <option [value]="'pool:' + name" [selected]="'pool:' + name === personId()">pool:{{ name }}</option>
        }
      </select>
      <label [for]="ids.share">Share %</label>
      <input
        [id]="ids.share"
        data-testid="pool-member-share"
        inputmode="decimal"
        [value]="share()"
        (input)="onShare($event)"
      />
      <label [for]="ids.from">From (optional)</label>
      <input [id]="ids.from" data-testid="pool-member-from" type="date" [value]="from()" (input)="onFrom($event)" />
      <label [for]="ids.to">To (optional)</label>
      <input [id]="ids.to" data-testid="pool-member-to" type="date" [value]="to()" (input)="onTo($event)" />
      <button type="submit" data-testid="pool-member-add">Add member</button>
      @if (error()) {
        <p role="alert" data-testid="pool-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class PoolRow {
  private readonly sheets = inject(SheetStore);
  readonly pool = input.required<PoolDto>();
  readonly people = input.required<PersonDto[]>();
  readonly pools = input.required<PoolDto[]>();
  /** The sheet's cut history (see {@link SheetStore#cutHistory}). */
  readonly history = input<CutHistoryDto[]>([]);
  protected readonly poolNames = computed(() => this.pools().map((p) => p.name));
  protected readonly personId = signal('');
  protected readonly share = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal('');
  private static next = 0;
  protected readonly ids = (() => {
    const n = ++PoolRow.next;
    return {
      select: `pool-member-select-${n}`,
      share: `pool-member-share-${n}`,
      from: `pool-member-from-${n}`,
      to: `pool-member-to-${n}`,
    };
  })();
  private busy = false;

  /** A member's key in its data-testid: 'pool-<name>' for a pool, else the person's id. */
  protected memberKey(m: PoolMemberDto): string {
    return m.memberPool ? 'pool-' + m.memberPool : '' + m.personId;
  }

  /** The member's cut at the end of each ended period, periods in order. */
  protected historyOf(m: PoolMemberDto): CutHistoryDto[] {
    const pool = this.pool().name;
    const key = this.memberKey(m);
    return this.history().filter((h) => h.pool === pool && h.member === key);
  }

  protected onPerson(e: Event): void {
    this.personId.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected onShare(e: Event): void {
    this.share.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onFrom(e: Event): void {
    this.from.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected onTo(e: Event): void {
    this.to.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      const pool = this.pool();
      const chosen = this.personId();
      const memberPool = chosen.startsWith('pool:') ? chosen.slice('pool:'.length) : '';
      const id = Number(chosen);
      const share = this.share().trim();
      if (!chosen || (!memberPool && !Number.isFinite(id))) {
        this.error.set('Choose the person or pool to add to the pool.');
        return;
      }
      if (memberPool === pool.name) {
        this.error.set(`Pool "${pool.name}" cannot contain itself.`);
        return;
      }
      if (!memberPool && pool.members.some((m) => !m.memberPool && m.personId === id)) {
        this.error.set('That person is already in this pool.');
        return;
      }
      if (!SHARE.test(share)) {
        this.error.set('The share must be a percent with up to two decimals.');
        return;
      }
      const value = Number(share);
      if (!(value > 0) || value > 100) {
        this.error.set('The share must be more than 0.00 and at most 100.00.');
        return;
      }
      const from = this.from().trim();
      const to = this.to().trim();
      if ((from && !DATE.test(from)) || (to && !DATE.test(to))) {
        this.error.set('The dates must be real dates (yyyy-mm-dd).');
        return;
      }
      if (from && to && to < from) {
        this.error.set('The to-date cannot be before the from-date.');
        return;
      }
      try {
        if (memberPool) {
          await this.sheets.addPoolPoolMember(pool.name, memberPool, share, from, to);
        } else {
          await this.sheets.addPoolMember(pool.name, id, share, from, to);
        }
        this.personId.set('');
        this.share.set('');
        this.from.set('');
        this.to.set('');
      } catch (err) {
        this.error.set(reasonOf(err, 'The member could not be added to the pool.'));
      }
    } finally {
      this.busy = false;
    }
  }
}

// The sheet's pools, each in its own row, and a form that adds a pool.
@Component({
  selector: 'app-pools',
  imports: [PoolRow],
  template: `
    <section aria-label="Pools">
      <h2>Pools</h2>
      <button type="button" data-testid="export-pools" (click)="exportPools()">Export pools (CSV)</button>
      @for (p of pools(); track p.name) {
        <app-pool-row [attr.data-testid]="'pool-row-' + p.name" [pool]="p" [people]="people()" [pools]="pools()" [history]="history()" />
      } @empty {
        <p>No pools.</p>
      }
      <form (submit)="add($event)" aria-label="Add pool">
        <label for="pool-form-name">Pool name</label>
        <input id="pool-form-name" data-testid="pool-form-name" [value]="name()" (input)="onName($event)" />
        <button type="submit" data-testid="pool-form-submit">Add pool</button>
        @if (error()) {
          <p role="alert" data-testid="pool-form-error">{{ error() }}</p>
        }
      </form>
    </section>
  `,
})
export class Pools {
  private readonly sheets = inject(SheetStore);
  protected readonly pools = computed(() => this.sheets.current()?.pools ?? []);
  protected readonly people = computed(() => this.sheets.current()?.people ?? []);
  protected readonly name = signal('');
  protected readonly error = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  /** The cut history of the sheet shown, re-read each time the sheet shown changes. */
  protected readonly history = signal<CutHistoryDto[]>([]);
  private historySeq = 0;
  private busy = false;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      const asOf = this.sheets.shownAsOf();
      untracked(() => void this.loadHistory(sheet?.id ?? '', asOf));
    });
    // A different sheet empties the form.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.name.set('');
        this.error.set('');
      });
    });
  }

  private async loadHistory(id: string, asOf: string): Promise<void> {
    const mine = ++this.historySeq;
    if (!id) {
      this.history.set([]);
      return;
    }
    try {
      const cuts = await this.sheets.cutHistory(id, asOf);
      if (mine === this.historySeq) this.history.set(cuts);
    } catch {
      if (mine === this.historySeq) this.history.set([]);
    }
  }

  protected onName(e: Event): void {
    this.name.set((e.target as HTMLInputElement).value);
    this.error.set('');
  }

  /** Downloads the pools (in the order added, each one's members in the order added) as a CSV file:
   *  one line per member, a pool member as pool:<name>, the cut as shown ('' when none). */
  protected exportPools(): void {
    const lines = [['pool', 'member', 'share', 'cut']];
    for (const p of this.pools()) {
      for (const m of p.members) {
        lines.push([p.name, m.memberPool ? 'pool:' + m.memberPool : m.name, m.share, m.cut]);
      }
    }
    downloadCsv(lines, 'pools-' + (this.sheetId() || 'sheet') + '.csv');
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy) return;
    this.busy = true;
    try {
      this.error.set('');
      const name = this.name().trim();
      if (!name) {
        this.error.set('Give the pool a name.');
        return;
      }
      if (this.pools().some((p) => p.name === name)) {
        this.error.set(`There is already a pool named "${name}".`);
        return;
      }
      try {
        await this.sheets.addPool(name);
        this.name.set('');
      } catch (err) {
        this.error.set(reasonOf(err, 'The pool could not be added.'));
      }
    } finally {
      this.busy = false;
    }
  }
}
