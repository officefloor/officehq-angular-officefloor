import { HttpInterceptorFn } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { finalize } from 'rxjs';

/**
 * Counts the requests to the store still in flight. A screen re-reads the sheet in many parts (people, claims,
 * rates, settings, pools…) after its sheet or as-of date changes; an export waits for {@link idle} so it is built
 * from the figures the screen now stands for, never from a half-done reload.
 */
@Injectable({ providedIn: 'root' })
export class StoreReads {
  private inFlight = 0;
  private waiters: (() => void)[] = [];

  /** @internal by {@link storeReadsInterceptor}. */
  started(): void {
    this.inFlight++;
  }

  /** @internal by {@link storeReadsInterceptor}. */
  ended(): void {
    this.inFlight = Math.max(0, this.inFlight - 1);
    if (this.inFlight === 0) {
      const waiters = this.waiters;
      this.waiters = [];
      waiters.forEach((w) => w());
    }
  }

  /**
   * Resolves once no request is in flight and the answers have been taken in (including any reads those answers
   * started in turn).
   */
  async idle(): Promise<void> {
    for (;;) {
      if (this.inFlight > 0) await new Promise<void>((resolve) => this.waiters.push(resolve));
      // let the answers' handlers run (they may start further reads)
      await new Promise<void>((resolve) => setTimeout(resolve, 0));
      if (this.inFlight === 0) return;
    }
  }
}

/** Keeps {@link StoreReads} counting every request to the store. */
export const storeReadsInterceptor: HttpInterceptorFn = (req, next) => {
  const reads = inject(StoreReads);
  reads.started();
  return next(req).pipe(finalize(() => reads.ended()));
};
