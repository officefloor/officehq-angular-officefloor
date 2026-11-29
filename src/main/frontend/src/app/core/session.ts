import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

interface SheetResponse {
  id: string;
}

/** Who is signed in and which sheet is active. Everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheetId = signal<string | null>(null);

  signIn(name: string): boolean {
    const n = name.trim();
    if (!n) return false;
    this.user.set(n);
    return true;
  }

  /** Loads a sheet by id; a sheet never loaded before starts empty. */
  async loadSheet(id: string): Promise<void> {
    const sheetId = id.trim();
    if (!sheetId) throw new Error('Enter a sheet id.');
    const user = this.user();
    if (!user) throw new Error('Sign in first.');
    const sheet = await firstValueFrom(
      this.http.put<SheetResponse>(`/api/sheets/${encodeURIComponent(sheetId)}`, { user }),
    );
    this.sheetId.set(sheet.id);
  }
}
