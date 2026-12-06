import { Component, inject, signal } from '@angular/core';
import { PolicyVersions } from '../../core/policy-versions';
import { Session } from '../../core/session';

// The sheet's policy versions: a show button and one "<version> <from> <key>=<value> <claims>" line per version.
@Component({
  selector: 'app-policy-panel',
  template: `
    <section aria-labelledby="policy-heading">
      <h2 id="policy-heading">Policy versions</h2>
      <button type="button" data-testid="policy-show" (click)="show()">Show policy versions</button>
      @if (error()) {
        <p role="alert" data-testid="policy-error">{{ error() }}</p>
      }
      <ul data-testid="policy-list">
        @for (line of lines(); track $index) {
          <li data-testid="policy-line">{{ line }}</li>
        }
      </ul>
    </section>
  `,
})
export class PolicyPanel {
  private readonly versions = inject(PolicyVersions);
  private readonly session = inject(Session);
  protected readonly lines = signal<string[]>([]);
  protected readonly error = signal('');
  /** Counts presses, so only the latest press's answer is shown. */
  private seq = 0;

  protected async show(): Promise<void> {
    this.error.set('');
    const sheet = this.session.sheet();
    if (!sheet) return;
    const mine = ++this.seq;
    this.lines.set([]);
    try {
      const versions = await this.versions.fetch(sheet.id, this.session.user() ?? '');
      if (mine === this.seq) {
        this.lines.set(versions.map((v) => `${v.version} ${v.from} ${v.key}=${v.value} ${v.claims}`));
      }
    } catch {
      if (mine === this.seq) this.error.set('The policy versions could not be read.');
    }
  }
}
