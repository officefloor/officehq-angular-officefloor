import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, signal } from '@angular/core';
import { Session } from '../../core/session';
import { SheetService } from '../../core/sheet.service';
import { SettingsService } from '../../core/settings.service';

function messageOf(e: unknown): string | null {
  return e instanceof HttpErrorResponse && typeof e.error === 'string' && e.error ? e.error : null;
}

// The sheet's void reasons: while the list is not empty, a claim is voided only with a reason chosen
// from it. The store refuses a blank reason or one already on the list.
@Component({
  selector: 'app-void-reasons',
  template: `
    <h3 id="void-reason-heading">Void reasons</h3>
    <form (submit)="add($event)" aria-labelledby="void-reason-heading">
      <label for="void-reason-text">Reason</label>
      <input
        id="void-reason-text"
        data-testid="void-reason-text"
        [value]="text()"
        (input)="text.set(value($event)); error.set(null)"
      />
      <button type="submit" data-testid="void-reason-add">Add void reason</button>
      @if (error(); as err) {
        <p role="alert" data-testid="void-reason-error">{{ err }}</p>
      }
    </form>
    <ul data-testid="void-reason-list" aria-label="Void reasons">
      @for (r of service.voidReasons(); track r) {
        <li [attr.data-testid]="'void-reason-row-' + r">{{ r }}</li>
      }
    </ul>
  `,
})
export class VoidReasons {
  private readonly session = inject(Session);
  private readonly sheets = inject(SheetService);
  protected readonly service = inject(SettingsService);

  protected readonly text = signal('');
  protected readonly error = signal<string | null>(null);
  private busy = false;

  constructor() {
    effect(() => {
      this.sheets.current();
      this.error.set(null);
    });
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected async add(event: Event): Promise<void> {
    event.preventDefault();
    if (this.busy) return;
    this.error.set(null);
    const sheet = this.sheets.current();
    const actor = this.session.user();
    if (!sheet || !actor) {
      this.error.set('Load a sheet first.');
      return;
    }
    const reason = this.text().trim();
    if (!reason) {
      this.error.set('Type a void reason.');
      return;
    }
    if (this.service.voidReasons().includes(reason)) {
      this.error.set(`"${reason}" is already a void reason.`);
      return;
    }
    this.busy = true;
    try {
      await this.service.addVoidReason(sheet.id, actor, reason);
      this.text.set('');
    } catch (e) {
      this.error.set(messageOf(e) ?? 'The void reason could not be added.');
    } finally {
      this.busy = false;
    }
  }
}
