import { Component, computed, effect, inject, signal, untracked } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { SheetStore } from '../../core/sheet-store';

const LIMIT = /^\d{1,10}(\.\d{1,2})?$/;
const ROLES = ['clerk', 'steward'];

/** The reason a 400 gave, or `fallback`. */
function reasonOf(err: unknown, fallback: string): string {
  const reason =
    err instanceof HttpErrorResponse && err.status === 400 && typeof err.error === 'string' ? err.error : '';
  return reason || fallback;
}

// The sheet's settings: the clerk limit (a clerk settles only a claim whose due is at or below it)
// and the roles assigned to user names (clerk, the default for any name, or steward).
@Component({
  selector: 'app-settings',
  template: `
    <section aria-label="Settings">
      <h2>Settings</h2>
      <p>
        Clerk limit:
        <strong data-testid="setting-clerk-limit-current">{{ clerkLimit() }}</strong>
        @if (clerkLimit() === '') {
          <span>(no limit)</span>
        }
      </p>
      <form (submit)="saveSettings($event)" aria-label="Save settings">
        <label for="setting-clerk-limit">Clerk limit (blank: no limit)</label>
        <input
          id="setting-clerk-limit"
          data-testid="setting-clerk-limit"
          inputmode="decimal"
          [value]="limit()"
          (input)="onLimit($event)"
        />
        <button type="submit" data-testid="settings-save">Save settings</button>
        @if (settingsError()) {
          <p role="alert" data-testid="settings-error">{{ settingsError() }}</p>
        }
      </form>
      <table>
        <caption>Roles (any other name is a clerk)</caption>
        <thead>
          <tr><th scope="col">User</th><th scope="col">Role</th></tr>
        </thead>
        <tbody>
          @for (r of roles(); track r.user) {
            <tr [attr.data-testid]="'role-row-' + r.user">
              <th scope="row" data-testid="role-user">{{ r.user }}</th>
              <td data-testid="role-value">{{ r.role }}</td>
            </tr>
          }
        </tbody>
      </table>
      <form (submit)="saveRole($event)" aria-label="Assign role">
        <label for="role-form-user">User</label>
        <input id="role-form-user" data-testid="role-form-user" [value]="user()" (input)="onUser($event)" />
        <label for="role-form-role">Role (clerk or steward)</label>
        <input
          id="role-form-role"
          data-testid="role-form-role"
          list="role-form-roles"
          [value]="role()"
          (input)="onRole($event)"
        />
        <datalist id="role-form-roles">
          @for (r of roleNames; track r) {
            <option [value]="r"></option>
          }
        </datalist>
        <button type="submit" data-testid="role-form-submit">Assign role</button>
        @if (roleError()) {
          <p role="alert" data-testid="role-form-error">{{ roleError() }}</p>
        }
      </form>
    </section>
  `,
})
export class Settings {
  private readonly sheets = inject(SheetStore);
  protected readonly roleNames = ROLES;
  protected readonly clerkLimit = computed(() => this.sheets.current()?.clerkLimit ?? '');
  protected readonly roles = computed(() => this.sheets.current()?.roles ?? []);
  protected readonly limit = signal('');
  protected readonly settingsError = signal('');
  protected readonly user = signal('');
  protected readonly role = signal('');
  protected readonly roleError = signal('');
  private readonly sheetId = computed(() => this.sheets.current()?.id ?? '');
  /** A submit is waiting for its answer: another submit meanwhile is ignored. */
  private busy = false;

  constructor() {
    // A different sheet empties the forms; the limit field starts at the sheet's limit.
    effect(() => {
      this.sheetId();
      untracked(() => {
        this.limit.set(this.clerkLimit());
        this.settingsError.set('');
        this.user.set('');
        this.role.set('');
        this.roleError.set('');
      });
    });
  }

  protected onLimit(e: Event): void {
    this.limit.set((e.target as HTMLInputElement).value);
    this.settingsError.set('');
  }

  protected onUser(e: Event): void {
    this.user.set((e.target as HTMLInputElement).value);
    this.roleError.set('');
  }

  protected onRole(e: Event): void {
    this.role.set((e.target as HTMLInputElement).value);
    this.roleError.set('');
  }

  protected async saveSettings(e: Event): Promise<void> {
    e.preventDefault();
    await this.once(async () => {
      this.settingsError.set('');
      const limit = this.limit().trim();
      if (limit !== '' && !LIMIT.test(limit)) {
        this.settingsError.set('The clerk limit must be a number of 0.00 or more, with up to two decimals, or blank.');
        return;
      }
      try {
        await this.sheets.saveSettings(limit);
        this.limit.set(this.clerkLimit());
      } catch (err) {
        this.settingsError.set(reasonOf(err, 'The settings could not be saved.'));
      }
    });
  }

  protected async saveRole(e: Event): Promise<void> {
    e.preventDefault();
    await this.once(async () => {
      this.roleError.set('');
      const user = this.user().trim();
      const role = this.role().trim().toLowerCase();
      if (user === '') {
        this.roleError.set('Give the user name a role is for.');
        return;
      }
      if (!ROLES.includes(role)) {
        this.roleError.set('The role must be clerk or steward.');
        return;
      }
      try {
        await this.sheets.setRole(user, role);
        this.user.set('');
        this.role.set('');
      } catch (err) {
        this.roleError.set(reasonOf(err, 'The role could not be assigned.'));
      }
    });
  }

  private async once(work: () => Promise<void>): Promise<void> {
    if (this.busy) return;
    this.busy = true;
    try {
      await work();
    } finally {
      this.busy = false;
    }
  }
}
