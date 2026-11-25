import { Grades } from '../grades/grades';
import { FigPipe } from '../../core/locale';
import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { Claims, money } from '../claims/claims';
import { People, gradeOn } from '../people/people';
import { Settings } from '../settings/settings';
import { RateChain, Rates, claimDueCents } from './rates';

const RATE = /^\d+(\.\d{1,2})?$/;

/** A what-if on a grade's rate: how many OPEN and PENDING claims of people on the grade (on the
 *  claim's date) would show a different due if the candidate rate applied to the grade on every
 *  date, and the sum of the differences. Nothing is saved. */
@Component({
  selector: 'app-rate-preview',
  imports: [FigPipe],
  template: `
    <form (submit)="submit($event)" aria-label="Preview rate">
      <label for="rate-preview-grade">Grade</label>
      <select id="rate-preview-grade" data-testid="rate-preview-grade" (change)="onGrade($event)" (input)="onGrade($event)">
        @for (g of grades(); track g) {
          <option [value]="g" [selected]="g === grade()">{{ g }}</option>
        }
      </select>
      <label for="rate-preview-pct">Candidate rate (%)</label>
      <input
        id="rate-preview-pct"
        data-testid="rate-preview-pct"
        inputmode="decimal"
        [value]="pct()"
        (input)="onPct($event)"
      />
      <button type="submit" data-testid="rate-preview">Preview</button>
      @if (error()) {
        <p role="alert" data-testid="rate-preview-error">{{ error() }}</p>
      }
      @if (result(); as r) {
        <p aria-live="polite">
          Claims changed: <span data-testid="rate-preview-count">{{ r.count }}</span>;
          difference: <span data-testid="rate-preview-diff">{{ (r.diff) | fig }}</span>
        </p>
      }
    </form>
  `,
})
export class RatePreview {
  private readonly session = inject(Session);
  private readonly rates = inject(Rates);
  private readonly people = inject(People);
  private readonly claims = inject(Claims);
  private readonly settings = inject(Settings);
  protected readonly grades = inject(Grades).codes;
  protected readonly grade = signal<string>('A');
  protected readonly pct = signal('');
  protected readonly error = signal('');
  protected readonly result = signal<{ count: number; diff: string } | null>(null);

  constructor() {
    // a result belongs to the sheet as it was loaded
    effect(() => {
      this.session.sheetId();
      this.session.loads();
      this.result.set(null);
    });
  }

  protected onGrade(e: Event): void {
    this.grade.set((e.target as HTMLSelectElement).value);
    this.error.set('');
    this.result.set(null);
  }

  protected onPct(e: Event): void {
    this.pct.set((e.target as HTMLInputElement).value);
    this.error.set('');
    this.result.set(null);
  }

  protected submit(e: Event): void {
    e.preventDefault();
    this.error.set('');
    this.result.set(null);
    const pct = this.pct().trim();
    if (!RATE.test(pct)) {
      this.error.set('Enter a rate of 0.00 or more, with up to two decimals.');
      return;
    }
    const grade = this.grade();
    const current = this.rates.chain();
    const candidate: RateChain = [
      [...this.rates.list().filter((r) => r.grade !== grade), { grade, rate: pct, from: null, to: null }],
      ...this.rates.inherited(),
    ];
    const floor = this.settings.floorOn();
    const late = this.settings.late();
    const people = new Map(this.people.list().map((p) => [p.id, p]));
    let count = 0;
    let diff = 0;
    for (const c of this.claims.list()) {
      if (c.status !== 'OPEN' && c.status !== 'PENDING') continue;
      const p = people.get(c.personId);
      if (!p) continue;
      const g = gradeOn(p, c.date);
      if (g !== grade) continue;
      const was = claimDueCents(c, g, current, floor, late);
      const now = claimDueCents(c, g, candidate, floor, late);
      if (was === now) continue;
      count++;
      diff += (now ?? 0) - (was ?? 0);
    }
    this.result.set({ count, diff: money(diff) });
  }
}
