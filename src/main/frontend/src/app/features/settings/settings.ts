import { Component, effect, inject, signal } from '@angular/core';
import { Session, errorText } from '../../core/session';
import { Role, Settings as SheetSettings, SettingsApi } from './settings-api';

const ROLES = ['clerk', 'steward'];
const LIMIT = /^\d{1,10}(\.\d{1,2})?$/;

// The sheet's settings: the role of each user name (clerk unless assigned) and the clerk limit.
@Component({
  selector: 'app-settings',
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <form data-testid="settings-form" (submit)="saveSettings($event)">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="limit()"
          (input)="limit.set(asValue($event)); settingsError.set(null)"
        />
        <button type="submit" data-testid="settings-save">Save settings</button>
        @if (settingsError(); as err) {
          <p role="alert" data-testid="settings-error">{{ err }}</p>
        }
      </form>
      <p>Clerk limit in force: <strong data-testid="setting-clerk-limit-current">{{ current().clerkLimit ?? '' }}</strong></p>
      <form data-testid="role-form" (submit)="saveRole($event)">
        <label for="role-form-user">User name</label>
        <input
          id="role-form-user"
          data-testid="role-form-user"
          [value]="user()"
          (input)="user.set(asValue($event)); roleError.set(null)"
        />
        <label for="role-form-role">Role (clerk or steward)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-options"
          [value]="role()"
          (input)="role.set(asValue($event)); roleError.set(null)"
        />
        <datalist id="role-options">
          @for (r of roles; track r) {
            <option [value]="r"></option>
          }
        </datalist>
        <button type="submit" data-testid="role-form-submit">Set role</button>
        @if (roleError(); as err) {
          <p role="alert" data-testid="role-form-error">{{ err }}</p>
        }
      </form>
      <table data-testid="role-list">
        <caption>Roles (any other name is a clerk)</caption>
        <thead>
          <tr><th scope="col">User</th><th scope="col">Role</th></tr>
        </thead>
        <tbody>
          @for (r of current().roles; track r.user) {
            <tr [attr.data-testid]="'role-row-' + r.user">
              <th scope="row" data-testid="role-user">{{ r.user }}</th>
              <td data-testid="role-value">{{ r.role }}</td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class Settings {
  private readonly session = inject(Session);
  private readonly api = inject(SettingsApi);
  protected readonly roles = ROLES;

  protected readonly current = signal<SheetSettings>({ roles: [], clerkLimit: null });
  protected readonly limit = signal('');
  protected readonly user = signal('');
  protected readonly role = signal('');
  protected readonly settingsError = signal<string | null>(null);
  protected readonly roleError = signal<string | null>(null);
  private savingSettings = false;
  private savingRole = false;
  private loadSeq = 0;

  constructor() {
    effect(() => {
      this.session.loads();
      const sheet = this.session.sheetId();
      const seq = ++this.loadSeq;
      this.current.set({ roles: [], clerkLimit: null });
      if (!sheet) return;
      this.api.load(sheet).subscribe({
        next: (s) => {
          if (seq === this.loadSeq) this.current.set(s);
        },
      });
    });
  }

  protected asValue(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected saveSettings(event: Event): void {
    event.preventDefault();
    if (this.savingSettings) return;
    this.settingsError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.settingsError.set('Load a sheet first.');
      return;
    }
    const value = this.limit().trim();
    if (value && !LIMIT.test(value)) {
      this.settingsError.set('Enter a clerk limit with up to two decimals, or leave it blank.');
      return;
    }
    this.savingSettings = true;
    this.api.save(sheet, value).subscribe({
      next: (s) => {
        this.savingSettings = false;
        if (this.session.sheetId() !== sheet) return;
        this.current.set(s);
        this.limit.set('');
      },
      error: (e: unknown) => {
        this.savingSettings = false;
        this.settingsError.set(errorText(e));
      },
    });
  }

  protected saveRole(event: Event): void {
    event.preventDefault();
    if (this.savingRole) return;
    this.roleError.set(null);
    const sheet = this.session.sheetId();
    if (!sheet) {
      this.roleError.set('Load a sheet first.');
      return;
    }
    const input: Role = { user: this.user().trim(), role: this.role().trim().toLowerCase() };
    if (!input.user) {
      this.roleError.set('Enter a user name.');
      return;
    }
    if (!ROLES.includes(input.role)) {
      this.roleError.set('Choose a role of clerk or steward.');
      return;
    }
    this.savingRole = true;
    this.api.setRole(sheet, input).subscribe({
      next: (s) => {
        this.savingRole = false;
        if (this.session.sheetId() !== sheet) return;
        this.current.set(s);
        this.user.set('');
        this.role.set('');
      },
      error: (e: unknown) => {
        this.savingRole = false;
        this.roleError.set(errorText(e));
      },
    });
  }
}
