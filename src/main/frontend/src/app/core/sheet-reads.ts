import { Injectable } from '@angular/core';

/**
 * The sheet reads in flight: each panel's re-read of the active sheet (on a load, or on setting or
 * clearing the as-of date) is tracked here, so an export can wait for the figures it is built from
 * to be the ones of the sheet as now shown — as of the date while one is set.
 */
@Injectable({ providedIn: 'root' })
export class SheetReads {
  private readonly pending = new Set<Promise<unknown>>();

  /** Track a read until it settles; returns it unchanged. */
  track<T>(read: Promise<T>): Promise<T> {
    this.pending.add(read);
    const done = () => this.pending.delete(read);
    read.then(done, done);
    return read;
  }

  /** Resolves once no read is in flight, including reads started by others settling (such as the
   *  ancestors' rates, read once the settings are). */
  async settled(): Promise<void> {
    do {
      await Promise.allSettled([...this.pending]);
      await new Promise((r) => setTimeout(r, 25));
    } while (this.pending.size > 0);
  }
}
