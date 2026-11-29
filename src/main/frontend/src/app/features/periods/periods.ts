import { Component, computed, inject, signal } from '@angular/core';
import { ClaimsStore, counts, figureCents } from '../claims/claims-store';
import { PeopleStore } from '../people/people-store';
import { RatesStore, fixed2 } from '../rates/rates-store';
import { DATE, PeriodsStore } from './periods-store';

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
            <tr><th scope="col">Name</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Due total</th></tr>
          </thead>
          <tbody>
            @for (p of store.periods(); track p.id) {
              <tr [attr.data-testid]="'period-row-' + p.name">
                <th scope="row" data-testid="period-name">{{ p.name }}</th>
                <td data-testid="period-from">{{ p.from }}</td>
                <td data-testid="period-to">{{ p.to }}</td>
                <td class="num" data-testid="period-due-total">{{ dueTotal().get(p.id) ?? '0.00' }}</td>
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
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  /**
   * Each period's due-total with two decimals: the figures of the claims that count whose date falls
   * in it (a claim with no figure is skipped).
   */
  protected readonly dueTotal = computed(() => {
    const grades = new Map(this.people.people().map((p) => [p.id, p.grade]));
    const totals = new Map<number, bigint>();
    for (const c of this.claims.claims()) {
      if (!counts(c.status)) continue;
      const period = this.store.periodOf(c.date);
      const grade = grades.get(c.personId);
      if (!period || grade === undefined) continue;
      const figure = figureCents(c, this.rates.rateOn(grade, c.date));
      if (figure !== null) totals.set(period.id, (totals.get(period.id) ?? 0n) + figure);
    }
    return new Map([...totals].map(([id, cents]) => [id, fixed2(cents)]));
  });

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
