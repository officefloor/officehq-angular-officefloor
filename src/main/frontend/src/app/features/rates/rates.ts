import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

export interface Rate {
  grade: string;
  /** Percent with two decimals, e.g. "12.50". */
  pct: string;
}

export const GRADES = ['A', 'B', 'C'] as const;

// The sheet's rate per grade: a form to set one, and the rate in force for each grade.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form aria-label="Rate" (submit)="submit($event)">
        <label for="rate-form-grade">Grade</label>
        <select
          id="rate-form-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set(inputValue($event)); error.set(null)"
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
          (input)="pct.set(inputValue($event)); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit" [disabled]="busy()">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>
      <ul data-testid="rates-list">
        @for (g of grades; track g) {
          <li>
            Grade {{ g }}: <span [attr.data-testid]="'rate-current-' + g">{{ byGrade().get(g) ?? 'n/a' }}</span>
            @if (byGrade().get(g); as pct) {
              <span [attr.data-testid]="'rate-row-' + g + '-start'">
                (from start: <span data-testid="rate-pct">{{ pct }}</span>%)
              </span>
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class Rates {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  readonly rates = input.required<Rate[]>();
  /** A rate was set. */
  readonly saved = output<Rate>();

  protected readonly grades = GRADES;
  protected readonly byGrade = computed(() => new Map(this.rates().map((r) => [r.grade, r.pct])));
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected inputValue(e: Event): string {
    return (e.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    this.error.set(null);
    const sheet = this.session.sheet();
    const by = this.session.user();
    if (sheet === null || by === null) {
      this.error.set('Load a sheet first.');
      return;
    }
    const pct = this.pct().trim();
    if (!/^\d{1,3}(\.\d{1,2})?$/.test(pct) || Number(pct) > 100) {
      this.error.set('Enter a rate from 0.00 to 100.00, with at most two decimals.');
      return;
    }
    this.busy.set(true);
    try {
      const r = await firstValueFrom(
        this.http.post<Rate>(`/api/sheets/${encodeURIComponent(sheet)}/rates`, { by, grade: this.grade(), pct }),
      );
      this.pct.set('');
      this.saved.emit(r);
    } catch (err) {
      this.error.set(
        err instanceof HttpErrorResponse && typeof err.error === 'string' && err.error !== ''
          ? err.error
          : 'The rate could not be set.',
      );
    } finally {
      this.busy.set(false);
    }
  }
}
