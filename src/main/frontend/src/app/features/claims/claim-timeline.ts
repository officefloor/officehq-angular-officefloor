import { HttpClient } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

interface AuditLines {
  lines: string[];
}

/** A claim's timeline: on request, the audit lines about the claim as the audit file holds them, newest
 *  first — those carrying its number, or for a claim with no number those naming its person, amount and
 *  date together. It reads the file; it is not a second record. */
@Component({
  selector: 'app-claim-timeline',
  template: `
    <button type="button" data-testid="claim-timeline" [disabled]="busy()" (click)="show()">
      Timeline<span class="visually-hidden"> of {{ label() }}</span>
    </button>
    @if (error(); as err) {
      <span role="alert" data-testid="claim-timeline-error">{{ err }}</span>
    }
    @if (shown()) {
      <ol class="claim-timeline" [attr.aria-label]="'Timeline of ' + label() + ', newest first'">
        @for (line of lines(); track $index) {
          <li data-testid="claim-timeline-line">{{ line }}</li>
        }
      </ol>
    }
  `,
})
export class ClaimTimeline {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  readonly claimId = input.required<number>();
  readonly label = input('claim');
  protected readonly lines = signal<string[]>([]);
  protected readonly shown = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly busy = signal(false);

  protected async show(): Promise<void> {
    const sheet = this.session.sheet();
    if (!sheet || this.busy()) return;
    this.error.set(null);
    this.lines.set([]);
    this.busy.set(true);
    try {
      const res = await firstValueFrom(
        this.http.get<AuditLines>(
          `/api/sheets/${encodeURIComponent(sheet.id)}/claims/${encodeURIComponent(String(this.claimId()))}/timeline`,
        ),
      );
      this.lines.set(res.lines);
      this.shown.set(true);
    } catch {
      this.error.set('The timeline could not be read.');
    } finally {
      this.busy.set(false);
    }
  }
}
