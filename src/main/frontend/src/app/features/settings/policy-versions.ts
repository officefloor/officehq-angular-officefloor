import { Component, computed, inject, signal } from '@angular/core';
import { ClaimsStore } from '../claims/claims-store';
import { SettingsStore } from './settings-store';

/** One policy version as shown: its number, from-date (or start), the setting it changed and its claims. */
export interface PolicyLine {
  version: number;
  from: string;
  key: string;
  value: string;
  claims: number;
}

// The sheet's policy versions, oldest first: each with its from-date (start when it counts always),
// the policy setting it changed and how many claims have it as their policy version.
@Component({
  selector: 'app-policy-versions',
  template: `
    <section aria-labelledby="policy-versions-heading">
      <h2 id="policy-versions-heading">Policy versions</h2>
      <button type="button" data-testid="policy-show" (click)="shown.set(true)">Show policy versions</button>
      @if (shown()) {
        <ol aria-label="Policy versions, oldest first">
          @for (l of lines(); track l.version) {
            <li data-testid="policy-line">{{ l.version }} {{ l.from }} {{ l.key }}={{ l.value }} {{ l.claims }}</li>
          } @empty {
            <li>No policy versions.</li>
          }
        </ol>
      }
    </section>
  `,
})
export class PolicyVersions {
  private readonly settings = inject(SettingsStore);
  private readonly claims = inject(ClaimsStore);

  /** Whether the list is shown. */
  readonly shown = signal(false);

  /** A line per policy version, oldest first, with the count of claims whose policy version it is. */
  readonly lines = computed<PolicyLine[]>(() => {
    const counts = new Map<number, number>();
    for (const c of this.claims.claims()) {
      const v = this.settings.policyVersionOn(c.date);
      counts.set(v, (counts.get(v) ?? 0) + 1);
    }
    return this.settings.policyVersions().map((p) => ({
      version: p.version,
      from: p.from ?? 'start',
      key: p.key,
      value: p.value ?? '',
      claims: counts.get(p.version) ?? 0,
    }));
  });
}
