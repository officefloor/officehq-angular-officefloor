import { Injectable, signal } from '@angular/core';

/** The claims selected (by their checkbox) for a bulk action on the active sheet. */
@Injectable({ providedIn: 'root' })
export class ClaimSelection {
  private readonly state = signal<ReadonlySet<number>>(new Set());

  readonly ids = this.state.asReadonly();

  has(id: number): boolean {
    return this.state().has(id);
  }

  set(id: number, selected: boolean): void {
    this.state.update((s) => {
      const next = new Set(s);
      if (selected) next.add(id);
      else next.delete(id);
      return next;
    });
  }

  clear(): void {
    this.state.set(new Set());
  }
}
