import { Component, inject, linkedSignal, signal } from '@angular/core';
import { Session } from '../../core/session';
import { People } from '../people/people';
import { TreeSearch } from '../search/tree-search';
import { Dashboard } from '../dashboard/dashboard';
import { Duplicates } from '../duplicates/duplicates';
import { Snapshots } from '../snapshots/snapshots';
import { LOCALES } from '../../core/locale-api';
import { PEOPLE_COLUMNS } from '../../core/columns-api';
import { LocaleFigures } from '../../core/locale-figures';

// The one screen: sign in by name, then choose a sheet by id and see (and change) its today.
@Component({
  selector: 'app-home',
  imports: [People, TreeSearch, LocaleFigures, Dashboard, Duplicates, Snapshots],
  template: `
    @if (!session.signedIn()) {
      <form data-testid="signin-form" (submit)="signIn($event)">
        <label for="signin-name">Your name</label>
        <input
          id="signin-name"
          data-testid="signin-name"
          autocomplete="username"
          [value]="name()"
          (input)="name.set(asValue($event)); signinError.set(null)"
        />
        <button type="submit" data-testid="signin-submit">Sign in</button>
        @if (signinError(); as err) {
          <p role="alert" data-testid="signin-error">{{ err }}</p>
        }
      </form>
    } @else {
      <section aria-label="Session" [appLocaleFigures]="session.locale()">
        <p>Signed in as <strong data-testid="current-user">{{ session.user() }}</strong></p>
        <form data-testid="sheet-form" (submit)="loadSheet($event)">
          <label for="sheet-id-input">Sheet id</label>
          <input
            id="sheet-id-input"
            data-testid="sheet-id-input"
            [value]="sheetInput()"
            (input)="sheetInput.set(asValue($event)); sheetError.set(null)"
          />
          <button type="submit" data-testid="sheet-load">Load sheet</button>
        </form>
        @if (session.sheetId(); as id) {
          <p>Sheet: <strong data-testid="sheet-current-id">{{ id }}</strong></p>
          @if (session.realToday(); as today) {
            <p>Today: <strong data-testid="sheet-today">{{ today }}</strong></p>
          }
          <p>Archived: <strong data-testid="sheet-archived">{{ session.archived() ? 'yes' : 'no' }}</strong></p>
          <p>Parent sheet: <strong data-testid="sheet-parent">{{ session.parent() ?? '' }}</strong></p>
          <button type="button" data-testid="sheet-archive" (click)="archive()">Archive sheet</button>
          <form data-testid="sheet-clone-form" (submit)="cloneSheet($event)">
            <label for="sheet-clone-to">Clone to sheet id</label>
            <input
              id="sheet-clone-to"
              data-testid="sheet-clone-to"
              [value]="cloneInput()"
              (input)="cloneInput.set(asValue($event)); sheetError.set(null)"
            />
            <button type="submit" data-testid="sheet-clone">Clone sheet</button>
            <p>Cloned to: <strong data-testid="sheet-cloned-to">{{ clonedTo() ?? '' }}</strong></p>
          </form>
          <form data-testid="user-locale-form" (submit)="saveLocale($event)">
            <label for="user-locale">Your locale</label>
            <select
              id="user-locale"
              data-testid="user-locale"
              [value]="localeInput()"
              (change)="localeInput.set(asValue($event)); localeError.set(null)"
            >
              @for (l of locales; track l) {
                <option [value]="l" [selected]="l === localeInput()">{{ l }}</option>
              }
            </select>
            <button type="submit" data-testid="user-locale-save">Save locale</button>
            <p>Locale: <strong data-testid="user-locale-current">{{ session.locale() }}</strong></p>
            @if (localeError(); as err) {
              <p role="alert" data-testid="user-locale-error">{{ err }}</p>
            }
          </form>
          <fieldset data-testid="columns-form">
            <legend>Columns of the people list on your screen</legend>
            @for (c of peopleColumns; track c) {
              <input
                type="checkbox"
                [id]="'column-' + c"
                [attr.data-testid]="'column-' + c"
                [checked]="!session.hiddenColumns().has(c)"
                (change)="setColumn(c, asChecked($event))"
              />
              <label [for]="'column-' + c">{{ c }}</label>
            }
            @if (columnsError(); as err) {
              <p role="alert" data-testid="columns-error">{{ err }}</p>
            }
          </fieldset>
          <form data-testid="sheet-today-form" (submit)="saveToday($event)">
            <label for="sheet-today-input">Change today (yyyy-mm-dd)</label>
            <input
              id="sheet-today-input"
              data-testid="sheet-today-input"
              inputmode="numeric"
              placeholder="yyyy-mm-dd"
              [value]="todayInput()"
              (input)="todayInput.set(asValue($event)); sheetError.set(null)"
            />
            <button type="submit" data-testid="sheet-today-save">Set today</button>
          </form>
          <form data-testid="asof-form" (submit)="setAsOf($event)">
            <label for="asof-date">Show as of (yyyy-mm-dd)</label>
            <input
              id="asof-date"
              data-testid="asof-date"
              inputmode="numeric"
              placeholder="yyyy-mm-dd"
              [value]="asOfInput()"
              (input)="asOfInput.set(asValue($event)); asOfError.set(null)"
            />
            <button type="submit" data-testid="asof-set">Set as-of</button>
            <button type="button" data-testid="asof-clear" (click)="clearAsOf()">Clear as-of</button>
            <p>As of: <strong data-testid="sheet-asof">{{ session.asOf() ?? '' }}</strong></p>
            @if (asOfError(); as err) {
              <p role="alert" data-testid="asof-error">{{ err }}</p>
            }
          </form>
          <form data-testid="preview-form" (submit)="setPreview($event)">
            <label for="preview-date">Preview as if today were (yyyy-mm-dd)</label>
            <input
              id="preview-date"
              data-testid="preview-date"
              inputmode="numeric"
              placeholder="yyyy-mm-dd"
              [value]="previewInput()"
              (input)="previewInput.set(asValue($event)); previewError.set(null)"
            />
            <button type="submit" data-testid="preview-set">Set preview</button>
            <button type="button" data-testid="preview-clear" (click)="clearPreview()">Clear preview</button>
            <p>Preview: <strong data-testid="sheet-preview">{{ session.preview() ?? '' }}</strong></p>
            @if (previewError(); as err) {
              <p role="alert" data-testid="preview-error">{{ err }}</p>
            }
          </form>
          <app-dashboard />
          <app-duplicates />
          <app-snapshots />
          <app-people />
          <app-tree-search />
        } @else {
          <p data-testid="sheet-none">No sheet loaded.</p>
        }
        @if (sheetError(); as err) {
          <p role="alert" data-testid="sheet-error">{{ err }}</p>
        }
      </section>
    }
  `,
})
export class Home {
  protected readonly session = inject(Session);
  protected readonly name = signal('');
  protected readonly sheetInput = signal('');
  protected readonly signinError = signal<string | null>(null);
  protected readonly sheetError = signal<string | null>(null);
  protected readonly todayInput = signal('');
  protected readonly asOfInput = signal('');
  protected readonly asOfError = signal<string | null>(null);
  protected readonly previewInput = signal('');
  protected readonly previewError = signal<string | null>(null);
  protected readonly cloneInput = signal('');
  protected readonly locales = LOCALES;
  /** The locale chosen in the select: the user's saved locale until they pick another. */
  protected readonly localeInput = linkedSignal<string>(() => this.session.locale());
  protected readonly localeError = signal<string | null>(null);
  protected readonly peopleColumns = PEOPLE_COLUMNS;
  protected readonly columnsError = signal<string | null>(null);
  /** The id the last clone went to; cleared while a clone runs. */
  protected readonly clonedTo = signal<string | null>(null);
  /** A clone is waiting for its answer: a second press is ignored until it comes. */
  private cloning = false;
  /** A today change is waiting for its answer: a second submit is ignored until it comes. */
  private savingToday = false;
  /** An archive is waiting for its answer: a second press is ignored until it comes. */
  private archiving = false;

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected signIn(event: Event): void {
    event.preventDefault();
    this.signinError.set(this.session.signIn(this.name()) ? null : 'Enter your name.');
  }

