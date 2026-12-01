import { Component, inject, signal } from '@angular/core';
import { COLUMNS, ColumnId, UserColumns } from '../../core/columns';

/** The signed-in user's choice of which people-list columns their screen shows. Saved per user; no audit line. */
@Component({
  selector: 'app-user-columns',
  template: `
    <fieldset>
      <legend>Columns of the people list</legend>
      @for (c of columns; track c) {
        <span>
          <input
            type="checkbox"
            [id]="'column-' + c"
            [attr.data-testid]="'column-' + c"
            [checked]="userColumns.shown()(c)"
            (change)="toggle(c, $event)"
          />
          <label [for]="'column-' + c">{{ c }}</label>
        </span>
      }
      @if (error(); as err) {
        <p role="alert" data-testid="columns-error">{{ err }}</p>
      }
    </fieldset>
  `,
})
export class UserColumnsSection {
  protected readonly userColumns = inject(UserColumns);
  protected readonly columns = COLUMNS;
  protected readonly error = signal<string | null>(null);

  protected async toggle(column: ColumnId, event: Event): Promise<void> {
    this.error.set(null);
    try {
      await this.userColumns.set(column, (event.target as HTMLInputElement).checked);
    } catch {
      this.error.set('The columns could not be saved.');
    }
  }
}
