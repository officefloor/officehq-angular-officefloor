import { Component, effect, inject, input, signal, untracked } from '@angular/core';
import { Role, Session } from '../../core/session';

// The sheet's settings: the role of each user name (clerk by default, or steward) and the clerk limit.
@Component({
  selector: 'app-settings',
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>

      <form aria-label="Set role" (submit)="saveRole($event)">
        <label for="role-form-user">User name</label>
        <input
          id="role-form-user"
          data-testid="role-form-user"
          [value]="roleUser()"
          (input)="roleUser.set(value($event)); roleError.set(null)"
        />
        <label for="role-form-role">Role (clerk or steward)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-options"
          [value]="roleName()"
          (input)="roleName.set(value($event)); roleError.set(null)"
        />
        <datalist id="role-options">
          <option value="clerk"></option>
          <option value="steward"></option>
        </datalist>
        <button type="submit" data-testid="role-form-submit" [disabled]="savingRole()">Set role</button>
        @if (roleError(); as err) {
          <p role="alert" data-testid="role-form-error">{{ err }}</p>
        }
      </form>

      <table>
        <caption>Roles (any other name is a clerk)</caption>
        <thead>
          <tr>
            <th scope="col">User</th>
            <th scope="col">Role</th>
          </tr>
        </thead>
        <tbody>
          @for (r of roles(); track r.user) {
            <tr [attr.data-testid]="'role-row-' + r.user">
              <th scope="row" data-testid="role-user">{{ r.user }}</th>
              <td data-testid="role-value">{{ r.role }}</td>
            </tr>
          } @empty {
            <tr><td colspan="2">No roles set.</td></tr>
          }
        </tbody>
      </table>

      <form aria-label="Sheet settings" (submit)="saveSettings($event)">
        <label for="setting-clerk-limit">Clerk limit (blank = no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="limit()"
          (input)="limit.set(value($event)); settingsError.set(null)"
        />
        <button type="submit" data-testid="settings-save" [disabled]="savingSettings()">Save settings</button>
        @if (settingsError(); as err) {
          <p role="alert" data-testid="settings-error">{{ err }}</p>
        }
      </form>
      <p>
        Clerk limit in force:
        <span data-testid="setting-clerk-limit-current">{{ clerkLimit() ?? '' }}</span>
        @if (clerkLimit() === null) {
          <span>(no limit)</span>
        }
      </p>
    </section>
  `,
})
export class Settings {
  private readonly session = inject(Session);
  readonly sheetId = input.required<string>();
  readonly roles = input.required<Role[]>();
  readonly clerkLimit = input.required<string | null>();

  protected readonly roleUser = signal('');
  protected readonly roleName = signal('');
  protected readonly roleError = signal<string | null>(null);
  protected readonly savingRole = signal(false);
  protected readonly limit = signal('');
  protected readonly settingsError = signal<string | null>(null);
  protected readonly savingSettings = signal(false);

  constructor() {
    // a different sheet clears the forms
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.roleUser.set('');
        this.roleName.set('');
        this.roleError.set(null);
        this.limit.set('');
        this.settingsError.set(null);
      });
    });
  }

  protected value(e: Event): string {
    return (e.target as HTMLInputElement).value;
  }

  protected async saveRole(e: Event): Promise<void> {
    e.preventDefault();
    if (this.savingRole()) return;
    this.roleError.set(null);
    this.savingRole.set(true);
    try {
      this.roleError.set(await this.session.setRole(this.roleUser(), this.roleName()));
    } finally {
      this.savingRole.set(false);
    }
  }

  protected async saveSettings(e: Event): Promise<void> {
    e.preventDefault();
    if (this.savingSettings()) return;
    this.settingsError.set(null);
    this.savingSettings.set(true);
    try {
      this.settingsError.set(await this.session.saveSettings(this.limit()));
    } finally {
      this.savingSettings.set(false);
    }
  }
}
