import { HttpErrorResponse } from '@angular/common/http';
import { Component, WritableSignal, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { FigurePipe } from '../../core/locale';
import { Claims } from '../claims/claims.service';
import { People } from '../people/people.service';
import { Settings } from '../settings/settings.service';
import { PeriodAction, Periods } from './periods.service';

const DATE = /^\d{4}-\d{2}-\d{2}$/;

// The sheet's periods: a form that adds one (a name and its from and to dates, inclusive), and each
// period with its due-total — the figures of the claims that count whose due-by falls in it.
@Component({
  selector: 'app-periods',
  imports: [FigurePipe],
  template: `
    <section aria-labelledby="periods-heading">
      <h2 id="periods-heading">Periods</h2>
      <form (submit)="submit($event)" aria-label="Add a period">
        <label for="period-form-name">Name</label>
        <input id="period-form-name" data-testid="period-form-name" [value]="name()" (input)="onField($event, name)" />
        <label for="period-form-from">From</label>
        <input
          id="period-form-from"
          type="date"
          data-testid="period-form-from"
          [value]="from()"
          (input)="onField($event, from)"
        />
        <label for="period-form-to">To</label>
        <input
          id="period-form-to"
          type="date"
          data-testid="period-form-to"
          [value]="to()"
          (input)="onField($event, to)"
        />
        <label for="period-form-cap">Open claims cap per person (blank for none)</label>
        <input
          id="period-form-cap"
          data-testid="period-form-cap"
          inputmode="numeric"
          [value]="cap()"
          (input)="onField($event, cap)"
        />
        <button type="submit" data-testid="period-form-submit" [disabled]="busy()">Add period</button>
        @if (error(); as err) {
          <p role="alert" data-testid="period-form-error">{{ err }}</p>
        }
      </form>
      <form (submit)="generate($event)" aria-label="Generate monthly periods">
        <label for="period-generate-from">Generate from</label>
        <input
          id="period-generate-from"
          type="date"
          data-testid="period-generate-from"
          [value]="genFrom()"
          (input)="onGenField($event, genFrom)"
        />
        <label for="period-generate-to">Generate to</label>
        <input
          id="period-generate-to"
          type="date"
          data-testid="period-generate-to"
          [value]="genTo()"
          (input)="onGenField($event, genTo)"
        />
        <button type="submit" data-testid="period-generate" [disabled]="generating()">Generate monthly periods</button>
      </form>
      <form (submit)="generateQuarters($event)" aria-label="Generate a year's quarterly periods">
        <label for="period-generate-quarters-year">Quarters of year (yyyy)</label>
        <input
          id="period-generate-quarters-year"
          data-testid="period-generate-quarters-year"
          inputmode="numeric"
          [value]="genQuarterYear()"
          (input)="onGenField($event, genQuarterYear)"
        />
        <button type="submit" data-testid="period-generate-quarters" [disabled]="generating()">Generate quarters</button>
      </form>
      <form (submit)="generateFy($event)" aria-label="Generate a fiscal year's monthly periods">
        <label for="period-generate-fy-year">Fiscal year (yyyy)</label>
        <input
          id="period-generate-fy-year"
          data-testid="period-generate-fy-year"
          inputmode="numeric"
          [value]="genFy()"
          (input)="onGenField($event, genFy)"
        />
        <button type="submit" data-testid="period-generate-fy" [disabled]="generating()">Generate fiscal year</button>
        @if (generated() !== null) {
          <p role="status">Made <span data-testid="period-generated">{{ generated() }}</span> periods.</p>
        }
        @if (genError(); as err) {
          <p role="alert" data-testid="period-generate-error">{{ err }}</p>
        }
      </form>
      <form (submit)="rollover($event)" aria-label="Roll a fiscal year over">
        <label for="rollover-year">Roll over fiscal year (yyyy)</label>
        <input
          id="rollover-year"
          data-testid="rollover-year"
          inputmode="numeric"
          [value]="rolloverYear()"
          (input)="onRolloverField($event)"
        />
        <button type="submit" data-testid="rollover" [disabled]="rolling()">Roll year over</button>
        <button type="button" data-testid="rollover-undo" [disabled]="rolling()" (click)="rolloverUndo()">
          Undo last rollover
        </button>
        @if (rolloverMade() !== null) {
          <p role="status">Made <span data-testid="rollover-made">{{ rolloverMade() }}</span> periods.</p>
        }
        @if (rolloverError(); as err) {
          <p role="alert" data-testid="rollover-error">{{ err }}</p>
        }
      </form>
      <form (submit)="importOpenings($event)" aria-label="Paste opening balances">
        <label for="opening-import">Opening balances (one name,period,amount per line)</label>
        <textarea
          id="opening-import"
          data-testid="opening-import"
          rows="3"
          [value]="openingText()"
          (input)="onOpeningField($event)"
        ></textarea>
        <button type="submit" data-testid="opening-import-submit" [disabled]="importing()">Paste opening balances</button>
        @if (openingDone() !== null) {
          <p role="status"><span data-testid="opening-import-done">{{ openingDone() }}</span> lines went through.</p>
        }
        @if (openingError(); as err) {
          <p role="alert" data-testid="opening-error">{{ err }}</p>
        }
      </form>
      <button type="button" data-testid="export-periods" (click)="exportCsv()">Export period figures as CSV</button>
      <ul aria-label="Periods of the sheet">
        @for (p of periods.list(); track p.name) {
          <li [attr.data-testid]="'period-row-' + p.name">
            <span data-testid="period-name">{{ p.name }}</span>:
            <span data-testid="period-from">{{ p.from }}</span> to
            <span data-testid="period-to">{{ p.to }}</span>
            (<span data-testid="period-fy">{{ fiscalYear(p.from) }}</span>)
            — cap <span data-testid="period-cap">{{ p.cap ?? '' | fig }}</span>
            — due total
            <span data-testid="period-due-total">{{ claims.shownPeriodDueTotal(p, people.list()) | fig }}</span>
            — claims <span data-testid="period-claims-count">{{ claims.periodClaimsCount(p) }}</span>
            — closed <span data-testid="period-closed">{{ p.closed ? 'yes' : p.soft ? 'soft' : 'no' }}</span>
            <button
              type="button"
              data-testid="period-close"
              [disabled]="p.closed || closing() === p.name"
              (click)="close(p.name)"
            >
              Close
            </button>
            <button
              type="button"
              data-testid="period-soft-close"
              [disabled]="closing() === p.name"
              (click)="softClose(p.name)"
            >
              Soft-close
            </button>
            <button
              type="button"
              data-testid="period-reopen"
              [disabled]="closing() === p.name"
              (click)="reopen(p.name)"
            >
              Reopen
            </button>
            — locked <span data-testid="period-locked">{{ p.locked ? 'yes' : 'no' }}</span>
            <button type="button" data-testid="period-lock" [disabled]="closing() === p.name" (click)="act(p.name, 'lock')">
              Lock
            </button>
            <button
              type="button"
              data-testid="period-unlock"
              [disabled]="closing() === p.name"
              (click)="act(p.name, 'unlock')"
            >
              Unlock
            </button>
            @if (rowError()?.name === p.name) {
              <span role="alert" data-testid="period-error">{{ rowError()?.message }}</span>
            }
          </li>
        }
      </ul>
    </section>
  `,
})
export class PeriodsSection {
  private static readonly ACTIONS: Record<PeriodAction, (periods: Periods, name: string) => Promise<void>> = {
    close: (p, n) => p.close(n),
    'soft-close': (p, n) => p.softClose(n),
    reopen: (p, n) => p.reopen(n),
    lock: (p, n) => p.lock(n),
    unlock: (p, n) => p.unlock(n),
  };
  private static readonly DONE: Record<PeriodAction, string> = {
    close: 'closed',
    'soft-close': 'soft-closed',
    reopen: 'reopened',
    lock: 'locked',
    unlock: 'unlocked',
  };
  protected readonly periods = inject(Periods);
  protected readonly claims = inject(Claims);
  protected readonly people = inject(People);
  private readonly session = inject(Session);
  private readonly settings = inject(Settings);
  protected readonly name = signal('');
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly cap = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);
  protected readonly closing = signal<string | null>(null);
  protected readonly genFrom = signal('');
  protected readonly genTo = signal('');
  protected readonly genFy = signal('');
  protected readonly genQuarterYear = signal('');
  protected readonly generated = signal<number | null>(null);
  protected readonly genError = signal<string | null>(null);
  protected readonly generating = signal(false);
  protected readonly openingText = signal('');
  protected readonly openingDone = signal<number | null>(null);
  protected readonly openingError = signal<string | null>(null);
  protected readonly importing = signal(false);
  protected readonly rolloverYear = signal('');
  protected readonly rolloverMade = signal<number | null>(null);
  protected readonly rolloverError = signal<string | null>(null);
  protected readonly rolling = signal(false);
  protected readonly rowError = signal<{ name: string; message: string } | null>(null);

  constructor() {
    // A newly loaded sheet starts with an empty form.
    effect(() => {
      this.session.loads();
      untracked(() => this.reset());
    });
  }

  protected close(name: string): Promise<void> {
    return this.act(name, 'close');
  }

  protected softClose(name: string): Promise<void> {
    return this.act(name, 'soft-close');
  }

  protected reopen(name: string): Promise<void> {
    return this.act(name, 'reopen');
  }

  protected async act(name: string, action: PeriodAction): Promise<void> {
    if (this.closing()) return;
    this.rowError.set(null);
    this.closing.set(name);
    try {
      await PeriodsSection.ACTIONS[action](this.periods, name);
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rowError.set({ name, message: refusal ?? `The period could not be ${PeriodsSection.DONE[action]}.` });
    } finally {
      this.closing.set(null);
    }
  }

  protected onField(e: Event, field: WritableSignal<string>): void {
    field.set((e.target as HTMLInputElement).value);
    this.error.set(null);
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return; // a second submit before the first has answered
    this.error.set(null);
    const name = this.name().trim();
    const from = this.from().trim();
    const to = this.to().trim();
    if (!name) {
      this.error.set('Type a name for the period.');
      return;
    }
    if (!DATE.test(from) || !DATE.test(to)) {
      this.error.set('Pick a from-date and a to-date (yyyy-mm-dd).');
      return;
    }
    if (to < from) {
      this.error.set('The to-date must be on or after the from-date.');
      return;
    }
    const cap = this.cap().trim();
    if (cap && (!/^\d+$/.test(cap) || Number(cap) < 1)) {
      this.error.set('The cap must be a whole number of at least 1, or blank for none.');
      return;
    }
    this.busy.set(true);
    try {
      await this.periods.add(name, from, to, cap);
      this.reset();
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.error.set(refusal ?? 'The period could not be added.');
    } finally {
      this.busy.set(false);
    }
  }

  protected onGenField(e: Event, field: WritableSignal<string>): void {
    field.set((e.target as HTMLInputElement).value);
    this.genError.set(null);
  }

  protected async generate(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    const from = this.genFrom().trim();
    const to = this.genTo().trim();
    if ((from && !DATE.test(from)) || (to && !DATE.test(to))) {
      this.genError.set('Pick a from-date and a to-date (yyyy-mm-dd).');
      return;
    }
    if (from && to && to < from) {
      this.genError.set('The to-date must be on or after the from-date.');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.periods.generate(from, to));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.genError.set(refusal ?? 'The periods could not be generated.');
    } finally {
      this.generating.set(false);
    }
  }

  protected onOpeningField(e: Event): void {
    this.openingText.set((e.target as HTMLTextAreaElement).value);
    this.openingError.set(null);
  }

  protected async importOpenings(e: Event): Promise<void> {
    e.preventDefault();
    if (this.importing()) return;
    this.openingError.set(null);
    this.openingDone.set(null);
    const text = this.openingText();
    if (!text.trim()) {
      this.openingError.set('Paste at least one line of name,period,amount.');
      return;
    }
    this.importing.set(true);
    try {
      this.openingDone.set(await this.periods.importOpenings(text));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.openingError.set(refusal ?? 'The opening balances could not be pasted.');
    } finally {
      this.importing.set(false);
    }
  }

  protected onRolloverField(e: Event): void {
    this.rolloverYear.set((e.target as HTMLInputElement).value);
    this.rolloverError.set(null);
  }

  protected async rollover(e: Event): Promise<void> {
    e.preventDefault();
    if (this.rolling()) return;
    this.rolloverError.set(null);
    this.rolloverMade.set(null);
    const year = this.rolloverYear().trim();
    if (!/^\d{4}$/.test(year)) {
      this.rolloverError.set('The year must be a year (yyyy).');
      return;
    }
    this.rolling.set(true);
    try {
      this.rolloverMade.set(await this.periods.rollover(year));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rolloverError.set(refusal ?? 'The year could not be rolled over.');
    } finally {
      this.rolling.set(false);
    }
  }

  protected async rolloverUndo(): Promise<void> {
    if (this.rolling()) return;
    this.rolloverError.set(null);
    this.rolloverMade.set(null);
    this.rolling.set(true);
    try {
      await this.periods.rolloverUndo();
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.rolloverError.set(refusal ?? 'The rollover could not be undone.');
    } finally {
      this.rolling.set(false);
    }
  }

  /**
   * Download the period figures as CSV: a header, then one line per person and period, people in list
   * order and periods in the order added, with the due-total and carried figures as the rows show them.
   */
  protected async exportCsv(): Promise<void> {
    await this.session.settled();
    const all = this.periods.list();
    const added = all
      .map((p, i) => ({ p, i }))
      .sort((a, b) => (a.p.added ?? 0) - (b.p.added ?? 0) || a.i - b.i)
      .map((e) => e.p);
    const lines = [['person', 'period', 'figure', 'carried']];
    for (const person of this.people.list()) {
      const who = { id: person.id, grades: person.grades };
      for (const p of added) {
        lines.push([
          person.name,
          p.name,
          this.claims.shownPersonPeriodDueTotal(p, who),
          this.claims.personPeriodCarried(p, all, who),
        ]);
      }
    }
    const field = (v: string) => (/[",\r\n]/.test(v) ? `"${v.replace(/"/g, '""')}"` : v);
    const csv = lines.map((l) => l.map(field).join(',') + '\n').join('');
    const url = URL.createObjectURL(new Blob([csv], { type: 'text/csv;charset=utf-8' }));
    const a = document.createElement('a');
    a.href = url;
    a.download = `periods-${this.session.sheet()?.id ?? 'sheet'}.csv`;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  protected fiscalYear(date: string): string {
    return Periods.fiscalYear(date, this.settings.fiscalStartMonth());
  }

  protected async generateFy(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    const year = this.genFy().trim();
    if (!/^\d{4}$/.test(year)) {
      this.genError.set('The fiscal year must be a year (yyyy).');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.periods.generateFiscalYear(year));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.genError.set(refusal ?? 'The periods could not be generated.');
    } finally {
      this.generating.set(false);
    }
  }

  protected async generateQuarters(e: Event): Promise<void> {
    e.preventDefault();
    if (this.generating()) return;
    this.genError.set(null);
    this.generated.set(null);
    const year = this.genQuarterYear().trim();
    if (year && !/^\d{4}$/.test(year)) {
      this.genError.set('The year must be a year (yyyy).');
      return;
    }
    this.generating.set(true);
    try {
      this.generated.set(await this.periods.generateQuarters(year));
    } catch (err: unknown) {
      const refusal =
        err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
          ? err.error
          : null;
      this.genError.set(refusal ?? 'The periods could not be generated.');
    } finally {
      this.generating.set(false);
    }
  }

  private reset(): void {
    this.genFrom.set('');
    this.genTo.set('');
    this.genFy.set('');
    this.genQuarterYear.set('');
    this.generated.set(null);
    this.genError.set(null);
    this.rolloverYear.set('');
    this.rolloverMade.set(null);
    this.rolloverError.set(null);
    this.openingText.set('');
    this.openingDone.set(null);
    this.openingError.set(null);
    this.name.set('');
    this.from.set('');
    this.to.set('');
    this.cap.set('');
    this.error.set(null);
    this.rowError.set(null);
  }
}
