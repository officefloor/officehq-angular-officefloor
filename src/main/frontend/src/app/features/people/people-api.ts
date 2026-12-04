import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Claim, HoldSpan } from '../claims/claims-api';
import { GradeFrom } from '../rates/rates-api';

/** The key the people list's read of the sheet is marked by (see `Session.whenRead`). */
export const PEOPLE_READ = 'people';

export const GRADES = ['A', 'B', 'C'] as const;

/** A person on a sheet as the server returns it. */
export interface Person {
  id: number;
  name: string;
  /** The grade in force on the sheet's today. */
  grade: string;
  /** Every grade recorded for them, each from a date (the first from the beginning of time). */
  grades: GradeFrom[];
  /** Goes up by one each time the person is saved. */
  version: number;
  /** How many statements were taken for them. */
  statementCount: number;
  /** The last statement's due-total (two decimals); null when none was taken or it was n/a. */
  statedTotal: string | null;
  /** The last statement's date (the sheet's today when taken, or the date it was taken as of); null when none was taken. */
  statementDate: string | null;
  /** The date they are retired from; null when not retired. Set at all, they count as retired. */
  retiredFrom: string | null;
  /** Whether they have any hold. */
  held: boolean;
  /** Their holds, oldest first: while one covers the sheet's today they get no pool cut; their claims count in every total. */
  holds: HoldSpan[];
  /** The ids of the other people on the sheet named as their patrons, in the order named (shares are split in this order). */
  patronIds: number[];
  /** Their own terms in force on the sheet's today (whole days a claim is due by after its date); null when they have none. */
  terms: number | null;
  /** Their contact (trimmed, lower-cased); null when they have none. */
  contact: string | null;
  /** Their tags, sorted and comma separated (no spaces); null when they have none. */
  tags?: string | null;
  /** Their aliases (trimmed), sorted as names are compared. */
  aliases: string[];
  /** Whether their name or an alias is also a name or alias on another sheet of the sheet's tree. */
  clashing: boolean;
  /** The sheet they were transferred from; null when they were not transferred here. */
  origin: string | null;
  /** Their past retirements (from the date retired from to the day unretired), oldest first. */
  retirements: RetirementSpan[];
  /** One line per SNAPSHOT written for them, oldest first: the day being left and their due-total then. */
  snapshots?: string[];
  /** One line per statement still standing, oldest first (by date): its date and its due-total (n/a when none). */
  statements?: string[];
  /** A steward's flag: its reason (null: none) and until-date (yyyy-mm-dd), in force while the sheet's today is on or before it. */
  flagReason?: string | null;
  flagUntil?: string | null;
  /** The user who may approve or reject their PENDING claims as a steward may (null: none). */
  approver?: string | null;
}

/** A past retirement: retired from a date, unretired on a later date (yyyy-mm-dd). */
export interface RetirementSpan {
  from: string;
  to: string;
}

/** The figures of a sheet's descendants (the sheet itself left out), each sheet's as that sheet shows it. */
export interface Consolidated {
  peopleCount: number;
  /** Their due-totals added up (two decimals). */
  dueTotal: string;
  /** Their overdue-totals added up (two decimals). */
  overdueTotal: string;
  /** The sheet's own figures as it stands now (never as of a date). */
  ownPeopleCount: number;
  ownDueTotal: string;
  ownOverdueTotal: string;
  /** Per grade: the due-totals of their people on it (retired left out) added up (two decimals). */
  gradeDueTotals: Record<string, string>;
  /** Per status: how many of their claims have it. */
  statusCounts: Record<string, number>;
  /** Each of their people's due-total (n/a left out), two decimals. */
  dueFigures?: string[];
  /** Each of their people's overdue-total, two decimals. */
  overdueFigures?: string[];
  /** Per person of theirs: their name, then their aliases. */
  names?: string[][];
  /** Each of their people's settled-total, open-total and cut total, two decimals. */
  settledFigures?: string[];
  openFigures?: string[];
  cutFigures?: string[];
}

/** A statement taken: the person as stored now and their claims (newest first) as it bound them. */
export interface StatementResult {
  person: Person;
  claims: Claim[];
}

