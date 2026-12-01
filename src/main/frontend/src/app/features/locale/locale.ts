import { Component, inject, linkedSignal, signal } from '@angular/core';
import { LOCALES, UserLocale } from '../../core/locale';

/** The signed-in user's locale: how the screen shows them figures. Saved per user; no audit line. */
@Component({
  selector: 'app-user-locale',
  template: `
    <form (submit)="save($event)" aria-label="Your locale">
      <label for="user-locale">Locale</label>
      <select id="user-locale" data-testid="user-locale" (change)="onPick($event)">
        @for (l of locales; track l) {
          <option [value]="l" [selected]="l === pick()">{{ l }}</option>
        }
      </select>
      <button type="submit" data-testid="user-locale-save">Save locale</button>
      <span>In use <strong data-testid="user-locale-current">{{ userLocale.locale() }}</strong></span>
      @if (error(); as err) {
        <p role="alert" data-testid="user-locale-error">{{ err }}</p>
      }
    </form>
  `,
})
export class UserLocaleSection {
  protected readonly userLocale = inject(UserLocale);
  protected readonly locales = LOCALES;
  protected readonly pick = linkedSignal<string>(() => this.userLocale.locale());
  protected readonly error = signal<string | null>(null);

  protected onPick(event: Event): void {
    this.pick.set((event.target as HTMLSelectElement).value);
    this.error.set(null);
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    this.error.set(null);
    try {
      await this.userLocale.save(this.pick());
    } catch {
      this.error.set('The locale could not be saved.');
    }
  }
}
