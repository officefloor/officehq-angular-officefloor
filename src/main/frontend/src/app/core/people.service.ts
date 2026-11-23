import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Claim } from './claims.service';

/** A grade's code: A, B or C, or one added to the sheet (one to three capital letters). */
export type Grade = string;
/** The grades every sheet has; a sheet's own are listed by the grades service. */
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

/** A grade a person holds from a date (yyyy-mm-dd); `from` null: from the beginning of time. */
export interface GradeFrom {
  grade: Grade;
  from: string | null;
}

/** A hold on a person from a date to a date (yyyy-mm-dd, both inclusive); `from` null: from the
 *  beginning of time, `to` null: no end. */
export interface HoldSpan {
  from: string | null;
  to: string | null;
}

/** Whether one of the person's holds covers the date (yyyy-mm-dd). */
export function heldOn(p: Person, date: string): boolean {
  return p.holds.some((h) => (h.from === null || date >= h.from) && (h.to === null || date <= h.to));
}

/** Whether the person's retirement date is reached on the sheet's today (yyyy-mm-dd): today on or after it. */
export function retiredOn(p: Person, today: string): boolean {
  return p.retiredFrom !== '' && today !== '' && today >= p.retiredFrom;
}

/**
 * Whether the person's open claims (unbound by a statement) dated on `date` leave every live total as of
 * the sheet's `today`: the person's retirement date is reached (a hold leaves nothing out; `date` is unused).
 */
export function leftOutLive(p: Person, _date: string, today: string): boolean {
  return retiredOn(p, today);
}

export interface Person {
  id: string;
  name: string;
  /** The grade in force on the sheet's today when the person was read. */
  grade: Grade;
  /** Every grade recorded for the person, each from its date; the first has none. */
  grades: GradeFrom[];
  /** Raised by one on every change; an edit sends the version it loaded. */
  version: number;
  /** How many statements were taken for the person. */
  statementCount: number;
  /** The last statement's due-total (two decimals, or 'n/a'); '' when none was taken. */
  statedTotal: string;
  /** The date (yyyy-mm-dd) of the last statement: the sheet's today then; '' when none was taken. */
  statementDate: string;
  /** Whether the person is retired: set as soon as a retirement date is, whatever the date. */
  retired: boolean;
  /** The date (yyyy-mm-dd) the person is retired from; '' when not retired. */
  retiredFrom: string;
  /** Whether the person has any hold. */
  held: boolean;
  /** The person's holds, oldest first: their open claims dated within one (and not bound by a
   *  statement) count in no live total. */
  holds: HoldSpan[];
  /** The ids of the people on the sheet named as the person's patrons. */
  patronIds: string[];
  /** Each patron's share (two decimals), aligned with patronIds, in the order they were named; adding to 100.00. */
  patronShares: string[];
  /** The person's own terms in days; '' when they have none. */
  terms: string;
  /** The person's contact, trimmed and lower-cased; '' when they have none. */
  contact: string;
  /** The person's tags, sorted and comma-and-space separated ("a, b"); '' when they have none. */
  tags: string;
  /** The person's aliases, sorted as names are compared. */
  aliases: string[];
  /** Whether the person's name or an alias is used on another sheet of the sheet's tree (its ancestors and
   *  descendants); a clashing person's edit is refused until it renames them to a name that does not clash. */
  clashing: boolean;
  /** The sheet a transferred person came from; '' for anyone else. */
  origin: string;
  /** The person's past retirements, oldest first: each from its date to the day they were unretired (yyyy-mm-dd). */
  pastRetirements: RetirementSpan[];
  /** One line per SNAPSHOT written for the person, oldest first: "<the day being left> <due-total>". */
  snapshots: string[];
  /** One line per statement still standing, in the order taken, as "<statement date> <due-total>". */
  statementLines: string[];
  /** The reason of the flag in force on the sheet's today ("" when none). */
  flag: string;
  /** The user named as the person's approver ("" when none). */
  approver: string;
}

/** A past retirement: from its date to the day the person was unretired (yyyy-mm-dd). */
export interface RetirementSpan {
  from: string;
  to: string;
}

/** A statement just taken: the person and their claims (newest first) as they now stand. */
export interface StatementResult {
  person: Person;
  claims: Claim[];
}

/** A quick-added claim with its person; `personAdded` when the quick-add added the person. */
export interface QuickAddResult {
  person: Person;
  personAdded: boolean;
  claim: Claim;
}

export interface PersonFields {
  name: string;
  grade: Grade;
  /** The date (yyyy-mm-dd) the grade is in force from; blank: the sheet's today. */
  gradeFrom: string;
  /** The person's own terms in days; blank for none. */
  terms: string;
  /** The date (yyyy-mm-dd) the terms are in force from; blank: from the beginning of time. */
  termsFrom?: string;
  /** The person's contact; blank for none. */
  contact: string;
  /** The person's tags, comma separated; blank for none. */
  tags: string;
}

