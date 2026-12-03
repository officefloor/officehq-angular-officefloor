import { Injectable, computed, signal } from '@angular/core';

/**
 * Who is signed in (a typed name, no password) and which sheet is active. Everything else in the
 * app is kept per sheet, so features read `sheetId()` and `user()` from here.
 */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly userState = signal<string | null>(null);
  private readonly sheetState = signal<string | null>(null);

  readonly user = this.userState.asReadonly();
  readonly sheetId = this.sheetState.asReadonly();
  readonly signedIn = computed(() => this.userState() !== null);

  signIn(name: string): boolean {
    const trimmed = name.trim();
    if (!trimmed) return false;
    this.userState.set(trimmed);
    return true;
  }

  loadSheet(id: string): boolean {
    const trimmed = id.trim();
    if (!trimmed) return false;
    this.sheetState.set(trimmed);
    return true;
  }
}
