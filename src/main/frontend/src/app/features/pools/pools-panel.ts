import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { People } from '../../core/people';
import { Pool, PoolMember, Pools } from '../../core/pools';
import { PoolHistory } from '../../core/pool-history';
import { PoolCuts, bigMoney, memberKey, shareCents as cents } from '../../core/pool-cuts';
import { Session } from '../../core/session';

/** A pool's add-member form: the member chosen, the share, and the membership's from and to dates ("" for open). */
interface Choice {
  person: string;
  share: string;
  from: string;
  to: string;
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
      <button type="button" data-testid="export-pools" (click)="exportCsv()">Export pools (CSV)</button>
      <ul>
        @for (p of rows(); track p.pool.name) {
          <li [attr.data-testid]="'pool-row-' + p.pool.name">
            <strong>{{ p.pool.name }}</strong>
            — total share <span data-testid="pool-total-share">{{ p.total }}</span>
            — balanced <span data-testid="pool-balanced">{{ p.balanced ? 'yes' : 'no' }}</span>
            <ul>
              @for (m of p.pool.members; track key(m)) {
                <li [attr.data-testid]="'pool-member-' + p.pool.name + '-' + (m.memberPool !== null ? 'pool-' + m.memberPool : m.personId)">
                  <span data-testid="pool-member-name">{{ m.memberPool !== null ? 'pool:' + m.memberPool : m.name }}</span>
                  share <span data-testid="pool-share">{{ m.share }}</span>
                  @if (m.from || m.to) {
                    <span data-testid="pool-member-dates">({{ m.from || 'open' }} to {{ m.to || 'open' }})</span>
                  }
                  cut <span data-testid="pool-cut">{{ p.cuts[key(m)] ?? '' }}</span>
                  @for (h of poolHistory.ended(); track h.period) {
                    — {{ h.period }} cut
                    <span [attr.data-testid]="'pool-cut-' + h.period">{{ h.cuts.get(p.pool.name)?.[key(m)] ?? '' }}</span>
                  }
                </li>
              }
            </ul>
            <label [for]="'pool-member-select-' + $index">Member</label>
            <select
              [id]="'pool-member-select-' + $index"
              data-testid="pool-member-select"
              (change)="setChoice(p.pool.name, 'person', value($event))"
            >
              <option value="" [selected]="!choice(p.pool.name).person">Choose a person or pool</option>
              @for (o of people.list(); track o.id) {
                <option [value]="o.id" [selected]="choice(p.pool.name).person === o.id">{{ o.name }}</option>
              }
              @for (o of pools.list(); track o.name) {
                <option [value]="'pool:' + o.name" [selected]="choice(p.pool.name).person === 'pool:' + o.name">pool:{{ o.name }}</option>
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
            <label [for]="'pool-member-from-' + $index">From</label>
            <input
              type="date"
              [id]="'pool-member-from-' + $index"
              data-testid="pool-member-from"
              [value]="choice(p.pool.name).from"
              (input)="setChoice(p.pool.name, 'from', value($event))"
            />
            <label [for]="'pool-member-to-' + $index">To</label>
            <input
              type="date"
              [id]="'pool-member-to-' + $index"
              data-testid="pool-member-to"
              [value]="choice(p.pool.name).to"
              (input)="setChoice(p.pool.name, 'to', value($event))"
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
  private readonly poolCuts = inject(PoolCuts);
  protected readonly poolHistory = inject(PoolHistory);
  protected readonly name = signal('');
  protected readonly error = signal('');
  protected readonly rowErrors = signal<Record<string, string>>({});
  private readonly choices = signal<Record<string, Choice>>({});
  protected readonly busy = signal(false);

  /**
   * Each pool with its total share (a retired member's share counts as given), whether it totals 100.00, and each
   * member's cut of the pot (none when the pool is unbalanced or there is no pot).
   */
  protected readonly rows = computed(() => {
    const totals = this.poolCuts.totals();
    const cutsOf = this.poolCuts.byPool();
    return this.pools.list().map((pool: Pool) => {
      const total = totals.get(pool.name) ?? 0;
      const raw = cutsOf.get(pool.name) ?? {};
      const cut: Record<string, string> = Object.fromEntries(Object.entries(raw).map(([k, v]) => [k, bigMoney(v)]));
      return { pool, total: percent(total), balanced: total === 10000, cuts: cut };
    });
  });

  /**
   * Downloads the pools as CSV: a header line, then one line per member — pools in the order added, members in the
   * order added — a member pool as pool:<name>, the cut as its row shows it (empty when none).
   */
  protected exportCsv(): void {
    const lines = [['pool', 'member', 'share', 'cut']];
    for (const p of this.rows()) {
      for (const m of p.pool.members) {
        lines.push([
          p.pool.name,
          m.memberPool !== null ? `pool:${m.memberPool}` : m.name,
          m.share,
          p.cuts[this.key(m)] ?? '',
        ]);
      }
    }
    const text = lines.map((l) => l.map(csvValue).join(',') + '\n').join('');
    const url = URL.createObjectURL(new Blob([text], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `pools-${this.session.sheet()?.id ?? 'sheet'}.csv`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected key(m: PoolMember): string {
    return memberKey(m);
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected choice(pool: string): Choice {
    return this.choices()[pool] ?? { person: '', share: '', from: '', to: '' };
  }

  protected setChoice(pool: string, field: keyof Choice, v: string): void {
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
    const { person, share, from, to } = this.choice(pool);
    if (!person) {
      this.setRowError(pool, 'Choose a person or a pool.');
      return;
    }
    const c = cents(share);
    if (c === null || c <= 0 || c > 10000) {
      this.setRowError(pool, 'A share is more than 0.00 and at most 100.00, with at most two decimals.');
      return;
    }
    if (from && to && to < from) {
      this.setRowError(pool, "A membership's to-date must be on or after its from-date.");
      return;
    }
    if (this.pools.list().find((p) => p.name === pool)?.members.some((m) => memberKey(m) === person)) {
      this.setRowError(pool, 'That member is already in the pool.');
      return;
    }
    this.busy.set(true);
    try {
      await this.pools.addMember(sheet.id, this.session.user() ?? '', pool, person, share.trim(), from, to);
      this.choices.update((ch) => ({ ...ch, [pool]: { person: '', share: '', from: '', to: '' } }));
    } catch (err) {
      this.setRowError(pool, this.reason(err) || 'The member could not be added.');
    } finally {
      this.busy.set(false);
    }
  }
}

/** A CSV value: wrapped in double quotes (any quote inside doubled) when it holds a comma, a quote or a line break. */
function csvValue(v: string): string {
  return /[",\r\n]/.test(v) ? `"${v.replace(/"/g, '""')}"` : v;
}
