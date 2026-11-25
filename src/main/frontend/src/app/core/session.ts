import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Sheet {
  id: string;
}

// Who is signed in and which sheet is active. Signing in is by name only (no password).
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<Sheet | null>(null);

  signIn(name: string): boolean {
    const trimmed = name.trim();
    if (!trimmed) return false;
    this.user.set(trimmed);
    return true;
  }

  /** Load a sheet by id; a sheet never loaded before starts empty. Rejects with a message. */
  async loadSheet(id: string): Promise<void> {
    const trimmed = id.trim();
    if (!trimmed) throw new Error('Enter a sheet id.');
    try {
      const sheet = await firstValueFrom(
        this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(trimmed)}`, null),
      );
      this.sheet.set(sheet);
    } catch (e) {
      const msg =
        e instanceof HttpErrorResponse && typeof e.error?.error === 'string'
          ? e.error.error
          : 'The sheet could not be loaded.';
      throw new Error(msg);
    }
  }
}
