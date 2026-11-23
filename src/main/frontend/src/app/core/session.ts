import { Injectable, signal } from '@angular/core';

// Who is signed in. There is no password: a person signs in by typing a name.
@Injectable({ providedIn: 'root' })
export class Session {
  readonly user = signal('');

  signIn(name: string): void {
    this.user.set(name.trim());
  }
}
