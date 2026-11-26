import { FigurePipe } from '../../shared/figure.pipe';
import { Component, computed, inject, input, signal } from '@angular/core';
import { Pool, PoolMember, PoolMemberChoice, Session } from '../../core/session';

/** A CSV cell: quoted (inner quotes doubled) when it holds a quote, comma or line end. */
function csvCell(v: string): string {
  return /[",\r\n]/.test(v) ? '"' + v.replace(/"/g, '""') + '"' : v;
}

// One pool: its total share, its members (people or other pools), whether it is balanced, its members with their shares and cuts of the pot, and the entry adding a member.
@Component({
  selector: 'app-pool-row',
  imports: [FigurePipe],
  template: `
    @let p = pool();
    <h3>{{ p.name }}</h3>
    <p>
      Total share: <span data-testid="pool-total-share">{{ p.totalShare | figure }}</span>
      · Balanced: <span data-testid="pool-balanced">{{ p.balanced ? 'yes' : 'no' }}</span>
    </p>
    <ul [attr.aria-label]="'Members of ' + p.name">
      @for (m of p.members; track memberKey(m)) {
        <li [attr.data-testid]="'pool-member-' + p.name + '-' + memberKey(m)">
          @if (m.pool) { Pool {{ m.name }} } @else { {{ m.name }} }: <span data-testid="pool-share">{{ m.share }}</span>%
          @if (m.retired) { (retired) }
          @if (m.active === false) { (not active today) }
          · Cut: <span data-testid="pool-cut">{{ m.cut ?? '' | figure }}</span>
          @for (pc of periodCuts(m); track pc.period) {
            · {{ pc.period }}: <span [attr.data-testid]="'pool-cut-' + pc.period">{{ pc.cut ?? '' | figure }}</span>
          }
        </li>
      }
    </ul>
    @if (p.crew) {
      <p>Crew {{ p.name }}: its lead and members, at equal shares.</p>
    } @else {
    <form (submit)="add($event)" [attr.aria-label]="'Add member to ' + p.name">
      <label [for]="'pool-member-select-' + p.name">Person or pool</label>
      <select [id]="'pool-member-select-' + p.name" data-testid="pool-member-select"
        (change)="choice.set($any($event.target).value); error.set(null)">
        <option value="" [selected]="choice() === ''">Choose a person or a pool</option>
        @for (person of people(); track person.id) {
          <option [value]="'person:' + person.id" [selected]="choice() === 'person:' + person.id">{{ person.name }}</option>
        }
        @for (other of pools(); track other.name) {
          <option [value]="'pool:' + other.name" [selected]="choice() === 'pool:' + other.name">pool:{{ other.name }}</option>
        }
      </select>
      <label [for]="'pool-member-share-' + p.name">Share %</label>
      <input [id]="'pool-member-share-' + p.name" inputmode="decimal" data-testid="pool-member-share"
        [value]="share()" (input)="share.set($any($event.target).value); error.set(null)" />
      <label [for]="'pool-member-from-' + p.name">From (optional)</label>
      <input [id]="'pool-member-from-' + p.name" type="text" placeholder="yyyy-mm-dd" data-testid="pool-member-from"
        [value]="from()" (input)="from.set($any($event.target).value); error.set(null)" />
      <label [for]="'pool-member-to-' + p.name">To (optional)</label>
      <input [id]="'pool-member-to-' + p.name" type="text" placeholder="yyyy-mm-dd" data-testid="pool-member-to"
        [value]="to()" (input)="to.set($any($event.target).value); error.set(null)" />
      <button type="submit" data-testid="pool-member-add">Add member</button>
      @if (error(); as err) {
        <p role="alert" data-testid="pool-error">{{ err }}</p>
      }
    </form>
    }
  `,
})
export class PoolRow {
  private readonly session = inject(Session);
  readonly pool = input.required<Pool>();
  protected readonly people = computed(() => this.session.sheet()?.people ?? []);
  /** The pools that can be chosen as a member: a crew's pool cannot. */
  protected readonly pools = computed(() => (this.session.sheet()?.pools ?? []).filter((p) => !p.crew));
  /** The chosen member: '' for none, 'person:<id>' or 'pool:<name>'. */
  protected readonly choice = signal('');
  protected readonly share = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  /** An add is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  /** A member's key in its row's data-testid: the person's id, or pool-<name> for a pool. */
  /** The member's cut for each ended period (fixed at its close for a closed one), in the order the server lists the periods. */
  protected periodCuts(m: PoolMember): { period: string; cut: string | null }[] {
    return Object.entries(m.periodCuts ?? {}).map(([period, cut]) => ({ period, cut }));
  }

  protected memberKey(m: PoolMember): string {
    return m.pool ? 'pool-' + m.pool : String(m.personId);
  }

  private chosen(): PoolMemberChoice | null {
    const c = this.choice();
    if (c.startsWith('person:')) return { personId: Number(c.slice('person:'.length)) };
    if (c.startsWith('pool:')) return { pool: c.slice('pool:'.length) };
    return null;
  }

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.addPoolMember(this.pool().name, this.chosen(), this.share(), this.from(), this.to());
      this.share.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}

// The sheet's pools and the form that adds one.
@Component({
  selector: 'app-pools',
  imports: [PoolRow],
  template: `
    <section aria-labelledby="pools-heading">
      <h2 id="pools-heading">Pools</h2>
      <form (submit)="save($event)" aria-label="Add pool">
        <label for="pool-form-name">Name</label>
        <input id="pool-form-name" type="text" data-testid="pool-form-name" [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)" />
        <button type="submit" data-testid="pool-form-submit">Add pool</button>
        @if (error(); as err) {
          <p role="alert" data-testid="pool-form-error">{{ err }}</p>
        }
      </form>
      <button type="button" data-testid="export-pools" (click)="exportCsv()">Export pools (CSV)</button>
      <ul aria-label="All pools">
        @for (p of pools(); track p.name) {
          <li [attr.data-testid]="'pool-row-' + p.name"><app-pool-row [pool]="p" /></li>
        }
      </ul>
    </section>
  `,
})
export class Pools {
  private readonly session = inject(Session);
  protected readonly pools = computed(() => this.session.sheet()?.pools ?? []);
  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  /** Downloads every pool member as a CSV file: pools and their members in the order added, a pool member as
   *  pool:<name>, the cut as shown (empty when none). */
  protected exportCsv(): void {
    const lines = ['pool,member,share,cut'];
    for (const p of this.pools()) {
      for (const m of p.members) {
        lines.push([p.name, m.pool ? 'pool:' + m.pool : m.name, m.share, m.cut ?? ''].map(csvCell).join(','));
      }
    }
    const blob = new Blob([lines.join('\n') + '\n'], { type: 'text/csv;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'pools-' + (this.session.sheet()?.id ?? 'sheet') + '.csv';
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.addPool(this.name());
      this.name.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
