import { Component, computed, inject, signal } from '@angular/core';
import { GRADES, Session } from '../../core/session';

// The sheet's rates: each grade's rate in force on the sheet's today, every rate set (by grade and from-date, with its to-date),
// and the form that sets one.
@Component({
  selector: 'app-rates',
  template: `
    <section aria-labelledby="rates-heading">
      <h2 id="rates-heading">Rates</h2>
      <form (submit)="save($event)" aria-label="Set rate">
        <label for="rate-form-grade">Grade</label>
        <select
          id="rate-form-grade"
          data-testid="rate-form-grade"
          [value]="grade()"
          (change)="grade.set($any($event.target).value); error.set(null)"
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
          (input)="pct.set($any($event.target).value); error.set(null)"
        />
        <label for="rate-form-from">From (blank: always)</label>
        <input
          id="rate-form-from"
          type="date"
          data-testid="rate-form-from"
          [value]="from()"
          (input)="from.set($any($event.target).value); error.set(null)"
        />
        <label for="rate-form-to">To (blank: no end)</label>
        <input
          id="rate-form-to"
          type="date"
          data-testid="rate-form-to"
          [value]="to()"
          (input)="to.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="rate-form-submit">Set rate</button>
        @if (error(); as err) {
          <p role="alert" data-testid="rate-form-error">{{ err }}</p>
        }
      </form>
      <form (submit)="preview($event)" aria-label="Preview rate">
        <label for="rate-preview-grade">Preview grade</label>
        <select
          id="rate-preview-grade"
          data-testid="rate-preview-grade"
          [value]="previewGrade()"
          (change)="previewGrade.set($any($event.target).value); clearPreview()"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === previewGrade()">{{ g }}</option>
          }
        </select>
        <label for="rate-preview-pct">Candidate rate (%)</label>
        <input
          id="rate-preview-pct"
          data-testid="rate-preview-pct"
          inputmode="decimal"
          [value]="previewPct()"
          (input)="previewPct.set($any($event.target).value); clearPreview()"
        />
        <button type="submit" data-testid="rate-preview">Preview</button>
        @if (previewError(); as err) {
          <p role="alert" data-testid="rate-preview-error">{{ err }}</p>
        }
        @if (previewResult(); as r) {
          <p aria-live="polite">
            Claims changing: <span data-testid="rate-preview-count">{{ r.count }}</span>;
            difference: <span data-testid="rate-preview-diff">{{ r.diff }}</span>
          </p>
        }
      </form>
      <table>
        <caption>In force today</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (r of current(); track r.grade) {
            <tr>
              <th scope="row">{{ r.grade }}</th>
              <td [attr.data-testid]="'rate-current-' + r.grade">{{ r.rate ?? 'n/a' }}</td>
            </tr>
          }
        </tbody>
      </table>
      <table>
        <caption>All rates</caption>
        <thead>
          <tr><th scope="col">Grade</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Rate (%)</th></tr>
        </thead>
        <tbody>
          @for (r of history(); track r.grade + '-' + (r.from ?? 'start')) {
            <tr [attr.data-testid]="'rate-row-' + r.grade + '-' + (r.from ?? 'start')">
              <th scope="row">{{ r.grade }}</th>
              <td data-testid="rate-from">{{ r.from ?? 'always' }}</td>
              <td data-testid="rate-to">{{ r.to ?? '' }}</td>
              <td data-testid="rate-pct">{{ r.rate }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Rates {
  private readonly session = inject(Session);
  protected readonly grades = GRADES;
  /** Each grade with its rate in force on the sheet's today, or null when none is. */
  protected readonly current = computed(() => {
    const rates = this.session.sheet()?.rates ?? [];
    return GRADES.map((grade) => ({ grade, rate: rates.find((r) => r.grade === grade)?.rate ?? null }));
  });
  /** Every rate set on the sheet, by grade then from-date. */
  protected readonly history = computed(() => this.session.sheet()?.rateHistory ?? []);
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly previewGrade = signal<string>('A');
  protected readonly previewPct = signal('');
  protected readonly previewResult = signal<{ count: number; diff: string } | null>(null);
  protected readonly previewError = signal<string | null>(null);
  private previewing = false;

  protected clearPreview(): void {
    this.previewResult.set(null);
    this.previewError.set(null);
  }

  /** Preview the candidate rate for the grade: nothing is saved. */
  protected async preview(event: Event): Promise<void> {
    event.preventDefault();
    if (this.previewing) return;
    this.previewing = true;
    this.clearPreview();
    try {
      this.previewResult.set(await this.session.previewRate(this.previewGrade(), this.previewPct()));
    } catch (e) {
      this.previewError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.previewing = false;
    }
  }

  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.setRate(this.grade(), this.pct(), this.from(), this.to());
      this.pct.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
