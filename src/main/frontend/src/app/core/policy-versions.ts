import { HttpClient, HttpHeaders } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

/** A policy version: its number, from-date ("start" when none), the setting it changed, its value, claim count and the due-total of those of its claims that count. */
export interface PolicyVersion {
  version: number;
  from: string;
  key: string;
  value: string;
  claims: number;
  dueTotal: string;
}

/** Reads a sheet's policy versions, oldest first. */
@Injectable({ providedIn: 'root' })
export class PolicyVersions {
  private readonly http = inject(HttpClient);

  /** The sheet's policy versions, oldest first. */
  fetch(sheetId: string, user: string): Promise<PolicyVersion[]> {
    return firstValueFrom(
      this.http.get<PolicyVersion[]>(`/api/sheets/${encodeURIComponent(sheetId)}/policy-versions`, {
        headers: new HttpHeaders({ 'X-User': user }),
      }),
    );
  }
}
