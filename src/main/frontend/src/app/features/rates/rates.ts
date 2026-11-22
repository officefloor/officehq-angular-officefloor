import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { GRADES, Grade } from '../../core/people.service';
import { RATE_PATTERN, RatesService } from '../../core/rates.service';

// The rate for each grade on the loaded sheet: a form to set one, and each grade's current rate
// (n/a when it has none). Re-reads the rates from the store whenever the sheet is (re)loaded.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form (submit)="submit($event)" aria-label="Rate">
        <label for="rate-form-grade">Grade</label>
        <select
          id="rate-form-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set(asGrade($event)); error.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <label for="rate-form-pct">Rate (%)</label>
        <input
          id="rate-form-pct"
          data-testid="rate-form-pct"
          inputmode="decimal"
          [value]="pct()"
          (input)="pct.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
      </form>
      @if (error(); as err) {
        <p role="alert" data-testid="rate-form-error">{{ err }}</p>
      }
      @if (listError(); as err) {
        <p role="alert" data-testid="rates-error">{{ err }}</p>
      }
      <table data-testid="rates-list">
        <thead>
          <tr>
            <th scope="col">Grade</th>
            <th scope="col">Rate (%)</th>
          </tr>
        </thead>
        <tbody>
          @for (g of grades; track g) {
            @if (rates.byGrade().get(g); as r) {
              <tr [attr.data-testid]="'rate-row-' + g + '-start'">
                <td data-testid="rate-grade">{{ g }}</td>
                <td [attr.data-testid]="'rate-current-' + g"><span data-testid="rate-pct">{{ r }}</span></td>
              </tr>
            } @else {
              <tr>
                <td>{{ g }}</td>
                <td [attr.data-testid]="'rate-current-' + g">n/a</td>
              </tr>
            }
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Rates {
  private readonly session = inject(Session);
  private readonly sheets = inject(SheetService);
  protected readonly rates = inject(RatesService);

  protected readonly grades = GRADES;
  protected readonly grade = signal<Grade>('A');
  protected readonly pct = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly listError = signal<string | null>(null);

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.error.set(null);
      this.listError.set(null);
      if (sheet) {
        this.rates.reload(sheet.id).catch(() => this.listError.set('The rates could not be loaded.'));
      }
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected asGrade(event: Event): Grade {
    const v = (event.target as HTMLSelectElement).value;
    return (GRADES as readonly string[]).includes(v) ? (v as Grade) : 'A';
  }

  protected async submit(event: Event): Promise<void> {
    event.preventDefault();
    this.error.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.error.set('Load a sheet first.');
      return;
    }
    const pct = this.pct().trim();
    if (!pct) {
      this.error.set('Type a rate.');
      return;
    }
    if (!RATE_PATTERN.test(pct)) {
      this.error.set('The rate must be a percent, 0.00 or more, with at most two decimals.');
      return;
    }
    try {
      await this.rates.set(sheet.id, user, this.grade(), pct);
      this.pct.set('');
    } catch (e) {
      const msg = e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
      this.error.set(msg ?? 'The rate could not be set.');
    }
  }
}
