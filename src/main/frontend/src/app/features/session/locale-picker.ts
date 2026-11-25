import { Component, inject, linkedSignal, signal } from '@angular/core';
import { errorMessage } from '../../core/session';
import { LOCALES, UserLocale } from '../../core/locale';

/** Choose how figures are shown to the signed-in user: en (1234.56) or de (1.234,56). */
@Component({
  selector: 'app-locale-picker',
  template: `
    <form (submit)="submit($event)" aria-label="Locale">
      <label for="user-locale">Locale</label>
      <select id="user-locale" data-testid="user-locale" (change)="onChoose($event)">
        @for (l of locales; track l) {
          <option [value]="l" [selected]="l === chosen()">{{ l }}</option>
        }
      </select>
      <button type="submit" data-testid="user-locale-save" [disabled]="busy()">Save locale</button>
      <span>Current: <strong data-testid="user-locale-current">{{ userLocale.locale() }}</strong></span>
      @if (error()) {
        <p role="alert" data-testid="user-locale-error">{{ error() }}</p>
      }
    </form>
  `,
})
export class LocalePicker {
  protected readonly userLocale = inject(UserLocale);
  protected readonly locales = LOCALES;
  protected readonly chosen = linkedSignal(() => this.userLocale.locale());
  protected readonly error = signal('');
  protected readonly busy = signal(false);

  protected onChoose(e: Event): void {
    this.chosen.set((e.target as HTMLSelectElement).value);
    this.error.set('');
  }

  protected async submit(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.error.set('');
    this.busy.set(true);
    try {
      await this.userLocale.save(this.chosen());
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not save the locale.'));
    } finally {
      this.busy.set(false);
    }
  }
}
