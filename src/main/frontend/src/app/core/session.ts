import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Sheet {
  id: string;
}

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<Sheet | null>(null);

  signIn(name: string): void {
    this.user.set(name);
    this.sheet.set(null);
  }

  /** Load a sheet by id, re-read from the store. A never-used id starts an empty sheet. */
  async loadSheet(id: string): Promise<void> {
    const user = this.user();
    if (!user) throw new Error('Sign in first.');
    const sheet = await firstValueFrom(
      this.http.post<Sheet>(`/api/sheets/${encodeURIComponent(id)}/load`, { user }),
    );
    this.sheet.set(sheet);
  }
}
