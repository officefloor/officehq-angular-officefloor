import { FigurePipe } from '../../shared/figure.pipe';
import { Component, computed, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The sheet's periods, each with its due-total, and the form that adds one.
@Component({
  selector: 'app-periods',
  imports: [FigurePipe],
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form (submit)="save($event)" aria-label="Add period">
        <label for="period-form-name">Name</label>
        <input
          id="period-form-name"
          data-testid="period-form-name"
          [value]="name()"
          (input)="name.set($any($event.target).value); error.set(null)"
        />
        <label for="period-form-from">From</label>
        <input
          id="period-form-from"
          type="date"
          data-testid="period-form-from"
          [value]="from()"
          (input)="from.set($any($event.target).value); error.set(null)"
        />
        <label for="period-form-to">To</label>
        <input
          id="period-form-to"
          type="date"
          data-testid="period-form-to"
          [value]="to()"
          (input)="to.set($any($event.target).value); error.set(null)"
        />
        <label for="period-form-cap">Open claims cap per person (blank for none)</label>
        <input
          id="period-form-cap"
          inputmode="numeric"
          data-testid="period-form-cap"
          [value]="cap()"
          (input)="cap.set($any($event.target).value); error.set(null)"
        />
        <button type="submit" data-testid="period-form-submit">Add period</button>
        @if (error(); as err) {
          <p role="alert" data-testid="period-form-error">{{ err }}</p>
        }
      </form>
      <form (submit)="generate($event)" aria-label="Generate monthly periods">
        <label for="period-generate-from">From</label>
        <input
          id="period-generate-from"
          type="date"
          data-testid="period-generate-from"
          [value]="genFrom()"
          (input)="genFrom.set($any($event.target).value); genError.set(null)"
        />
        <label for="period-generate-to">To</label>
        <input
          id="period-generate-to"
          type="date"
          data-testid="period-generate-to"
          [value]="genTo()"
          (input)="genTo.set($any($event.target).value); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate">Generate monthly periods</button>
        @if (generated() !== null) {
          <span role="status">Made <span data-testid="period-generated">{{ generated() }}</span></span>
        }
        @if (genError(); as err) {
          <p role="alert" data-testid="period-generate-error">{{ err }}</p>
        }
      </form>
      <form (submit)="generateFy($event)" aria-label="Generate a fiscal year's periods">
        <label for="period-generate-fy-year">Fiscal year (yyyy)</label>
        <input
          id="period-generate-fy-year"
          inputmode="numeric"
          data-testid="period-generate-fy-year"
          [value]="fyYear()"
          (input)="fyYear.set($any($event.target).value); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate-fy">Generate fiscal year</button>
      </form>
      <form (submit)="rollover($event)" aria-label="Roll a fiscal year over">
        <label for="rollover-year">Roll over fiscal year (yyyy)</label>
        <input
          id="rollover-year"
          inputmode="numeric"
          data-testid="rollover-year"
          [value]="rolloverYear()"
          (input)="rolloverYear.set($any($event.target).value); rolloverError.set(null)"
        />
        <button type="submit" data-testid="rollover">Roll year over</button>
        <button type="button" data-testid="rollover-undo" (click)="rolloverUndo()">Undo last rollover</button>
        @if (rolloverMade() !== null) {
          <span role="status">Made <span data-testid="rollover-made">{{ rolloverMade() }}</span></span>
        }
        @if (rolloverError(); as err) {
          <p role="alert" data-testid="rollover-error">{{ err }}</p>
        }
      </form>
      <form (submit)="generateQuarters($event)" aria-label="Generate a year's quarters">
        <label for="period-generate-quarters-year">Quarters of year (yyyy)</label>
        <input
          id="period-generate-quarters-year"
          inputmode="numeric"
          data-testid="period-generate-quarters-year"
          [value]="quartersYear()"
          (input)="quartersYear.set($any($event.target).value); genError.set(null)"
        />
        <button type="submit" data-testid="period-generate-quarters">Generate quarters</button>
      </form>
      <form (submit)="importOpenings($event)" aria-label="Paste opening balances">
        <label for="opening-import">Opening balances (one per line: name,period,amount)</label>
        <textarea
          id="opening-import"
          data-testid="opening-import"
          rows="4"
          [value]="openingText()"
          (input)="openingText.set($any($event.target).value); openingError.set(null)"
        ></textarea>
        <button type="submit" data-testid="opening-import-submit">Paste opening balances</button>
        @if (openingDone() !== null) {
          <span role="status">Lines through: <span data-testid="opening-import-done">{{ openingDone() }}</span></span>
        }
        @if (openingError(); as err) {
          <p role="alert" data-testid="opening-error">{{ err }}</p>
        }
      </form>
      <table>
        <caption>All periods</caption>
        <thead>
          <tr><th scope="col">Name</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Due-total</th><th scope="col">Closed</th><th scope="col">Fiscal year</th><th scope="col">Cap</th><th scope="col">Locked</th><th scope="col">Claims</th><th scope="col">Actions</th></tr>
        </thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr [attr.data-testid]="'period-row-' + p.name">
              <th scope="row" data-testid="period-name">{{ p.name }}</th>
              <td data-testid="period-from">{{ p.from }}</td>
              <td data-testid="period-to">{{ p.to }}</td>
              <td data-testid="period-due-total">{{ p.dueTotal | figure }}</td>
              <td data-testid="period-closed">{{ p.soft ? 'soft' : p.closed ? 'yes' : 'no' }}</td>
              <td data-testid="period-fy">{{ p.fy }}</td>
              <td data-testid="period-cap">{{ p.cap ?? '' }}</td>
              <td data-testid="period-locked">{{ p.locked ? 'yes' : 'no' }}</td>
              <td data-testid="period-claims-count">{{ p.claimsCount ?? 0 }}</td>
              <td>
                @if (!p.closed || p.soft) {
                  <button type="button" data-testid="period-close" (click)="close(p.name)"
                    [attr.aria-label]="'Close period ' + p.name">Close</button>
                }
                <button type="button" data-testid="period-soft-close" (click)="softClose(p.name)"
                  [attr.aria-label]="'Soft-close period ' + p.name">Soft-close</button>
                <button type="button" data-testid="period-reopen" (click)="reopen(p.name)"
                  [attr.aria-label]="'Reopen period ' + p.name">Reopen</button>
                <button type="button" data-testid="period-lock" (click)="lock(p.name, true)"
                  [attr.aria-label]="'Lock period ' + p.name">Lock</button>
                <button type="button" data-testid="period-unlock" (click)="lock(p.name, false)"
                  [attr.aria-label]="'Unlock period ' + p.name">Unlock</button>
                @if (rowErrors()[p.name]; as err) {
                  <p role="alert" data-testid="period-error">{{ err }}</p>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Periods {
  private readonly session = inject(Session);
  protected readonly periods = computed(() => this.session.sheet()?.periods ?? []);
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly cap = signal('');
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  protected readonly genFrom = signal('');
  protected readonly genTo = signal('');
  protected readonly genError = signal<string | null>(null);
  /** How many periods the last generate made; null while one runs or before any. */
  protected readonly generated = signal<number | null>(null);
  private generating = false;

  /** The error of the last refused action on each period, by name. */
  protected readonly rowErrors = signal<Record<string, string>>({});

  protected close(name: string): Promise<void> {
    return this.act(name, () => this.session.closePeriod(name));
  }

  protected softClose(name: string): Promise<void> {
    return this.act(name, () => this.session.softClosePeriod(name));
  }

  protected reopen(name: string): Promise<void> {
    return this.act(name, () => this.session.reopenPeriod(name));
  }

  protected lock(name: string, lock: boolean): Promise<void> {
    return this.act(name, () => this.session.lockPeriod(name, lock));
  }

  private async act(name: string, action: () => Promise<void>): Promise<void> {
    this.rowErrors.update((errs) => {
      const { [name]: _, ...rest } = errs;
      return rest;
    });
    try {
      await action();
    } catch (e) {
      const message = e instanceof Error ? e.message : String(e);
      this.rowErrors.update((errs) => ({ ...errs, [name]: message }));
    }
  }

  protected async generate(event: Event): Promise<void> {
    event.preventDefault();
    await this.runGenerate(() => this.session.generatePeriods(this.genFrom(), this.genTo()));
  }

  /** Runs a generate, showing how many it made (the old count is gone while it runs) or its error. */
  private async runGenerate(run: () => Promise<number>): Promise<void> {
    if (this.generating) return;
    this.generating = true;
    this.genError.set(null);
    this.generated.set(null);
    try {
      this.generated.set(await run());
    } catch (e) {
      this.genError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.generating = false;
    }
  }

  protected readonly openingText = signal('');
  /** How many lines the last paste of opening balances put through; cleared while the next one runs. */
  protected readonly openingDone = signal<number | null>(null);
  protected readonly openingError = signal<string | null>(null);
  private openingBusy = false;

  protected async importOpenings(event: Event): Promise<void> {
    event.preventDefault();
    if (this.openingBusy) return;
    this.openingBusy = true;
    this.openingDone.set(null);
    this.openingError.set(null);
    try {
      this.openingDone.set(await this.session.importOpenings(this.openingText()));
      this.openingText.set('');
    } catch (e) {
      this.openingError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.openingBusy = false;
    }
  }

  protected readonly fyYear = signal('');

  protected async generateFy(event: Event): Promise<void> {
    event.preventDefault();
    await this.runGenerate(() => this.session.generateFiscalYear(this.fyYear()));
  }

  protected readonly rolloverYear = signal('');
  /** How many periods the last rollover made; null while one runs or before any. */
  protected readonly rolloverMade = signal<number | null>(null);
  protected readonly rolloverError = signal<string | null>(null);
  private rollingOver = false;

  protected async rollover(event: Event): Promise<void> {
    event.preventDefault();
    if (this.rollingOver) return;
    this.rollingOver = true;
    this.rolloverError.set(null);
    this.rolloverMade.set(null);
    try {
      this.rolloverMade.set(await this.session.rollover(this.rolloverYear()));
    } catch (e) {
      this.rolloverError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.rollingOver = false;
    }
  }

  protected async rolloverUndo(): Promise<void> {
    if (this.rollingOver) return;
    this.rollingOver = true;
    this.rolloverError.set(null);
    this.rolloverMade.set(null);
    try {
      await this.session.rolloverUndo();
    } catch (e) {
      this.rolloverError.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.rollingOver = false;
    }
  }

  protected readonly quartersYear = signal('');

  protected async generateQuarters(event: Event): Promise<void> {
    event.preventDefault();
    await this.runGenerate(() => this.session.generateQuarters(this.quartersYear()));
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.addPeriod(this.name(), this.from(), this.to(), this.cap());
      this.name.set('');
      this.from.set('');
      this.to.set('');
      this.cap.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
