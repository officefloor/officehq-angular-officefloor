import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { LIMIT_PATTERN, ROLES, Settings } from '../../core/settings';

// The sheet's settings: the clerk limit (a clerk settles only claims whose due is at or below it)
// and the role assigned to each user name (clerk by default, or steward).
@Component({
  selector: 'app-settings-panel',
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <p>
        Clerk limit:
        <span data-testid="setting-clerk-limit-current">{{ settings.current().clerkLimit }}</span>
        @if (!settings.current().clerkLimit) {
          <span>(no limit)</span>
        }
      </p>
      <form (submit)="saveSettings($event)">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          inputmode="decimal"
          data-testid="setting-clerk-limit"
          [value]="limit()"
          (input)="limit.set(value($event)); settingsError.set('')"
        />
        <button type="submit" data-testid="settings-save">Save settings</button>
      </form>
      @if (settingsError()) {
        <p role="alert" data-testid="settings-error">{{ settingsError() }}</p>
      }

      <h3>Roles</h3>
      <form (submit)="saveRole($event)">
        <label for="role-user">User name</label>
        <input
          id="role-user"
          data-testid="role-form-user"
          [value]="roleUser()"
          (input)="roleUser.set(value($event)); roleError.set('')"
        />
        <label for="role-role">Role (clerk or steward)</label>
        <input
          id="role-role"
          list="role-options"
          data-testid="role-form-role"
          [value]="role()"
          (input)="role.set(value($event)); roleError.set('')"
        />
        <datalist id="role-options">
          @for (r of roles; track r) {
            <option [value]="r"></option>
          }
        </datalist>
        <button type="submit" data-testid="role-form-submit">Set role</button>
      </form>
      @if (roleError()) {
        <p role="alert" data-testid="role-form-error">{{ roleError() }}</p>
      }
      <ul data-testid="role-list">
        @for (r of settings.current().roles; track r.user) {
          <li [attr.data-testid]="'role-row-' + r.user">
            <span data-testid="role-user">{{ r.user }}</span>:
            <span data-testid="role-value">{{ r.role }}</span>
          </li>
        }
      </ul>
    </section>
  `,
})
export class SettingsPanel {
  protected readonly settings = inject(Settings);
  private readonly session = inject(Session);
  protected readonly roles = ROLES;
  protected readonly limit = signal('');
  protected readonly settingsError = signal('');
  protected readonly roleUser = signal('');
  protected readonly role = signal('');
  protected readonly roleError = signal('');
  /** A submit is waiting for its answer; another submit meanwhile is ignored. */
  protected readonly busy = signal(false);

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async saveSettings(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.settingsError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const limit = this.limit().trim();
    if (!LIMIT_PATTERN.test(limit)) {
      this.settingsError.set('The clerk limit must be an amount of 0.00 or more, with up to two decimals, or blank.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.setClerkLimit(sheet.id, this.session.user() ?? '', limit);
    } catch (err) {
      this.settingsError.set(reason(err) || 'The settings could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async saveRole(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.roleError.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const user = this.roleUser().trim();
    const role = this.role().trim();
    if (!user) {
      this.roleError.set('The user name must not be blank.');
      return;
    }
    if (!(ROLES as readonly string[]).includes(role)) {
      this.roleError.set('The role must be clerk or steward.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.setRole(sheet.id, this.session.user() ?? '', user, role);
      this.roleUser.set('');
      this.role.set('');
    } catch (err) {
      this.roleError.set(reason(err) || 'The role could not be set.');
    } finally {
      this.busy.set(false);
    }
  }
}

function reason(err: unknown): string {
  return err instanceof HttpErrorResponse && typeof err.error === 'string' ? err.error : '';
}
