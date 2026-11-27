import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Period, Session } from '../../core/session';
import { ImportOpenings } from './import-openings';

// The sheet's periods, each with its due-total, and the form that adds one.
@Component({
  imports: [FigurePipe, ImportOpenings],
  selector: 'app-periods',
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>

      <form aria-label="Add period" (submit)="submit($event)">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set(value($event)); error.set(null)"
        />
        <label for="period-form-from">From (yyyy-mm-dd)</label>
        <input
          id="period-form-from"
          data-testid="period-form-from"
          placeholder="yyyy-mm-dd"
          [value]="from()"
          (input)="from.set(value($event)); error.set(null)"
        />
        <label for="period-form-to">To (yyyy-mm-dd)</label>
        <input
          id="period-form-to"
          data-testid="period-form-to"
          placeholder="yyyy-mm-dd"
          [value]="to()"
          (input)="to.set(value($event)); error.set(null)"
        />
        <label for="period-form-cap">Open claims cap per person (blank for none)</label>
        <input
          id="period-form-cap"
          data-testid="period-form-cap"
          inputmode="numeric"
          [value]="cap()"
          (input)="cap.set(value($event)); error.set(null)"
        />
        <button type="submit" data-testid="period-form-submit" [disabled]="saving()">Add period</button>
        @if (error(); as err) {
          <p role="alert" data-testid="period-form-error">{{ err | figure }}</p>
        }
      </form>

      <form aria-label="Generate monthly periods" (submit)="generate($event)">
        <label for="period-generate-from">Generate from (yyyy-mm-dd)</label>
        <input
          id="period-generate-from"
          data-testid="period-generate-from"
          placeholder="yyyy-mm-dd"
          [value]="genFrom()"
          (input)="genFrom.set(value($event)); genError.set(null)"
        />
        <label for="period-generate-to">Generate to (yyyy-mm-dd)</label>
        <input
          id="period-generate-to"
          data-testid="period-generate-to"
          placeholder="yyyy-mm-dd"
          [value]="genTo()"
          (input)="genTo.set(value($event)); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate" [disabled]="generating()">Generate monthly periods</button>
        @if (generated() !== null) {
          <p role="status">Made: <span data-testid="period-generated">{{ generated() | figure }}</span></p>
        }
        @if (genError(); as err) {
          <p role="alert" data-testid="period-generate-error">{{ err | figure }}</p>
        }
      </form>

      <form aria-label="Generate a fiscal year's monthly periods" (submit)="generateFy($event)">
        <label for="period-generate-fy-year">Fiscal year (yyyy, as in FY2026)</label>
        <input
          id="period-generate-fy-year"
          data-testid="period-generate-fy-year"
          inputmode="numeric"
          [value]="fyYear()"
          (input)="fyYear.set(value($event)); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate-fy" [disabled]="generating()">Generate fiscal year</button>
      </form>

      <form aria-label="Roll a fiscal year over" (submit)="rollover($event)">
        <label for="rollover-year">Roll over fiscal year (yyyy, as in FY2026)</label>
        <input
          id="rollover-year"
          data-testid="rollover-year"
          inputmode="numeric"
          [value]="rollYear()"
          (input)="rollYear.set(value($event)); rollError.set(null)"
        />
        <button type="submit" data-testid="rollover" [disabled]="rolling()">Roll year over</button>
        <button type="button" data-testid="rollover-undo" [disabled]="rolling()" (click)="undoRollover()">
          Undo last rollover
        </button>
        @if (rolled() !== null) {
          <p role="status">Periods made: <span data-testid="rollover-made">{{ rolled() | figure }}</span></p>
        }
        @if (rollError(); as err) {
          <p role="alert" data-testid="rollover-error">{{ err | figure }}</p>
        }
      </form>

      <form aria-label="Generate a year's quarterly periods" (submit)="generateQuarters($event)">
        <label for="period-generate-quarters-year">Calendar year (yyyy)</label>
        <input
          id="period-generate-quarters-year"
          data-testid="period-generate-quarters-year"
          inputmode="numeric"
          [value]="qYear()"
          (input)="qYear.set(value($event)); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate-quarters" [disabled]="generating()">Generate quarters</button>
      </form>

      <table>
        <caption>Periods</caption>
        <thead>
          <tr>
            <th scope="col">Name</th>
            <th scope="col">From</th>
            <th scope="col">To</th>
            <th scope="col">Due-total</th>
            <th scope="col">Closed</th>
            <th scope="col">Fiscal year</th>
            <th scope="col">Cap</th>
            <th scope="col">Locked</th>
            <th scope="col">Claims</th>
            <th scope="col">Actions</th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr [attr.data-testid]="'period-row-' + p.name">
              <th scope="row" data-testid="period-name">{{ p.name | figure }}</th>
              <td data-testid="period-from">{{ p.from | figure }}</td>
              <td data-testid="period-to">{{ p.to | figure }}</td>
              <td data-testid="period-due-total">{{ p.dueTotal | figure }}</td>
              <td data-testid="period-closed">{{ (p.closed ? 'yes' : p.soft ? 'soft' : 'no') | figure }}</td>
              <td data-testid="period-fy">{{ p.fy | figure }}</td>
              <td data-testid="period-cap">{{ (p.cap ?? '') | figure }}</td>
              <td data-testid="period-locked">{{ (p.locked ? 'yes' : 'no') | figure }}</td>
              <td data-testid="period-claims-count">{{ p.claimsCount | figure }}</td>
              <td>
                <button
                  type="button"
                  data-testid="period-close"
                  [disabled]="busy() === p.name"
                  [attr.aria-label]="'Close period ' + p.name"
                  (click)="close(p.name)"
                >
                  Close
                </button>
                <button
                  type="button"
                  data-testid="period-soft-close"
                  [disabled]="busy() === p.name"
                  [attr.aria-label]="'Soft-close period ' + p.name"
                  (click)="softClose(p.name)"
                >
                  Soft-close
                </button>
                <button
                  type="button"
                  data-testid="period-reopen"
                  [disabled]="busy() === p.name"
                  [attr.aria-label]="'Reopen period ' + p.name"
                  (click)="reopen(p.name)"
                >
                  Reopen
                </button>
                <button
                  type="button"
                  data-testid="period-lock"
                  [disabled]="busy() === p.name"
                  [attr.aria-label]="'Lock period ' + p.name"
                  (click)="lock(p.name, true)"
                >
                  Lock
                </button>
                <button
                  type="button"
                  data-testid="period-unlock"
                  [disabled]="busy() === p.name"
                  [attr.aria-label]="'Unlock period ' + p.name"
                  (click)="lock(p.name, false)"
                >
                  Unlock
                </button>
                @if (rowErrors()[p.name]; as err) {
                  <p role="alert" data-testid="period-error">{{ err | figure }}</p>
                }
              </td>
            </tr>
          } @empty {
            <tr><td colspan="9">No periods.</td></tr>
          }
        </tbody>
      </table>

      <app-import-openings [sheetId]="sheetId()" />
    </section>
  `,
})
export class Periods {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly periods = input.required<Period[]>();

  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly cap = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly rowErrors = signal<Record<string, string>>({});
  protected readonly busy = signal<string | null>(null);
  protected readonly genFrom = signal('');
  protected readonly genTo = signal('');
  protected readonly genError = signal<string | null>(null);
  protected readonly generated = signal<number | null>(null);
  protected readonly generating = signal(false);
  protected readonly fyYear = signal('');
  protected readonly qYear = signal('');
  protected readonly rollYear = signal('');
  protected readonly rolled = signal<number | null>(null);
  protected readonly rollError = signal<string | null>(null);
  protected readonly rolling = signal(false);

  constructor() {
    // a different sheet clears the form
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.name.set('');
        this.from.set('');
        this.to.set('');
        this.error.set(null);
        this.rowErrors.set({});
        this.genFrom.set('');
        this.genTo.set('');
        this.fyYear.set('');
        this.qYear.set('');
        this.genError.set(null);
        this.generated.set(null);
        this.rollYear.set('');
        this.rolled.set(null);
        this.rollError.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected close(name: string): Promise<void> {
    return this.act(name, () => this.session.closePeriod(name));
  }

  protected softClose(name: string): Promise<void> {
    return this.act(name, () => this.session.softClosePeriod(name));
  }

  protected lock(name: string, lock: boolean): Promise<void> {
    return this.act(name, () => this.session.lockPeriod(name, lock));
  }

  protected reopen(name: string): Promise<void> {
    return this.act(name, () => this.session.reopenPeriod(name));
  }

  private async act(name: string, run: () => Promise<string | null>): Promise<void> {
    if (this.busy()) return;
    this.rowErrors.update(({ [name]: _, ...rest }) => rest);
    this.busy.set(name);
    try {
      const err = await run();
      if (err) this.rowErrors.update((r) => ({ ...r, [name]: err }));
    } finally {
      this.busy.set(null);
    }
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      const err = await this.session.addPeriod({ name: this.name(), from: this.from(), to: this.to(), cap: this.cap() });
      if (err) this.error.set(err);
      else {
        this.name.set('');
        this.from.set('');
        this.to.set('');
        this.cap.set('');
      }
    } finally {
      this.saving.set(false);
    }
  }

  protected async generate(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    this.generating.set(true);
    try {
      const result = await this.session.generatePeriods({ from: this.genFrom(), to: this.genTo() });
      if (typeof result === 'string') this.genError.set(result);
      else this.generated.set(result);
    } finally {
      this.generating.set(false);
    }
  }

  protected async generateFy(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    this.generating.set(true);
    try {
      const result = await this.session.generateFiscalYear(this.fyYear());
      if (typeof result === 'string') this.genError.set(result);
      else this.generated.set(result);
    } finally {
      this.generating.set(false);
    }
  }

  protected async rollover(e: Event): Promise<void> {
    e.preventDefault();
    if (this.rolling()) return;
    this.rollError.set(null);
    this.rolled.set(null);
    this.rolling.set(true);
    try {
      const result = await this.session.rollover(this.rollYear());
      if (typeof result === 'string') this.rollError.set(result);
      else this.rolled.set(result);
    } finally {
      this.rolling.set(false);
    }
  }

  protected async undoRollover(): Promise<void> {
    if (this.rolling()) return;
    this.rollError.set(null);
    this.rolled.set(null);
    this.rolling.set(true);
    try {
      const err = await this.session.undoRollover();
      if (err) this.rollError.set(err);
    } finally {
      this.rolling.set(false);
    }
  }

  protected async generateQuarters(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    this.generating.set(true);
    try {
      const result = await this.session.generateQuarters(this.qYear());
      if (typeof result === 'string') this.genError.set(result);
      else this.generated.set(result);
    } finally {
      this.generating.set(false);
    }
  }
}
