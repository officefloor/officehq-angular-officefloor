import { Component, computed, effect, inject, signal } from '@angular/core';
import { forkJoin } from 'rxjs';
import { Session, errorText } from '../../core/session';
import { GRADES, PeopleApi, Person } from './people-api';
import { Claim, ClaimsApi, formatCents, toCents } from '../claims/claims-api';
import { PersonClaims } from '../claims/person-claims';
import { Rate, RatesApi, dueCents } from '../rates/rates-api';
import { Rates } from '../rates/rates';

// The sheet's people, in the order they were added, with one form to add a person or edit one.
@Component({
  selector: 'app-people',
  imports: [PersonClaims, Rates],
  template: `
    <app-rates [rates]="rates()" (saved)="rateSaved($event)" />
    <section aria-labelledby="people-heading">
      <h2 id="people-heading">People</h2>
      <form data-testid="person-form" (submit)="submit($event)">
        <label for="person-form-name">Name</label>
        <input
          id="person-form-name"
          data-testid="person-form-name"
          [value]="name()"
          (input)="name.set(asValue($event)); error.set(null)"
        />
        <label for="person-form-grade">Grade</label>
        <select
          id="person-form-grade"
          data-testid="person-form-grade"
          [value]="grade()"
          (change)="grade.set(asValue($event)); error.set(null)"
        >
          @for (g of grades; track g) {
            <option [value]="g" [selected]="g === grade()">{{ g }}</option>
          }
        </select>
        <button type="submit" data-testid="person-form-submit">
          {{ editingId() === null ? 'Add person' : 'Save person' }}
        </button>
        @if (editingId() !== null) {
          <button type="button" data-testid="person-form-cancel" (click)="reset()">Cancel</button>
        }
        @if (error(); as err) {
          <p role="alert" data-testid="person-form-error">{{ err }}</p>
        }
      </form>
      <p>Claimed total: <strong data-testid="rollup-claimed-total">{{ claimedTotal() }}</strong></p>
      <p>Due total: <strong data-testid="rollup-due-total">{{ dueTotal() }}</strong></p>
      <table data-testid="people-list">
        <thead>
          <tr><th scope="col">Name</th><th scope="col">Grade</th><th scope="col">Claims</th><th scope="col"><span class="visually-hidden">Actions</span></th></tr>
        </thead>
        <tbody>
          @for (p of people(); track p.id) {
            <tr [attr.data-testid]="'person-row-' + p.id">
              <td data-testid="person-name">{{ p.name }}</td>
              <td data-testid="person-grade">{{ p.grade }}</td>
              <td>
                <app-person-claims
                  [personId]="p.id"
                  [personName]="p.name"
                  [claims]="claimsOf(p.id)"
                  [rate]="rates().get(p.grade) ?? null"
                  (saved)="claimSaved($event)"
                />
              </td>
              <td>
                <button type="button" [attr.data-testid]="'person-edit-' + p.id" (click)="edit(p)">
                  Edit<span class="visually-hidden"> {{ p.name }}</span>
                </button>
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class People {
  private readonly session = inject(Session);
  private readonly api = inject(PeopleApi);
  private readonly claimsApi = inject(ClaimsApi);
  private readonly ratesApi = inject(RatesApi);
  /** The sheet's rate per grade; a grade with no rate is absent. */
  protected readonly rates = signal<ReadonlyMap<string, string>>(new Map());
  protected readonly grades = GRADES;
  protected readonly people = signal<Person[]>([]);
  /** Every claim on the sheet, newest first. */
  private readonly claims = signal<Claim[]>([]);
  private readonly claimsByPerson = computed(() => {
    const by = new Map<number, Claim[]>();
    for (const c of this.claims()) {
      const list = by.get(c.personId);
      if (list) list.push(c);
      else by.set(c.personId, [c]);
    }
    return by;
  });
  protected readonly claimedTotal = computed(() =>
    formatCents(this.claims().reduce((sum, c) => sum + toCents(c.amount), 0)),
  );
  /** Everyone's due-total added up, skipping those whose grade has no rate. */
  protected readonly dueTotal = computed(() => {
    let total = 0;
    for (const p of this.people()) {
      const claimed = this.claimsOf(p.id).reduce((sum, c) => sum + toCents(c.amount), 0);
      total += dueCents(claimed, this.rates().get(p.grade) ?? null) ?? 0;
    }
    return formatCents(total);
  });
  protected readonly name = signal('');
  protected readonly grade = signal<string>('A');
  protected readonly editingId = signal<number | null>(null);
  protected readonly error = signal<string | null>(null);
  private listSeq = 0;

  constructor() {
    // Re-read the people every time a sheet is (re-)loaded.
    effect(() => {
      this.session.loads();
      const id = this.session.sheetId();
      this.people.set([]);
      this.claims.set([]);
      this.rates.set(new Map());
      this.reset();
      if (id) this.reload(id);
    });
  }

  private static readonly NO_CLAIMS: Claim[] = [];

  protected claimsOf(personId: number): Claim[] {
    return this.claimsByPerson().get(personId) ?? People.NO_CLAIMS;
  }

  /** A claim was added (goes first: newest first) or changed (stays in place). */
  protected claimSaved(saved: Claim): void {
    this.claims.update((list) =>
      list.some((c) => c.id === saved.id)
        ? list.map((c) => (c.id === saved.id ? saved : c))
        : [saved, ...list].sort((a, b) => b.id - a.id),
    );
  }

  protected rateSaved(saved: Rate): void {
    this.rates.update((m) => new Map(m).set(saved.grade, saved.rate));
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement | HTMLSelectElement).value;
  }

  protected edit(p: Person): void {
    this.editingId.set(p.id);
    this.name.set(p.name);
    this.grade.set(p.grade);
    this.error.set(null);
  }

  protected reset(): void {
    this.editingId.set(null);
    this.name.set('');
    this.grade.set('A');
    this.error.set(null);
  }

  protected submit(event: Event): void {
    event.preventDefault();
    this.error.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.error.set('Load a sheet first.');
      return;
    }
    const input = { name: this.name(), grade: this.grade() };
    if (!input.name.trim()) {
      this.error.set('Enter a name.');
      return;
    }
    const editing = this.editingId();
    const call = editing === null ? this.api.add(sheet, input) : this.api.update(sheet, editing, input);
    call.subscribe({
      next: (saved) => {
        if (this.session.sheetId() !== sheet) return;
        this.people.update((list) =>
          editing === null ? [...list, saved] : list.map((p) => (p.id === saved.id ? saved : p)),
        );
        this.reset();
      },
      error: (e: unknown) => this.error.set(errorText(e)),
    });
  }

  private reload(sheet: string): void {
    const seq = ++this.listSeq;
    forkJoin({
      people: this.api.list(sheet),
      claims: this.claimsApi.list(sheet),
      rates: this.ratesApi.list(sheet),
    }).subscribe({
      next: ({ people, claims, rates }) => {
        if (seq !== this.listSeq) return;
        this.rates.set(new Map(rates.map((r) => [r.grade, r.rate])));
        this.claims.set(claims);
        this.people.set(people);
      },
      error: (e: unknown) => {
        if (seq === this.listSeq) this.error.set(errorText(e));
      },
    });
  }
}
