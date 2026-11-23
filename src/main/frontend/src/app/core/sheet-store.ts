import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, firstValueFrom } from 'rxjs';

export type Grade = 'A' | 'B' | 'C';

export interface PersonDto {
  id: number;
  name: string;
  grade: Grade;
}

export interface PersonInput {
  name: string;
  grade: Grade;
}

export interface SheetDto {
  id: string;
  /** The sheet's today (yyyy-MM-dd): every date-dependent rule and default date uses it. */
  today: string;
  /** The sheet's people, in the order they were added. */
  people: PersonDto[];
}

// The active sheet. A sheet is chosen by id and re-read from the server each time it is loaded;
// a sheet never loaded before starts empty.
@Injectable({ providedIn: 'root' })
export class SheetStore {
  private readonly http = inject(HttpClient);
  readonly current = signal<SheetDto | null>(null);
  /** The active sheet's today, never the real clock; '' when no sheet is loaded. */
  readonly today = computed(() => this.current()?.today ?? '');
  private seq = 0;

  async load(id: string): Promise<void> {
    const mine = ++this.seq;
    const sheet = await firstValueFrom(
      this.http.put<SheetDto>(`/api/sheets/${encodeURIComponent(id)}`, {}),
    );
    if (mine === this.seq) this.current.set(sheet);
  }

  /** Change the active sheet's today. Rejects (HTTP 400) when the date is not a real date. */
  async setToday(today: string): Promise<void> {
    const sheet = this.current();
    if (!sheet) throw new Error('No sheet loaded.');
    const mine = ++this.seq;
    const updated = await firstValueFrom(
      this.http.put<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/today`, { today }),
    );
    if (mine === this.seq) this.current.set(updated);
  }

  /** Add a person to the active sheet. Rejects (HTTP 400) when the name is empty. */
  async addPerson(person: PersonInput): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.post<SheetDto>(`/api/sheets/${encodeURIComponent(sheet.id)}/people`, person),
    );
  }

  /** Change a person on the active sheet. Rejects when refused (empty name, unknown person). */
  async editPerson(id: number, person: PersonInput): Promise<void> {
    const sheet = this.requireSheet();
    await this.apply(
      this.http.put<SheetDto>(
        `/api/sheets/${encodeURIComponent(sheet.id)}/people/${encodeURIComponent(id)}`,
        person,
      ),
    );
  }

  private requireSheet(): SheetDto {
    const sheet = this.current();
    if (!sheet) throw new Error('No sheet loaded.');
    return sheet;
  }

  private async apply(request: Observable<SheetDto>): Promise<void> {
    const mine = ++this.seq;
    const updated = await firstValueFrom(request);
    if (mine === this.seq) this.current.set(updated);
  }
}
