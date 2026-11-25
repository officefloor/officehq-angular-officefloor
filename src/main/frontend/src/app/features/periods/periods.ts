import { Component, computed, inject, signal } from '@angular/core';
import { Session } from '../../core/session';

// The sheet's periods, each with its due-total, and the form that adds one.
@Component({
  selector: 'app-periods',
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
        <button type="submit" data-testid="period-form-submit">Add period</button>
        @if (error(); as err) {
          <p role="alert" data-testid="period-form-error">{{ err }}</p>
        }
      </form>
      <table>
        <caption>All periods</caption>
        <thead>
          <tr><th scope="col">Name</th><th scope="col">From</th><th scope="col">To</th><th scope="col">Due-total</th><th scope="col">Closed</th><th scope="col">Actions</th></tr>
        </thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr [attr.data-testid]="'period-row-' + p.name">
              <th scope="row" data-testid="period-name">{{ p.name }}</th>
              <td data-testid="period-from">{{ p.from }}</td>
              <td data-testid="period-to">{{ p.to }}</td>
              <td data-testid="period-due-total">{{ p.dueTotal }}</td>
              <td data-testid="period-closed">{{ p.closed ? 'yes' : 'no' }}</td>
              <td>
                @if (!p.closed) {
                  <button type="button" data-testid="period-close" (click)="close(p.name)"
                    [attr.aria-label]="'Close period ' + p.name">Close</button>
                }
                <button type="button" data-testid="period-reopen" (click)="reopen(p.name)"
                  [attr.aria-label]="'Reopen period ' + p.name">Reopen</button>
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
  protected readonly error = signal<string | null>(null);
  /** A submit is waiting for its answer; a second submit meanwhile is ignored. */
  private busy = false;

  /** The error of the last refused action on each period, by name. */
  protected readonly rowErrors = signal<Record<string, string>>({});

  protected close(name: string): Promise<void> {
    return this.act(name, () => this.session.closePeriod(name));
  }

  protected reopen(name: string): Promise<void> {
    return this.act(name, () => this.session.reopenPeriod(name));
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

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.busy = true;
    this.error.set(null);
    try {
      await this.session.addPeriod(this.name(), this.from(), this.to());
      this.name.set('');
      this.from.set('');
      this.to.set('');
    } catch (e) {
      this.error.set(e instanceof Error ? e.message : String(e));
    } finally {
      this.busy = false;
    }
  }
}
