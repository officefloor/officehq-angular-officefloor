import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal, untracked } from '@angular/core';
import { Session } from '../../core/session';
import { AMOUNT_PATTERN } from '../claims/money';
import { ROLES, Role, Settings } from './settings.service';

function refusal(err: unknown): string | null {
  return err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' && err.error
    ? err.error
    : null;
}

// The sheet's settings: the clerk limit, and the role given to each user name (clerk unless set).
@Component({
  selector: 'app-settings',
  template: `
    <section aria-labelledby="settings-heading">
      <h2 id="settings-heading">Settings</h2>
      <form (submit)="saveSettings($event)" aria-label="Sheet settings">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="limit()"
          (input)="onLimit($event)"
        />
        <button type="submit" data-testid="settings-save" [disabled]="busy()">Save settings</button>
        @if (settingsError(); as err) {
          <p role="alert" data-testid="settings-error">{{ err }}</p>
        }
      </form>
      <p>
        Clerk limit in force:
        <span data-testid="setting-clerk-limit-current">{{ settings.clerkLimit() ?? '' }}</span>
        @if (settings.clerkLimit() === null) {
          <span>(no limit)</span>
        }
      </p>
      <form (submit)="saveRole($event)" aria-label="Assign a role">
        <label for="role-form-user">User name</label>
        <input id="role-form-user" data-testid="role-form-user" [value]="roleUser()" (input)="onRoleUser($event)" />
        <label for="role-form-role">Role (clerk or steward)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-options"
          [value]="role()"
          (input)="onRole($event)"
        />
        <datalist id="role-options">
          @for (r of roles; track r) {
            <option [value]="r"></option>
          }
        </datalist>
        <button type="submit" data-testid="role-form-submit" [disabled]="busy()">Set role</button>
        @if (roleError(); as err) {
          <p role="alert" data-testid="role-form-error">{{ err }}</p>
        }
      </form>
      <ul aria-label="Roles (anyone else is a clerk)">
        @for (r of settings.roles(); track r.user) {
          <li [attr.data-testid]="'role-row-' + r.user">
            <span data-testid="role-user">{{ r.user }}</span>:
            <span data-testid="role-value">{{ r.role }}</span>
          </li>
        }
      </ul>
    </section>
  `,
})
export class SettingsSection {
  protected readonly settings = inject(Settings);
  private readonly session = inject(Session);
  protected readonly roles = ROLES;
  protected readonly limit = signal('');
  protected readonly roleUser = signal('');
  protected readonly role = signal('');
  protected readonly settingsError = signal<string | null>(null);
  protected readonly roleError = signal<string | null>(null);
  protected readonly busy = signal(false);

  constructor() {
    // A newly loaded sheet starts with empty forms.
    effect(() => {
      this.session.loads();
      untracked(() => {
        this.limit.set('');
        this.roleUser.set('');
        this.role.set('');
        this.settingsError.set(null);
        this.roleError.set(null);
      });
    });
  }

  protected onLimit(e: Event): void {
    this.limit.set((e.target as HTMLInputElement).value);
    this.settingsError.set(null);
  }

  protected onRoleUser(e: Event): void {
    this.roleUser.set((e.target as HTMLInputElement).value);
    this.roleError.set(null);
  }

  protected onRole(e: Event): void {
    this.role.set((e.target as HTMLInputElement).value);
    this.roleError.set(null);
  }

  protected async saveSettings(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.settingsError.set(null);
    const limit = this.limit().trim();
    if (limit && !AMOUNT_PATTERN.test(limit)) {
      this.settingsError.set('The clerk limit must be 0.00 or more with up to two decimals, or blank for no limit.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.saveClerkLimit(limit);
    } catch (err: unknown) {
      this.settingsError.set(refusal(err) ?? 'The settings could not be saved.');
    } finally {
      this.busy.set(false);
    }
  }

  protected async saveRole(e: Event): Promise<void> {
    e.preventDefault();
    if (this.busy()) return;
    this.roleError.set(null);
    const name = this.roleUser().trim();
    const role = this.role().trim();
    if (!name) {
      this.roleError.set('Type the user name to give a role.');
      return;
    }
    if (!ROLES.includes(role as Role)) {
      this.roleError.set('The role must be clerk or steward.');
      return;
    }
    this.busy.set(true);
    try {
      await this.settings.setRole(name, role);
    } catch (err: unknown) {
      this.roleError.set(refusal(err) ?? 'The role could not be set.');
    } finally {
      this.busy.set(false);
    }
  }
}