  protected loadSheet(event: Event): void {
    event.preventDefault();
    this.sheetError.set(null);
    this.session.loadSheet(this.sheetInput()).subscribe((err) => this.sheetError.set(err));
  }

  protected asChecked(event: Event): boolean {
    return (event.target as HTMLInputElement).checked;
  }

  protected setColumn(column: string, shown: boolean): void {
    this.columnsError.set(null);
    this.session.setColumnShown(column, shown).subscribe((err) => this.columnsError.set(err));
  }

  protected saveLocale(event: Event): void {
    event.preventDefault();
    this.localeError.set(null);
    this.session.saveLocale(this.localeInput()).subscribe((err) => this.localeError.set(err));
  }

  protected archive(): void {
    if (this.archiving) return;
    this.archiving = true;
    this.sheetError.set(null);
    this.session.archive().subscribe({
      next: (err) => this.sheetError.set(err),
      complete: () => (this.archiving = false),
    });
  }

  protected cloneSheet(event: Event): void {
    event.preventDefault();
    if (this.cloning) return;
    this.cloning = true;
    this.sheetError.set(null);
    this.clonedTo.set(null);
    const to = this.cloneInput().trim();
    this.session.cloneTo(to).subscribe({
      next: (err) => {
        this.sheetError.set(err);
        if (err === null) this.clonedTo.set(to);
      },
      complete: () => (this.cloning = false),
    });
  }

  protected setAsOf(event: Event): void {
    event.preventDefault();
    this.asOfError.set(null);
    this.session.setAsOf(this.asOfInput()).subscribe((err) => this.asOfError.set(err));
  }

  protected clearAsOf(): void {
    this.asOfError.set(null);
    this.session.setAsOf(null).subscribe((err) => this.asOfError.set(err));
  }

  protected setPreview(event: Event): void {
    event.preventDefault();
    this.previewError.set(null);
    this.session.setPreview(this.previewInput()).subscribe((err) => this.previewError.set(err));
  }

  protected clearPreview(): void {
    this.previewError.set(null);
    this.session.setPreview(null).subscribe((err) => this.previewError.set(err));
  }

  protected saveToday(event: Event): void {
    event.preventDefault();
    if (this.savingToday) return;
    this.savingToday = true;
    this.sheetError.set(null);
    this.session.setToday(this.todayInput()).subscribe({
      next: (err) => this.sheetError.set(err),
      complete: () => (this.savingToday = false),
    });
  }
}
