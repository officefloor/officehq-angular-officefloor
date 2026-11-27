import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Person, Pool, PoolMember, Session } from '../../core/session';

const csvField = (v: string): string => (/[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v);

// A membership may run from a date and/or to a date; a member whose dates leave out the sheet's today is left out
// of the total, the balance and the cuts.
// Each member also shows its cut as it stood at the end of every period whose to-date is on or before the sheet's
// today (worked out by the server; empty when there was none).
// The sheet's pools: a name (unique) and members, each a person with a share percent. A pool shows the total of
// its members' shares (a retired member's counts as given) and whether it is balanced (exactly 100.00). Each member of a
// balanced pool shows a cut of the pool's pot (worked out by the server; a retired or held member's cut is 0.00, their
// share spread over the others; a pool whose every member is retired shows none); otherwise the cut is empty. A member may be
// another pool (chosen as pool:<name>): its pot is its cut in the pool above; a pool in none has the sheet's pot.
// Each crew is also listed as a pool (worked out by the server): its lead and members at equal shares.
@Component({
  imports: [FigurePipe],
  selector: 'app-pools',
  template: `
    <section aria-labelledby="pools-heading">
      <h2 id="pools-heading">Pools</h2>
      <form aria-label="Add a pool" (submit)="add($event)">
        <label for="pool-form-name">Name</label>
        <input id="pool-form-name" data-testid="pool-form-name" [value]="name()"
          (input)="name.set(value($event)); error.set(null)" />
        <button type="submit" data-testid="pool-form-submit" [disabled]="saving()">Add pool</button>
        @if (error(); as err) {
          <p role="alert" data-testid="pool-form-error">{{ err | figure }}</p>
        }
      </form>
      <button type="button" data-testid="export-pools" (click)="exportCsv()">Export pools CSV</button>
      <ul aria-label="Pools">
        @for (p of pools(); track p.name) {
          <li [attr.data-testid]="'pool-row-' + p.name">
            <span data-testid="pool-name">{{ p.name | figure }}</span>
            — total <span data-testid="pool-total-share">{{ p.totalShare | figure }}</span>
            — balanced <span data-testid="pool-balanced">{{ (p.balanced ? 'yes' : 'no') | figure }}</span>
            <ul [attr.aria-label]="'Members of ' + p.name">
              @for (m of p.members; track memberKey(m)) {
                <li [attr.data-testid]="'pool-member-' + p.name + '-' + memberKey(m)">
                  <span data-testid="pool-member-name">{{ m.name | figure }}</span>
                  <span data-testid="pool-share">{{ m.share | figure }}</span>%
                  @if (m.retired) { (retired) }
                  @if (m.from || m.to) {
                    <span data-testid="pool-member-dates">({{ m.from ?? '…' }} to {{ m.to ?? '…' }})</span>
                  }
                  @if (!m.current) { (not current) }
                  — cut <span data-testid="pool-cut">{{ (m.cut ?? '') | figure }}</span>
                  @for (h of m.history ?? []; track h.period) {
                    — {{ h.period }} <span [attr.data-testid]="'pool-cut-' + h.period">{{ (h.cut ?? '') | figure }}</span>
                  }
                </li>
              }
            </ul>
            <form [attr.aria-label]="'Add a member to ' + p.name" (submit)="addMember($event, p.name)">
              <label [for]="'pool-member-select-' + $index">Member</label>
              <select [id]="'pool-member-select-' + $index" data-testid="pool-member-select"
                (change)="setMember(p.name, value($event))">
                <option value="" [selected]="!memberOf(p.name)">Choose…</option>
                @for (person of people(); track person.id) {
                  <option [value]="person.id" [selected]="memberOf(p.name) === '' + person.id">{{ person.name | figure }}</option>
                }
                @for (other of pools(); track other.name) {
                  <option [value]="'pool:' + other.name" [selected]="memberOf(p.name) === 'pool:' + other.name">pool:{{ other.name }}</option>
                }
              </select>
              <label [for]="'pool-member-share-' + $index">Share %</label>
              <input [id]="'pool-member-share-' + $index" data-testid="pool-member-share" inputmode="decimal"
                [value]="shareOf(p.name)" (input)="setShare(p.name, value($event))" />
              <label [for]="'pool-member-from-' + $index">From</label>
              <input [id]="'pool-member-from-' + $index" data-testid="pool-member-from" type="text"
                placeholder="yyyy-mm-dd" [value]="fromOf(p.name)" (input)="setFrom(p.name, value($event))" />
              <label [for]="'pool-member-to-' + $index">To</label>
              <input [id]="'pool-member-to-' + $index" data-testid="pool-member-to" type="text"
                placeholder="yyyy-mm-dd" [value]="toOf(p.name)" (input)="setTo(p.name, value($event))" />
              <button type="submit" data-testid="pool-member-add" [disabled]="saving()">Add member</button>
              @if (rowErrors()[p.name]; as err) {
                <p role="alert" data-testid="pool-error">{{ err | figure }}</p>
              }
            </form>
          </li>
        } @empty {
          <li>No pools.</li>
        }
      </ul>
    </section>
  `,
})
export class Pools {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly pools = input.required<Pool[]>();
  readonly people = input.required<Person[]>();

  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly members = signal<Record<string, string>>({});
  protected readonly shares = signal<Record<string, string>>({});
  protected readonly froms = signal<Record<string, string>>({});
  protected readonly tos = signal<Record<string, string>>({});
  protected readonly rowErrors = signal<Record<string, string | null>>({});

  constructor() {
    // a different sheet clears the forms
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.name.set('');
        this.error.set(null);
        this.members.set({});
        this.shares.set({});
        this.froms.set({});
        this.tos.set({});
        this.rowErrors.set({});
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  /** A member's key in its data-testid: the person's id, or pool-<name> for a pool. */
  protected memberKey(m: PoolMember): string {
    return m.pool !== null ? 'pool-' + m.pool : '' + m.personId;
  }

  /** Download the pools as CSV: pools in the order added, members in the order added, a pool member as
   *  pool:<name>, the cut as shown (empty when none). */
  protected exportCsv(): void {
    const lines = ['pool,member,share,cut'];
    for (const p of this.pools()) {
      for (const m of p.members) {
        const member = m.pool !== null ? 'pool:' + m.pool : m.name;
        lines.push([p.name, member, m.share, m.cut ?? ''].map(csvField).join(','));
      }
    }
    const blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `pools-${this.sheetId()}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected memberOf(pool: string): string {
    return this.members()[pool] ?? '';
  }

  protected shareOf(pool: string): string {
    return this.shares()[pool] ?? '';
  }

  protected setMember(pool: string, v: string): void {
    this.members.update((m) => ({ ...m, [pool]: v }));
    this.clearRow(pool);
  }

  protected setShare(pool: string, v: string): void {
    this.shares.update((s) => ({ ...s, [pool]: v }));
    this.clearRow(pool);
  }

  protected fromOf(pool: string): string {
    return this.froms()[pool] ?? '';
  }

  protected toOf(pool: string): string {
    return this.tos()[pool] ?? '';
  }

  protected setFrom(pool: string, v: string): void {
    this.froms.update((s) => ({ ...s, [pool]: v }));
    this.clearRow(pool);
  }

  protected setTo(pool: string, v: string): void {
    this.tos.update((s) => ({ ...s, [pool]: v }));
    this.clearRow(pool);
  }

  private clearRow(pool: string): void {
    this.rowErrors.update((r) => ({ ...r, [pool]: null }));
  }

  protected async add(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const err = await this.session.addPool(this.name());
      this.error.set(err);
    } finally {
      this.saving.set(false);
    }
  }

  protected async addMember(e: Event, pool: string): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.clearRow(pool);
    this.saving.set(true);
    try {
      const m = this.memberOf(pool);
      const err = await this.session.addPoolMember(pool, m, this.shareOf(pool), this.fromOf(pool),
        this.toOf(pool));
      this.rowErrors.update((r) => ({ ...r, [pool]: err }));
    } finally {
      this.saving.set(false);
    }
  }
}
