import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A person in a crew: their id and name. */
export interface CrewPerson {
  personId: string;
  name: string;
}

/** A crew: its name, its lead, and its members in the order added. */
export interface Crew {
  name: string;
  /** null when the crew has no lead (its lead was transferred away). */
  lead: CrewPerson | null;
  members: CrewPerson[];
}

/** The sheet's crews, in the order added. */
@Injectable({ providedIn: 'root' })
export class Crews {
  private readonly http = inject(HttpClient);

  readonly list = signal<Crew[]>([]);

  /** Reads a sheet's crews from the store (without showing them). */
  fetch(sheetId: string, user: string): Promise<Crew[]> {
    return firstValueFrom(
      this.http.get<Crew[]>(`/api/sheets/${encodeURIComponent(sheetId)}/crews`, { headers: headers(user) }),
    );
  }

  /** Adds a crew with its lead (a person's id); rejects (and changes nothing) when refused. */
  async add(sheetId: string, user: string, name: string, leadId: string): Promise<void> {
    this.list.set(
      await firstValueFrom(
        this.http.post<Crew[]>(
          `/api/sheets/${encodeURIComponent(sheetId)}/crews`,
          { name, leadId },
          { headers: headers(user) },
        ),
      ),
    );
  }

  /** Adds a person (by id) to a crew; rejects (and changes nothing) when refused. */
  async addMember(sheetId: string, user: string, crew: string, personId: string): Promise<void> {
    this.list.set(
      await firstValueFrom(
        this.http.post<Crew[]>(
          `/api/sheets/${encodeURIComponent(sheetId)}/crew-members`,
          { crew, personId },
          { headers: headers(user) },
        ),
      ),
    );
  }
}

function headers(user: string): HttpHeaders {
  return new HttpHeaders({ 'X-User': user });
}
