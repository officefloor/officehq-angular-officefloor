import { Component, input } from '@angular/core';
import { FigurePipe } from '../../core/figure.pipe';
import { Period } from '../../core/session';

// The classic summary, shown beside the summary: per period, its classic due-total (claims counted by their status
// now; a closed period shows the figure fixed when it closed), and the sheet's classic due-total (everyone's
// due-total added up, not trimmed).
@Component({
  imports: [FigurePipe],
  selector: 'app-classic-summary',
  template: `
    <section aria-labelledby="classic-summary-heading">
      <h2 id="classic-summary-heading">Classic summary</h2>

      <table>
        <caption>By period</caption>
        <thead>
          <tr>
            <th scope="col">Period</th>
            <th scope="col">Due-total</th>
          </tr>
        </thead>
        <tbody>
          @for (p of periods(); track p.name) {
            <tr>
              <th scope="row">{{ p.name | figure }}</th>
              <td [attr.data-testid]="'classic-period-' + p.name + '-due-total'">{{ p.classicDueTotal | figure }}</td>
            </tr>
          }
        </tbody>
      </table>

      <dl>
        <dt>Due-total</dt>
        <dd data-testid="classic-due-total">{{ dueTotal() | figure }}</dd>
      </dl>
    </section>
  `,
})
export class ClassicSummary {
  readonly periods = input.required<Period[]>();
  readonly dueTotal = input.required<string>();
}
