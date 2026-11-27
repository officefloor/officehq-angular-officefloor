import { Component, input, signal } from '@angular/core';
import { PolicyVersionLine } from '../../core/session';

/** The sheet's policy versions, oldest first: one line per version with how many claims fall under it. */
@Component({
  selector: 'app-policy-versions',
  template: `
    <section aria-labelledby="policy-versions-heading">
      <h3 id="policy-versions-heading">Policy versions</h3>
      <button type="button" data-testid="policy-show" (click)="shown.set(true)">Show policy versions</button>
      @if (shown()) {
        @if (versions().length === 0) {
          <p>No policy versions yet.</p>
        } @else {
          <ul>
            @for (v of versions(); track v.version) {
              <li data-testid="policy-line">{{ line(v) }}</li>
            }
          </ul>
        }
      }
    </section>
  `,
})
export class PolicyVersions {
  readonly versions = input<PolicyVersionLine[]>([]);
  protected readonly shown = signal(false);

  /** <version> <from or start> <key>=<value> <claim count> */
  protected line(v: PolicyVersionLine): string {
    return `${v.version} ${v.from ?? 'start'} ${v.key}=${v.value ?? ''} ${v.claims}`;
  }
}
