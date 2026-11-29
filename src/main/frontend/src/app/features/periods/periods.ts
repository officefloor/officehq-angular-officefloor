import { Component, computed, inject, signal } from '@angular/core';
import { ClaimsStore, claimDueCents, countsLive } from '../claims/claims-store';
import { Session } from '../../core/session';
import { PeopleStore, gradeOn } from '../people/people-store';
import { RatesStore, fixed2 } from '../rates/rates-store';
import { DATE, PeriodsStore } from './periods-store';
import { SettingsStore } from '../settings/settings-store';

// The periods on the sheet: a form that adds one, and each period with the due-total of the claims
// that count whose date falls in it.
@Component({
  selector: 'app-periods',
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form (submit)="submit($event)" class="inline" aria-label="Add period">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)"
        />
        <label for="period-form-from">From (yyyy-mm-dd, blank for today)</label>
        <input
          id="period-form-from"
          data-testid="period-form-from"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set($any($event.target).value); error.set(null)"
        />
        <label for="period-form-to">To (yyyy-mm-dd)</label>
        <input
          id="period-form-to"
          data-testid="period-form-to"
          size="10"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="period-form-submit" [disabled]="busy()">Add period</button>
      </form>
      @if (error(); as err) {
        <p role="alert" class="error" data-testid="period-form-error">{{ err }}</p>
      }
      @if (store.periods().length) {
        <table aria-label="Periods">
          <thead>
            <tr><th scope="col">Name</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Due total</th><th scope="col">Closed</th><th scope="col">Actions</th></tr>
          </thead>
          <tbody>
            @for (p of store.periods(); track p.id) {
              <tr [attr.data-testid]="'period-row-' + p.name">
                <th scope="row" data-testid="period-name">{{ p.name }}</th>
                <td data-testid="period-from">{{ p.from }}</td>
                <td data-testid="period-to">{{ p.to }}</td>
                <td class="num" data-testid="period-due-total">{{ p.closed ? p.closedTotal : (dueTotal().get(p.id) ?? '0.00') }}</td>
                <td data-testid="period-closed">{{ p.closed ? 'yes' : 'no' }}</td>
                <td>
                  @if (!p.closed) {
                    <button type="button" data-testid="period-close" (click)="close(p.id)" [disabled]="closing() === p.id"
                      [attr.aria-label]="'Close period ' + p.name">Close</button>
                  }
                  <button type="button" data-testid="period-reopen" (click)="reopen(p.id)" [disabled]="closing() === p.id"
                    [attr.aria-label]="'Reopen period ' + p.name">Reopen</button>
                  @if (rowErrors().get(p.id); as err) {
                    <p role="alert" class="error" data-testid="period-error">{{ err }}</p>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      }
    </section>
  `,
  styles: `
    .inline { display: flex; gap: 0.5rem; align-items: center; flex-wrap: wrap; }
    .error { color: #b00020; }
    table { border-collapse: collapse; margin-top: 0.5rem; }
    th, td { text-align: left; padding: 0.15rem 0.75rem; border-bottom: 1px solid #ccc; }
    td.num { text-align: right; }
  `,
})
export class Periods {
  protected readonly store = inject(PeriodsStore);
  private readonly claims = inject(ClaimsStore);
  private readonly people = inject(PeopleStore);
  private readonly rates = inject(RatesStore);
  private readonly settings = inject(SettingsStore);
  private readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly closing = signal<number | null>(null);
  protected readonly rowErrors = signal<ReadonlyMap<number, string>>(new Map());

  /**
   * Each period's due-total with two decimals: the figures of the claims that count whose date falls
   * in it, leaving out a held person's open claims (a claim with no figure is skipped).
   */
  protected readonly dueTotal = computed(() => {
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    const held = this.claims.held();
    const floor = this.settings.floorCents();
    const late = {
      terms: Number(this.settings.terms()),
      today: this.session.today(),
      latePct: this.settings.lateHundredths(),
    };
    const totals = new Map<number, bigint>();
    for (const c of this.claims.claims()) {
      if (!countsLive(c, held)) continue;
      const period = this.store.periodOf(c.date);
      const person = persons.get(c.personId);
      if (!period || person === undefined) continue;
      const figure = claimDueCents(c, this.rates.rateOn(gradeOn(person, c.date), c.date), floor, late);
      if (figure !== null) totals.set(period.id, (totals.get(period.id) ?? 0n) + figure);
    }
    return new Map([...totals].map(([id, cents]) => [id, fixed2(cents)]));
  });

  protected close(id: number): Promise<void> {
    return this.act(id, () => this.store.close(id));
  }

  protected reopen(id: number): Promise<void> {
    return this.act(id, () => this.store.reopen(id));
  }

  private async act(id: number, action: () => Promise<void>): Promise<void> {
    if (this.closing() !== null) return;
    this.setRowError(id, null);
    this.closing.set(id);
    try {
      await action();
    } catch (e) {
      this.setRowError(id, e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.closing.set(null);
    }
  }

  private setRowError(id: number, error: string | null): void {
    this.rowErrors.update((errors) => {
      const next = new Map(errors);
      if (error === null) next.delete(id);
      else next.set(id, error);
      return next;
    });
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy()) return;
    this.error.set(null);
    const name = this.name().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    if (!name) {
      this.error.set('Enter a name.');
      return;
    }
    if (from && !DATE.test(from)) {
      this.error.set('Enter a from-date as yyyy-mm-dd.');
      return;
    }
    if (!DATE.test(to)) {
      this.error.set(to ? 'Enter a to-date as yyyy-mm-dd.' : 'Enter a to-date.');
      return;
    }
    this.busy.set(true);
    try {
      await this.store.add(name, from || null, to);
      this.name.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : 'The change could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }
}
