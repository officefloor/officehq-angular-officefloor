import { Component, inject, linkedSignal, signal } from '@angular/core';
import { LOCALES, Session } from '../../core/session';

// The signed-in user's locale: how figures are shown to them (en: 1234.56, de: 1.234,56). Saved per user.
@Component({
  selector: 'app-user-locale',
  template: `
    <form aria-label="Locale" (submit)="save($event)">
      <label for="user-locale">Locale</label>
      <select id="user-locale" data-testid="user-locale" (change)="choose($event)">
        @for (l of locales; track l) {
          <option [value]="l" [selected]="l === chosen()">{{ l }}</option>
        }
      </select>
      <button type="submit" data-testid="user-locale-save" [disabled]="saving()">Save locale</button>
      — locale <strong data-testid="user-locale-current">{{ session.locale() }}</strong>
      @if (error(); as err) {
        <p role="alert" data-testid="user-locale-error">{{ err }}</p>
      }
    </form>
  `,
})
export class UserLocale {
  protected readonly session = inject(Session);
  protected readonly locales = LOCALES;
  protected readonly chosen = linkedSignal<string>(() => this.session.locale());
  protected readonly saving = signal(false);
  protected readonly error = signal<string | null>(null);

  protected choose(e: Event): void {
    this.chosen.set((e.target as HTMLSelectElement).value);
    this.error.set(null);
  }

  protected async save(e: Event): Promise<void> {
    e.preventDefault();
    if (this.saving()) return;
    this.error.set(null);
    this.saving.set(true);
    try {
      this.error.set(await this.session.setLocale(this.chosen()));
    } finally {
      this.saving.set(false);
    }
  }
}
