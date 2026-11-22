import { Injectable, signal } from '@angular/core';

/** Who is signed in on this screen. There is no password: a typed name is the user. */
@Injectable({ providedIn: 'root' })
export class Session {
  readonly user = signal<string | null>(null);

  signIn(name: string): boolean {
    const trimmed = name.trim();
    if (!trimmed) return false;
    this.user.set(trimmed);
    return true;
  }
}
