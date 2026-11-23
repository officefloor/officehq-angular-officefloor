import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

export interface SheetDto {
  id: string;
}

// The active sheet. A sheet is chosen by id and re-read from the server each time it is loaded;
// a sheet never loaded before starts empty.
@Injectable({ providedIn: 'root' })
export class SheetStore {
  private readonly http = inject(HttpClient);
  readonly current = signal<SheetDto | null>(null);
  private seq = 0;

  async load(id: string): Promise<void> {
    const mine = ++this.seq;
    const sheet = await firstValueFrom(
      this.http.put<SheetDto>(`/api/sheets/${encodeURIComponent(id)}`, {}),
    );
    if (mine === this.seq) this.current.set(sheet);
  }
}