/**
 * The person's grade in force on `date` (yyyy-mm-dd): the one recorded with the latest from-date on
 * or before it, the first grade applying from the beginning of time.
 */
export function gradeOn(p: Person, date: string): Grade {
  let best: GradeFrom | null = null;
  for (const g of p.grades ?? []) {
    if (g.from !== null && g.from > date) continue;
    if (best === null || (best.from ?? '') < (g.from ?? '')) best = g;
  }
  return best?.grade ?? p.grade;
}

/** The figures of every sheet below a sheet (its children, theirs, and so on), each as that sheet shows them, added up. */
export interface DescendantFigures {
  sheets: number;
  people: number;
  dueTotal: string;
  overdueTotal: string;
  /** The sheet's own figures as it stands now (read live, whatever the as-of date). */
  ownPeople: number;
  ownDueTotal: string;
  ownOverdueTotal: string;
  /** Per grade: the due-totals of the people on it (retired people left out), added up over the descendants. */
  gradeDueTotals: Record<string, string>;
  /** Per status: how many claims have it, over the descendants. */
  statusCounts: Record<string, number>;
  /** The sheet's own per-grade due-totals as it stands now (read live, whatever the as-of date). */
  ownGradeDueTotals: Record<string, string>;
  /** The sheet's own per-status claim counts as it stands now. */
  ownStatusCounts: Record<string, number>;
  /** Every person of the descendants, with their name, aliases and figures. */
  persons: PersonFigures[];
  /** The sheet's own people, with their name, aliases and figures. */
  ownPersons: PersonFigures[];
  /** How many claims that count are overdue, over the descendants. */
  overdueCount: number;
  /** The sheet's own count of overdue claims that count. */
  ownOverdueCount: number;
}

/** One person's figures, as their sheet shows them; dueTotal null when n/a. */
export interface PersonFigures {
  name: string;
  aliases: string[];
  dueTotal: string | null;
  overdueTotal: string;
  /** Their settled-total, open-total and cut total (0.00 when none). */
  settledTotal?: string;
  openTotal?: string;
  cutTotal?: string;
}

/** The people on a sheet, read from and written to the store. */
@Injectable({ providedIn: 'root' })
export class PeopleService {
  private readonly http = inject(HttpClient);

