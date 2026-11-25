import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';

/** One grade of the comparison: this sheet's summary due-total and the other sheet's. */
interface CompareLine {
  grade: string;
  mine: string;
  theirs: string;
}

/** Compares this sheet with another, by id: per grade of this sheet, its summary due-total beside
 *  the other sheet's (0.00 for a grade the other has no one on); no lines for a sheet that does not exist. */
@Component({
  selector: 'app-sheet-compare',
  template: `
    <section aria-labelledby="compare-heading">
      <h2 id="compare-heading">Compare with another sheet</h2>
      <form (submit)="$event.preventDefault(); compare()">
        <label for="compare-sheet">Other sheet id</label>
        <input id="compare-sheet" data-testid="compare-sheet" [value]="other()"
          (input)="other.set($any($event.target).value)" />
        <button type="submit" data-testid="compare">Compare</button>
      </form>
      @if (lines().length) {
        <ul>
          @for (l of lines(); track l.grade) {
            <li data-testid="compare-line">{{ l.grade }} {{ l.mine }} {{ l.theirs }}</li>
          }
        </ul>
      } @else if (done()) {
        <p>No lines: that sheet does not exist.</p>
      }
    </section>
  `,
})
export class SheetCompare {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  protected readonly other = signal('');
  protected readonly lines = signal<CompareLine[]>([]);
  protected readonly done = signal(false);
  private seq = 0;

  protected async compare(): Promise<void> {
    const seq = ++this.seq;
    this.lines.set([]);
    this.done.set(false);
    const sheet = this.session.sheetId();
    const other = this.other().trim();
    if (!sheet || !other) {
      this.done.set(true);
      return;
    }
    try {
      const lines = await firstValueFrom(
        this.http.get<CompareLine[]>(`/api/sheets/${encodeURIComponent(sheet)}/compare`, { params: { with: other } }),
      );
      if (seq === this.seq) this.lines.set(lines ?? []);
    } catch {
      /* no lines */
    } finally {
      if (seq === this.seq) this.done.set(true);
    }
  }
}