export interface PersonInput {
  name: string;
  grade: string;
  /** The date the grade is given from (yyyy-mm-dd); blank: the sheet's today. */
  gradeFrom: string;
  /** Their own terms (whole days); blank: none. */
  terms: string;
  /** The date their terms are given from (yyyy-mm-dd); blank: from the beginning of time. */
  termsFrom?: string;
  /** Their contact; blank: none. */
  contact: string;
  /** Their tags, comma separated (each trimmed and lower-cased, repeats dropped); blank: none. */
  tags?: string;
  /** On an edit: the version the editor loaded; the save is refused if it is no longer current. */
  version?: number;
}

/** A quick-add done: the person (new, or the one already of that name) and the claim made for them. */
export interface QuickAddResult {
  person: Person;
  claim: Claim;
}

/** A paste done: how many lines went through (added or updated, each opened), and the claims in line order. */
export interface PasteResult {
  added: number;
  claims: Claim[];
}

/** An import done: how many people were added and how many updated, and those people in the order of their lines. */
export interface ImportResult {
  added: number;
  updated: number;
  people: Person[];
}

/** A bulk grade done: how many people were changed, and those people as stored now. */
export interface BulkGradeResult {
  changed: number;
  people: Person[];
}

/** A bulk retire done: how many people were retired, and those people as stored now. */
export interface BulkRetireResult {
  retired: number;
  people: Person[];
}

/** A bulk hold done: how many people were held, and those people as stored now. */
export interface BulkHoldResult {
  held: number;
  people: Person[];
}

/** The person as stored now, when a save was refused because someone else saved them first. */
export function conflictCurrent(e: unknown): Person | null {
  if (e instanceof HttpErrorResponse && e.status === 409) {
    const body = e.error as { current?: Person } | null;
    if (body && body.current && typeof body.current.id === 'number') return body.current;
  }
  return null;
}