  private url(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/people`;
  }

  list(sheetId: string): Promise<Person[]> {
    return firstValueFrom(this.http.get<Person[]>(this.url(sheetId)));
  }

  /** The figures of the sheet's descendants added up (the sheet's own are not included). */
  descendantFigures(sheetId: string): Promise<DescendantFigures> {
    return firstValueFrom(
      this.http.get<DescendantFigures>(`/api/sheets/${encodeURIComponent(sheetId)}/descendant-figures`),
    );
  }

  /** Whether a sheet exists and its per-grade summary due-totals (retired people left out); reading never creates it. */
  gradeDueTotals(sheetId: string): Promise<{ exists: boolean; gradeDueTotals: Record<string, string> }> {
    return firstValueFrom(
      this.http.get<{ exists: boolean; gradeDueTotals: Record<string, string> }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/grade-due-totals`,
      ),
    );
  }

  add(sheetId: string, user: string, f: PersonFields): Promise<Person> {
    return firstValueFrom(this.http.post<Person>(this.url(sheetId), { user, ...f }));
  }

  /** Quick-add a DRAFT claim dated the sheet's today for the named person, adding the person (grade A) when the name is not on the sheet. */
  quickAdd(sheetId: string, user: string, name: string, amount: string): Promise<QuickAddResult> {
    return firstValueFrom(
      this.http.post<QuickAddResult>(`/api/sheets/${encodeURIComponent(sheetId)}/quick-claims`, { user, name, amount }),
    );
  }

  /** Take the person's statement: records their due-total and binds their counting claims to their figures now, or as of `asOf` (yyyy-mm-dd; blank: now). */
  statement(sheetId: string, personId: string, user: string, asOf = ''): Promise<StatementResult> {
    return firstValueFrom(
      this.http.post<StatementResult>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/statements`, { user, asOf }),
    );
  }

  /** Cancel the person's last statement (a steward only): the claims it bound are live again. */
  unstate(sheetId: string, personId: string, user: string): Promise<StatementResult> {
    return firstValueFrom(
      this.http.post<StatementResult>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/unstate`, { user }),
    );
  }

  /** Retire the person from a date (yyyy-mm-dd); blank takes the sheet's today. */
  retire(sheetId: string, personId: string, user: string, from: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/retire`, { user, from }),
    );
  }

  /** Unretire a retired person on the sheet's today; anyone not retired is refused. */
  unretire(sheetId: string, personId: string, user: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/unretire`, { user }),
    );
  }

  /** Swap the person with the one above (`up`) or below them in the list. */
  move(sheetId: string, personId: string, user: string, direction: 'up' | 'down'): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/move`, { user, direction }),
    );
  }

  /** Put the person on hold from a date (blank: the sheet's today) to an optional date (blank: no end). */
  hold(sheetId: string, personId: string, user: string, from: string, to: string): Promise<Person> {
    return firstValueFrom(
      this.http.put<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/hold`, { user, from, to }),
    );
  }

  /** Flag the person with a reason until a date (yyyy-mm-dd); a steward only. */
  flag(sheetId: string, personId: string, user: string, reason: string, until: string): Promise<Person> {
    return firstValueFrom(
      this.http.put<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/flag`, { user, reason, until }),
    );
  }

  /** Name the user who may approve or reject the person's PENDING claims as a steward may (blank: none). */
  setApprover(sheetId: string, personId: string, user: string, approver: string): Promise<Person> {
    return firstValueFrom(
      this.http.put<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/approver`, { user, approver }),
    );
  }

  /** The ids of the people on the sheet the user watches. */
  watched(sheetId: string, user: string): Promise<string[]> {
    return firstValueFrom(
      this.http.get<string[]>(`/api/sheets/${encodeURIComponent(sheetId)}/watches`, { params: { user } }),
    );
  }

  /** Start (`on` true) or stop watching the person as the user. */
  watch(sheetId: string, personId: string, user: string, on: boolean): Promise<{ personId: string; watched: boolean }> {
    return firstValueFrom(
      this.http.put<{ personId: string; watched: boolean }>(
        `${this.url(sheetId)}/${encodeURIComponent(personId)}/watch`,
        { user, on },
      ),
    );
  }

  /** Name another person on the sheet (by id) as the person's patron. */
  addPatron(sheetId: string, personId: string, user: string, patronId: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/patrons`, { user, patronId }),
    );
  }

  /** Merge the person into another person on the sheet (by id), as a steward: the other person as stored after. */
  merge(sheetId: string, personId: string, user: string, intoId: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/merge`, { user, intoId }),
    );
  }

  /** Undo the last merge into the person, as the steward who made it on the same sheet-today: the person as stored after. */
  mergeUndo(sheetId: string, personId: string, user: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/merge-undo`, { user }),
    );
  }

  /** Undo the transfer that brought the person to this sheet, as a steward on the day they arrived: the person as stored back on the sheet they came from. */
  transferUndo(sheetId: string, personId: string, user: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/transfer-undo`, { user }),
    );
  }

  /** Transfer the person to another sheet (by id), as a steward: the person as stored on that sheet after. */
  transfer(sheetId: string, personId: string, user: string, toSheetId: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/transfer`, { user, toSheetId }),
    );
  }

  /** Give the person an alias. */
  addAlias(sheetId: string, personId: string, user: string, alias: string): Promise<Person> {
    return firstValueFrom(
      this.http.post<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}/aliases`, { user, alias }),
    );
  }

  update(sheetId: string, personId: string, user: string, f: PersonFields, version: number): Promise<Person> {
    return firstValueFrom(
      this.http.put<Person>(`${this.url(sheetId)}/${encodeURIComponent(personId)}`, { user, ...f, version }),
    );
  }

  /** Import pasted lines of name,grade,terms,contact: every line is checked first; one refused line adds nobody. */
  importPeople(sheetId: string, user: string, text: string): Promise<{ added: number; updated: number }> {
    return firstValueFrom(
      this.http.post<{ added: number; updated: number }>(`/api/sheets/${encodeURIComponent(sheetId)}/import-people`, { user, text }),
    );
  }

  /** Give the selected people a grade from a date (blank: the sheet's today), in list order: how many changed. */
  bulkGrade(sheetId: string, user: string, personIds: string[], grade: Grade, gradeFrom: string): Promise<{ changed: number }> {
    return firstValueFrom(
      this.http.post<{ changed: number }>(`${this.url(sheetId)}/bulk-grade`, { user, personIds, grade, gradeFrom }),
    );
  }

  /** Retire the selected people from a date (blank: the sheet's today), in list order: how many were retired. */
  bulkRetire(sheetId: string, user: string, personIds: string[], from: string): Promise<{ retired: number }> {
    return firstValueFrom(
      this.http.post<{ retired: number }>(`${this.url(sheetId)}/bulk-retire`, { user, personIds, from }),
    );
  }

  /** Hold the selected people from a date (blank: the sheet's today) to an optional date, in list order: how many were held. */
  bulkHold(sheetId: string, user: string, personIds: string[], from: string, to: string): Promise<{ held: number }> {
    return firstValueFrom(
      this.http.post<{ held: number }>(`${this.url(sheetId)}/bulk-hold`, { user, personIds, from, to }),
    );
  }
}
