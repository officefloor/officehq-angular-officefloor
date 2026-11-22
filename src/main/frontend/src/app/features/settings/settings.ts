import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { LIMIT_PATTERN, SettingsService } from '../../core/settings.service';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

// The loaded sheet's settings (the clerk limit) and the roles assigned to user names on it.
// Re-reads both from the store whenever the sheet is (re)loaded.
@Component({
  selector: 'app-settings',
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <form (submit)="save($event)" aria-label="Settings">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="clerkLimit()"
          (input)="clerkLimit.set(value($event)); settingsError.set(null)"
        />
        <button type="submit" data-testid="settings-save">Save settings</button>
      </form>
      @if (settingsError(); as err) {
        <p role="alert" data-testid="settings-error">{{ err }}</p>
      }
      <p>
        Clerk limit in force:
        <strong data-testid="setting-clerk-limit-current">{{ service.settings()?.clerkLimit ?? '' }}</strong>
      </p>

      <h3 id="roles-heading">Roles</h3>
      <form (submit)="assign($event)" aria-labelledby="roles-heading">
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
          [value]="role()"
          (input)="role.set(value($event)); roleError.set(null)"
        />
        <datalist id="role-options">
          <option value="clerk"></option>
          <option value="steward"></option>
        </datalist>
        <button type="submit" data-testid="role-form-submit">Set role</button>
      </form>
      @if (roleError(); as err) {
        <p role="alert" data-testid="role-form-error">{{ err }}</p>
      }
      @if (listError(); as err) {
        <p role="alert" data-testid="settings-load-error">{{ err }}</p>
      }
      <table data-testid="roles-list">
        <caption>Assigned roles (anyone else is a clerk)</caption>
        <thead>
          <tr>
            <th scope="col">User</th>
            <th scope="col">Role</th>
          </tr>
        </thead>
        <tbody>
          @for (r of service.roles(); track r.name) {
            <tr [attr.data-testid]="'role-row-' + r.name">
              <td data-testid="role-user">{{ r.name }}</td>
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
  private readonly sheets = inject(SheetService);
  protected readonly service = inject(SettingsService);

  protected readonly clerkLimit = signal('');
  protected readonly roleUser = signal('');
  protected readonly role = signal('');
  protected readonly settingsError = signal<string | null>(null);
  protected readonly roleError = signal<string | null>(null);
  protected readonly listError = signal<string | null>(null);
  private saving = false;
  private assigning = false;

  constructor() {
    effect(() => {
      const sheet = this.sheets.current();
      this.settingsError.set(null);
      this.roleError.set(null);
      this.listError.set(null);
      if (sheet) {
        this.service
          .reload(sheet.id)
          .then(() => this.clerkLimit.set(this.service.settings()?.clerkLimit ?? ''))
          .catch(() => this.listError.set('The settings could not be loaded.'));
      }
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected async save(event: Event): Promise<void> {
    event.preventDefault();
    if (this.saving) return;
    this.settingsError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.settingsError.set('Load a sheet first.');
      return;
    }
    const limit = this.clerkLimit().trim();
    if (limit && !LIMIT_PATTERN.test(limit)) {
      this.settingsError.set('The clerk limit must be a number, 0.00 or more, with at most two decimals.');
      return;
    }
    this.saving = true;
    try {
      const saved = await this.service.save(sheet.id, user, limit);
      this.clerkLimit.set(saved.clerkLimit);
    } catch (e) {
      this.settingsError.set(messageOf(e) ?? 'The settings could not be saved.');
    } finally {
      this.saving = false;
    }
  }

  protected async assign(event: Event): Promise<void> {
    event.preventDefault();
    if (this.assigning) return;
    this.roleError.set(null);
    const sheet = this.sheets.current();
    const user = this.session.user();
    if (!sheet || !user) {
      this.roleError.set('Load a sheet first.');
      return;
    }
    const name = this.roleUser().trim();
    if (!name) {
      this.roleError.set('Type a user name.');
      return;
    }
    const role = this.role().trim().toLowerCase();
    if (role !== 'clerk' && role !== 'steward') {
      this.roleError.set('The role must be clerk or steward.');
      return;
    }
    this.assigning = true;
    try {
      await this.service.setRole(sheet.id, user, name, role);
      this.roleUser.set('');
      this.role.set('');
    } catch (e) {
      this.roleError.set(messageOf(e) ?? 'The role could not be set.');
    } finally {
      this.assigning = false;
    }
  }
}