/** The people endpoints of a sheet. */
@Injectable({ providedIn: 'root' })
export class PeopleApi {
  private readonly http = inject(HttpClient);

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/people`;
  }

  /** The figures of the sheet's descendants: the sheets naming it as their parent, and theirs in turn. */
  consolidated(sheetId: string): Observable<Consolidated> {
    return this.http.get<Consolidated>(`/api/sheets/${encodeURIComponent(sheetId)}/consolidated`);
  }

  list(sheetId: string): Observable<Person[]> {
    return this.http.get<Person[]>(this.base(sheetId));
  }

  add(sheetId: string, person: PersonInput): Observable<Person> {
    return this.http.post<Person>(this.base(sheetId), person);
  }

  /** Take a person's statement: now, or as of a date (yyyy-mm-dd) on or before the sheet's today. */
  statement(sheetId: string, id: number, asOf: string | null = null): Observable<StatementResult> {
    const query = asOf ? `?asof=${encodeURIComponent(asOf)}` : '';
    return this.http.post<StatementResult>(`${this.base(sheetId)}/${id}/statement${query}`, {});
  }

  /** Cancel a person's last statement (a steward only). */
  cancelStatement(sheetId: string, id: number): Observable<StatementResult> {
    return this.http.delete<StatementResult>(`${this.base(sheetId)}/${id}/statement`);
  }

  /** Swap a person with the one above (up) or below (down) in the list; answers the people in their new order. */
  move(sheetId: string, id: number, direction: 'up' | 'down'): Observable<Person[]> {
    return this.http.post<Person[]>(`${this.base(sheetId)}/${id}/move`, { direction });
  }

  /** Retire a person from a date (blank: the sheet's today). */
  retire(sheetId: string, id: number, from: string): Observable<Person> {
    return this.http.post<Person>(`${this.base(sheetId)}/${id}/retire`, { from });
  }

  /** Unretire a retired person on the sheet's today, keeping the retirement as a past one. */
  unretire(sheetId: string, id: number): Observable<Person> {
    return this.http.post<Person>(`${this.base(sheetId)}/${id}/unretire`, {});
  }

  /** Add a hold on a person from a date (blank: the sheet's today) to an optional date (blank: open-ended). */
  hold(sheetId: string, id: number, from: string, to: string): Observable<Person> {
    return this.http.post<Person>(`${this.base(sheetId)}/${id}/hold`, { from, to });
  }

  /** Set the person's approver (blank: none). */
  setApprover(sheetId: string, id: number, user: string): Observable<Person> {
    return this.http.put<Person>(`${this.base(sheetId)}/${id}/approver`, { user });
  }

  /** Flag a person (stewards only) with a reason until a date (blank: the sheet's today). */
  flag(sheetId: string, id: number, reason: string, until: string): Observable<Person> {
    return this.http.post<Person>(`${this.base(sheetId)}/${id}/flag`, { reason, until });
  }

  /** The ids of the people on the sheet the signed-in user watches. */
  watches(sheetId: string): Observable<number[]> {
    return this.http.get<number[]>(`/api/sheets/${encodeURIComponent(sheetId)}/watches`);
  }

  /** Start (on) or stop the signed-in user watching a person. */
  watch(sheetId: string, id: number, on: boolean): Observable<{ personId: number; watched: boolean }> {
    return this.http.put<{ personId: number; watched: boolean }>(`${this.base(sheetId)}/${id}/watch`, { on });
  }

  /** Give the person an alias. */
  addAlias(sheetId: string, id: number, alias: string): Observable<Person> {
    return this.http.post<Person>(`${this.base(sheetId)}/${id}/aliases`, { alias });
  }

  /** Name another person on the sheet as the person's patron. */
  addPatron(sheetId: string, id: number, patronId: number): Observable<Person> {
    return this.http.post<Person>(`${this.base(sheetId)}/${id}/patrons`, { patronId });
  }

  /** Merge the person into another on the sheet (a steward only): they leave the sheet. */
  merge(sheetId: string, id: number, intoId: number): Observable<Person> {
    return this.http.post<Person>(`${this.base(sheetId)}/${id}/merge`, { intoId });
  }

  /** Undo the last merge into the person (whoever made it, the same sheet-today): the merged person is back. */
  undoMerge(sheetId: string, id: number): Observable<Person> {
    return this.http.post<Person>(`${this.base(sheetId)}/${id}/merge-undo`, {});
  }

  /** Undo the transfer that brought the person here (a steward, the day they arrived): they go back. */
  undoTransfer(sheetId: string, id: number): Observable<Person> {
    return this.http.post<Person>(`${this.base(sheetId)}/${id}/transfer-undo`, {});
  }

  /** Transfer the person to another sheet by id (a steward only): they leave this sheet. */
  transfer(sheetId: string, id: number, toSheet: string): Observable<Person> {
    return this.http.post<Person>(`${this.base(sheetId)}/${id}/transfer`, { toSheet });
  }

  /** A DRAFT claim of the amount, dated the sheet's today, for the named person (added with the sheet's default grade if new; blank: A). */
  quickAdd(sheetId: string, input: { name: string; amount: string }): Observable<QuickAddResult> {
    return this.http.post<QuickAddResult>(`/api/sheets/${encodeURIComponent(sheetId)}/quick-add`, input);
  }

  /** A DRAFT claim per line of name,amount,date,note, all or none. */
  paste(sheetId: string, text: string): Observable<PasteResult> {
    return this.http.post<PasteResult>(`/api/sheets/${encodeURIComponent(sheetId)}/paste`, { text });
  }

  /** A person per line of name,grade,terms,contact, all or none. */
  importPeople(sheetId: string, text: string): Observable<ImportResult> {
    return this.http.post<ImportResult>(`${this.base(sheetId)}/import`, { text });
  }

  /** Give each selected person (in list order) the grade from a date (blank: the sheet's today). */
  bulkGrade(sheetId: string, ids: readonly number[], grade: string, gradeFrom: string): Observable<BulkGradeResult> {
    return this.http.post<BulkGradeResult>(`${this.base(sheetId)}/bulk-grade`, { ids, grade, gradeFrom });
  }

  /** Retire each selected person (in list order) from a date (blank: the sheet's today). */
  bulkRetire(sheetId: string, ids: readonly number[], from: string): Observable<BulkRetireResult> {
    return this.http.post<BulkRetireResult>(`${this.base(sheetId)}/bulk-retire`, { ids, from });
  }

  /** Hold each selected person (in list order) from a date (blank: the sheet's today) to an optional date. */
  bulkHold(sheetId: string, ids: readonly number[], from: string, to: string): Observable<BulkHoldResult> {
    return this.http.post<BulkHoldResult>(`${this.base(sheetId)}/bulk-hold`, { ids, from, to });
  }

  update(sheetId: string, id: number, person: PersonInput): Observable<Person> {
    return this.http.put<Person>(`${this.base(sheetId)}/${id}`, person);
  }
}
