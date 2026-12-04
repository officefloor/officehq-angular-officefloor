import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface Sheet {
  id: string;
}

/** The signed-in name and the active sheet: everything else in the app is kept per sheet. */
@Injectable({ providedIn: 'root' })
export class Session {
  private readonly http = inject(HttpClient);

  readonly user = signal<string | null>(null);
  readonly sheet = signal<Sheet | null>(null);

  signIn(name: string): void {
    this.user.set(name.trim());
    this.sheet.set(null);
  }

  /** Re-reads the sheet from the store; a sheet never loaded before starts empty. */
  async loadSheet(id: string): Promise<void> {
    const headers = new HttpHeaders({ 'X-User': this.user() ?? '' });
    const sheet = await firstValueFrom(
      this.http.put<Sheet>(`/api/sheets/${encodeURIComponent(id.trim())}`, null, { headers }),
    );
    this.sheet.set(sheet);
  }
}
