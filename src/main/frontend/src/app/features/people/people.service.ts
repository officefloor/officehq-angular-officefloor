import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { Session } from '../../core/session';
import { Claim, Claims } from '../claims/claims.service';
import { Period, Periods } from '../periods/periods.service';
import { Pools } from '../pools/pools.service';
import { Crews } from '../crews/crews.service';
import { Rate, Rates } from '../rates/rates.service';
import { GradeFrom, HoldFrom } from './grades';

/** A grade's code: A, B or C, or one added to the sheet (one to three capital letters). */
export type Grade = string;
/** The built-in grades every sheet has; a sheet's own list is `Grades.codes`. */
export const GRADES: readonly Grade[] = ['A', 'B', 'C'];

/** The figures of a sheet's descendants (the sheet itself left out), each sheet's as that sheet shows them, added up. */
export interface DescendantFigures {
  peopleCount: number;
  dueTotal: string;
  overdueTotal: string;
  /** The sheet's own figures as it stands now, whatever date the screen shows it as of. */
  ownPeopleCount?: number;
  ownDueTotal?: string;
  ownOverdueTotal?: string;
  /** Per grade, the due-totals of the descendants' people on it (retired people left out), added up. */
  gradeDueTotals?: Record<string, string>;
  /** Per status, how many of the descendants' claims have it. */
  statusCounts?: Record<string, number>;
  /** Each descendant person, every sheet's: name, aliases and their own figures as their sheet shows them. */
  people?: DescendantPerson[];
  /** The descendants' overdue claims that count (each sheet's rollup overdue count), added up. */
  overdueCount?: number;
}

/** A person on a descendant sheet, with their due-total ("n/a" when none), overdue-total, settled-total,
 *  open-total and cut total. */
export interface DescendantPerson {
  sheet: string;
  name: string;
  aliases: string[];
  dueTotal: string;
  overdueTotal: string;
  settledTotal?: string;
  openTotal?: string;
  cutTotal?: string;
}

export interface Person {
  id: number;
  name: string;
  /** The grade in force on the sheet's today when the person was read; the list works it from {@link grades}. */
  grade: Grade;
  /** Every grade recorded for the person, the one from the start first, then by from-date. */
  grades: GradeFrom[];
  /** The stored version; an edit names the one its editor loaded. */
  version: number;
  /** How many statements have been taken of the person. */
  statementCount: number;
  /** The last statement's due-total; null before the first. */
  statedTotal: string | null;
  /** The last statement's date (yyyy-mm-dd); null before the first. */
  statementDate: string | null;
  /** The date the person is retired from (yyyy-mm-dd); null when not retired. Set at all, they count as retired. */
  retiredFrom: string | null;
  /** The person's past retirements (each ended by unretiring them), in the order they ended. */
  retirements: PastRetirement[];
  /** The person's snapshot lines ("<day left> <due-total>"), one per SNAPSHOT written for them, oldest first. */
  snapshots?: string[];
  /** The person's statement lines ("<statement date> <due-total>"), one per statement still standing, oldest first. */
  statements?: string[];
  /** The sheet the person was transferred from; null when they were never transferred. */
  originSheet: string | null;
  /** The reason of the person's flag while the sheet's today is on or before its until-date; null when none is in force. */
  flag?: string | null;
  /** The user who may approve or reject the person's PENDING claims as a steward may; null when none. */
  approver?: string | null;
  /** Whether the person has any hold. */
  held: boolean;
  /** Every hold on the person, in the order they were added: their open claims dated within one, and
   *  not bound by a statement, count in no live total. */
  holds: HoldFrom[];
  /** The person's own terms (days) in force on the sheet's today: they fix the due-by of the person's new claims ahead of their grade's and
   *  the sheet's terms; null when they have none. */
  terms: number | null;
  /** The person's contact, trimmed and lower-cased; null when they have none. */
  contact: string | null;
  /** The person's tags, sorted and comma separated ("a,b"); null when they have none. */
  tags?: string | null;
  /** The other names the person goes by, sorted as names are compared. */
  aliases: string[];
  /** Whether their name or an alias is already a name or alias on another sheet of the tree. */
  clashing: boolean;
}

/** A retirement that has ended: retired from a date and unretired on a later one (yyyy-mm-dd). */
export interface PastRetirement {
  from: string;
  to: string;
}

/** A person on the sheet has named another person on it as their patron. */
export interface PatronLink {
  personId: number;
  patronId: number;
}

/** A patron of a person with their share, in hundredths (10000 is 100.00). */
export interface PatronShare {
  person: Person;
  share: number;
}

/** A signed-in user watches a person on the sheet. */
export interface WatchLink {
  personId: number;
  user: string;
}

/** A save refused because someone else saved the person since the editor loaded it. */
export class PersonConflict extends Error {
  constructor(
    message: string,
    readonly current: Person,
  ) {
    super(message);
  }
}

/** The people on the active sheet, in list order (by their positions; new people go to the end). */
@Injectable({ providedIn: 'root' })
export class People {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly claims = inject(Claims);
  private readonly rates = inject(Rates);
  private readonly periods = inject(Periods);
  private readonly pools = inject(Pools);
  private readonly crews = inject(Crews);
  private request = 0;

  readonly list = signal<Person[]>([]);
  /** Every patron named on the sheet. */
  readonly patronLinks = signal<PatronLink[]>([]);
  /**
   * Each person's patrons by person id, sorted by name, each with their share in hundredths: 100.00 split
   * equally among the patrons in the order they were named, each share rounded half to even to two decimals,
   * the remainder (100.00 less the shares added up) going to the first named.
   */
  readonly patrons = computed(() => {
    const byId = new Map(this.list().map((p) => [p.id, p]));
    const named = new Map<number, Person[]>();
    for (const link of this.patronLinks()) {
      const patron = byId.get(link.patronId);
      if (!patron) continue;
      const mine = named.get(link.personId) ?? [];
      mine.push(patron);
      named.set(link.personId, mine);
    }
    const out = new Map<number, PatronShare[]>();
    for (const [personId, mine] of named) {
      const n = mine.length;
      let each = Math.floor(10000 / n);
      const r = (10000 % n) * 2;
      if (r > n || (r === n && each % 2 === 1)) each += 1;
      const shares = mine.map((person) => ({ person, share: each }));
      shares[0].share += 10000 - each * n;
      shares.sort((a, b) => (a.person.name < b.person.name ? -1 : a.person.name > b.person.name ? 1 : 0));
      out.set(personId, shares);
    }
    return out;
  });
  /** Every watch on the sheet, in the order it was started. */
  readonly watchLinks = signal<WatchLink[]>([]);
  /** The ids of the people the signed-in user watches. */
  readonly watched = computed(() => {
    const user = this.session.user();
    return new Set(this.watchLinks().filter((w) => w.user === user).map((w) => w.personId));
  });
  /** Whether the list shows retired people: off when the screen opens, kept as it is across sheet loads. */
  readonly showRetired = signal(false);
  /** The figures of the active sheet's descendants as the store holds them; null until they arrive. */
  readonly descendants = signal<DescendantFigures | null>(null);
  /** The people the list shows: everyone when retired people are shown, else those not retired. */
  readonly visible = computed(() =>
    this.showRetired() ? this.list() : this.list().filter((p) => p.retiredFrom === null),
  );

  constructor() {
    // A hold no longer takes claims out of any total (it only removes the person's cut in the pools); but once
    // the sheet's today reaches a person's retirement date, their unbound open claims leave the live totals,
    // as a hold over every date would.
    effect(() => {
      const today = this.session.figureToday() ?? null;
      this.claims.holds.set(
        new Map(
          this.list().map((p) => {
            const retired = p.retiredFrom !== null && today !== null && today >= p.retiredFrom;
            return [p.id, retired ? [{ from: null, to: null }] : []];
          }),
        ),
      );
      this.claims.grades.set(new Map(this.list().map((p) => [p.id, p.grades])));
      this.claims.retired.set(
        new Set(
          this.list()
            .filter((p) => p.retiredFrom !== null && today !== null && today >= p.retiredFrom)
            .map((p) => p.id),
        ),
      );
    });
  }

  private base(sheetId: string): string {
    return `/api/sheets/${encodeURIComponent(sheetId)}/people`;
  }

  /** Re-read the active sheet's people, their claims, its rates and its periods from the store; empties them until they arrive. */
  async reload(): Promise<void> {
    const token = ++this.request;
    this.list.set([]);
    this.patronLinks.set([]);
    this.watchLinks.set([]);
    this.claims.set([]);
    this.claims.storedTags.set([]);
    this.rates.set([]);
    this.rates.setInherited([]);
    this.rates.setKept([]);
    this.periods.set([]);
    this.descendants.set(null);
    const sheet = this.session.sheet();
    if (!sheet) return;
    const [res, descendants] = await Promise.all([
      firstValueFrom(this.http.get<{ people: Person[]; claims: Claim[]; rates: Rate[]; periods: Period[]; patrons: PatronLink[]; watches: WatchLink[]; tags?: string[]; inheritedRates?: Rate[]; keptRates?: Rate[] }>(this.base(sheet.id))),
      firstValueFrom(this.http.get<DescendantFigures>(`/api/sheets/${encodeURIComponent(sheet.id)}/descendants`)),
    ]);
    if (token === this.request && this.session.sheet()?.id === sheet.id) {
      this.descendants.set(descendants);
      this.claims.set(res.claims);
      this.claims.storedTags.set(res.tags ?? []);
      this.rates.set(res.rates);
      this.rates.setInherited(res.inheritedRates ?? []);
      this.rates.setKept(res.keptRates ?? []);
      this.periods.set(res.periods);
      this.list.set(res.people);
      this.patronLinks.set(res.patrons ?? []);
      this.watchLinks.set(res.watches ?? []);
    }
  }

  /** Add a person with their own terms (days; blank: none). */
  async add(name: string, grade: Grade, terms: string, contact: string, tags = ''): Promise<void> {
    const { user, sheetId } = this.context();
    const person = await firstValueFrom(
      this.http.post<Person>(this.base(sheetId), { user, name, grade, terms: terms.trim() || null, contact: contact.trim() || null, tags: tags.trim() || null }),
    );
    if (this.session.sheet()?.id === sheetId) this.list.update((l) => [...l, person]);
  }

  /**
   * Quick-add a draft claim of this amount, dated the sheet's today, for the person of this name;
   * the person is created first (grade A) when the sheet has no one of that name.
   */
  async quickAdd(name: string, amount: string): Promise<number | null> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ person: Person; created: boolean; claim: Claim }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/quick-add`,
        { user, name, amount },
      ),
    );
    if (this.session.sheet()?.id !== sheetId) return null;
    if (res.created) this.list.update((l) => [...l, res.person]);
    this.claims.list.update((l) => [res.claim, ...l]);
    return res.person.id;
  }

  /**
   * Paste claims, one line each of name,amount,date,note, each added (or a matching DRAFT updated) and opened
   * for the named people; the whole paste is refused when any line fails. Returns how many lines went through.
   */
  async pasteClaims(text: string): Promise<number> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ added: number; claims: Claim[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/paste-claims`,
        { user, text },
      ),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.claims.list.update((l) => {
        const byId = new Map(res.claims.map((c) => [c.id, c]));
        const updated = l.map((c) => byId.get(c.id) ?? c);
        const known = new Set(l.map((c) => c.id));
        const added = res.claims.filter((c) => !known.has(c.id)).reverse();
        return [...added, ...updated];
      });
    }
    return res.added;
  }

  /**
   * Import people, one line each of name,grade,terms,contact (the last two may be absent or blank): a line
   * naming a person on the sheet (by name or alias) updates them as the person form edits, any other is added
   * as the form adds; every line is checked first and the whole import is refused when any fails.
   * Returns how many were added and how many updated.
   */
  async importPeople(text: string): Promise<{ added: number; updated: number }> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ added: number; updated: number; people: Person[] }>(
        `/api/sheets/${encodeURIComponent(sheetId)}/import-people`,
        { user, text },
      ),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => {
        const byId = new Map(res.people.map((p) => [p.id, p]));
        const kept = l.map((p) => byId.get(p.id) ?? p);
        const known = new Set(l.map((p) => p.id));
        return [...kept, ...res.people.filter((p) => !known.has(p.id))];
      });
    }
    return { added: res.added, updated: res.updated };
  }

  /**
   * Save an edit of the person at the version its editor loaded, recording the grade from a date
   * (blank: the sheet's today) and the person's own terms (blank: none) from a date (blank: from the beginning
   * of time, as the terms in force on other dates are kept otherwise); throws PersonConflict when it moved on.
   */
  async edit(id: number, name: string, grade: Grade, gradeFrom: string, terms: string, contact: string, version: number, tags = '', termsFrom = ''): Promise<void> {
    const { user, sheetId } = this.context();
    let person: Person;
    try {
      person = await firstValueFrom(
        this.http.put<Person>(`${this.base(sheetId)}/${id}`, {
          user,
          name,
          grade,
          version,
          gradeFrom: gradeFrom.trim() || null,
          terms: terms.trim() || null,
          contact: contact.trim() || null,
          tags: tags.trim() || null,
          termsFrom: termsFrom.trim() || null,
        }),
      );
    } catch (err: unknown) {
      const body = err instanceof HttpErrorResponse && err.status === 409 ? err.error : null;
      if (body && typeof body === 'object' && 'person' in body && 'message' in body) {
        const current = (body as { person: Person }).person;
        this.replace(sheetId, current);
        throw new PersonConflict(String((body as { message: unknown }).message), current);
      }
      throw err;
    }
    this.replace(sheetId, person);
  }

  /**
   * Give each of these people, in list order, a grade from a date (blank: the sheet's today) as the
   * person form would; the whole action is refused when any of it is. Returns how many were changed.
   */
  async bulkGrade(ids: number[], grade: Grade, from: string): Promise<number> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ changed: number; people: Person[] }>(`/api/sheets/${encodeURIComponent(sheetId)}/bulk-grade`, {
        user,
        grade,
        from: from.trim() || null,
        personIds: ids,
      }),
    );
    for (const person of res.people) this.replace(sheetId, person);
    return res.changed;
  }

  /**
   * Merge a grade into another (a steward only): everyone whose grade in force today is the merged grade is given
   * the other from the sheet's today, as the person form would. Rejects when the store refuses it. Returns how many moved.
   */
  async mergeGrade(from: Grade, into: Grade): Promise<number> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ changed: number; people: Person[] }>(`/api/sheets/${encodeURIComponent(sheetId)}/grades/merge`, {
        user,
        from,
        into,
      }),
    );
    for (const person of res.people) this.replace(sheetId, person);
    return res.changed;
  }

  /**
   * Retire each of these people, in list order, from a date (blank: the sheet's today) as the row's
   * retire would; the whole action is refused when any of it is. Returns how many were retired.
   */
  async bulkRetire(ids: number[], from: string): Promise<number> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ retired: number; people: Person[] }>(`/api/sheets/${encodeURIComponent(sheetId)}/bulk-retire`, {
        user,
        from: from.trim() || null,
        personIds: ids,
      }),
    );
    for (const person of res.people) this.replace(sheetId, person);
    return res.retired;
  }

  /**
   * Hold each of these people, in list order, from a date (blank: the sheet's today) to an optional to-date
   * (blank: without end) as the row's hold would; the whole action is refused when any of it is. Returns how many were held.
   */
  async bulkHold(ids: number[], from: string, to: string): Promise<number> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ held: number; people: Person[] }>(`/api/sheets/${encodeURIComponent(sheetId)}/bulk-hold`, {
        user,
        from: from.trim() || null,
        to: to.trim() || null,
        personIds: ids,
      }),
    );
    for (const person of res.people) this.replace(sheetId, person);
    return res.held;
  }

  /** Take a statement of the person: binds their counting claims to their figures now, or as of a date
   *  (yyyy-mm-dd) on or before the sheet's today; a blank date takes it now. */
  async statement(id: number, asOf = ''): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ person: Person; claims: Claim[] }>(`${this.base(sheetId)}/${id}/statement`, {
        user,
        asOf: asOf.trim() || null,
      }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.claims.replaceOf(id, res.claims);
      this.replace(sheetId, res.person);
    }
  }

  /** Cancel the person's last statement (a steward only): the claims it bound are live again. */
  async unstate(id: number): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ person: Person; claims: Claim[] }>(`${this.base(sheetId)}/${id}/unstate`, { user }),
    );
    if (this.session.sheet()?.id === sheetId) {
      this.claims.replaceOf(id, res.claims);
      this.replace(sheetId, res.person);
    }
  }

  /** Give the person a grade from the sheet's today, saved as the person form's save would. */
  async inlineGrade(id: number, grade: Grade): Promise<void> {
    const { user, sheetId } = this.context();
    const person = await firstValueFrom(this.http.post<Person>(`${this.base(sheetId)}/${id}/grade`, { user, grade }));
    this.replace(sheetId, person);
  }

  /** Retire the person from a date (yyyy-mm-dd); a blank date takes the sheet's today. */
  async retire(id: number, date: string): Promise<void> {
    const { user, sheetId } = this.context();
    const person = await firstValueFrom(
      this.http.post<Person>(`${this.base(sheetId)}/${id}/retire`, { user, date: date.trim() || null }),
    );
    this.replace(sheetId, person);
  }

  /** Unretire a retired person on the sheet's today; their retirement is kept as a past one. */
  async unretire(id: number): Promise<void> {
    const { user, sheetId } = this.context();
    const person = await firstValueFrom(this.http.post<Person>(`${this.base(sheetId)}/${id}/unretire`, { user }));
    this.replace(sheetId, person);
  }

  /** Add a hold on the person from a date (blank: the sheet's today) to an optional to-date (blank: without end). */
  async hold(id: number, from: string, to: string): Promise<void> {
    const { user, sheetId } = this.context();
    const person = await firstValueFrom(
      this.http.post<Person>(`${this.base(sheetId)}/${id}/hold`, {
        user,
        from: from.trim() || null,
        to: to.trim() || null,
      }),
    );
    this.replace(sheetId, person);
  }

  /** Flag the person with a reason until a date (blank: the sheet's today); rejects when the store refuses it. */
  async flag(id: number, reason: string, until: string): Promise<void> {
    const { user, sheetId } = this.context();
    const person = await firstValueFrom(
      this.http.post<Person>(`${this.base(sheetId)}/${id}/flag`, { user, reason, until: until.trim() || null }),
    );
    this.replace(sheetId, person);
  }

  /** Set the person's approver (blank: none); rejects when the store refuses it. */
  async setApprover(id: number, approver: string): Promise<void> {
    const { user, sheetId } = this.context();
    const person = await firstValueFrom(
      this.http.post<Person>(`${this.base(sheetId)}/${id}/approver`, { user, approver: approver.trim() }),
    );
    this.replace(sheetId, person);
  }

  /** Move the person one place up or down the list; rejects when the store refuses it (top up, bottom down). */
  async move(id: number, direction: 'up' | 'down'): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.post<{ people: Person[] }>(`${this.base(sheetId)}/${id}/move`, { user, direction }),
    );
    if (this.session.sheet()?.id === sheetId) this.list.set(res.people);
  }

  /** Give the person an alias; rejects when the store refuses it. */
  async addAlias(id: number, alias: string): Promise<void> {
    const { user, sheetId } = this.context();
    const person = await firstValueFrom(this.http.post<Person>(`${this.base(sheetId)}/${id}/aliases`, { user, alias }));
    this.replace(sheetId, person);
  }

  /** Name another person on the sheet as the person's patron; rejects when the store refuses it. */
  async addPatron(id: number, patronId: number): Promise<void> {
    const { user, sheetId } = this.context();
    const link = await firstValueFrom(
      this.http.post<PatronLink>(`${this.base(sheetId)}/${id}/patrons`, { user, patronId }),
    );
    if (this.session.sheet()?.id === sheetId) this.patronLinks.update((l) => [...l, link]);
  }

  /**
   * Merge the person into another (a steward only); rejects when the store refuses it. The merged person leaves
   * the list and their claims, names, patrons and pool memberships go to the other, so the sheet is read again.
   */
  async merge(id: number, intoId: number): Promise<void> {
    const { user, sheetId } = this.context();
    await firstValueFrom(this.http.post<Person>(`${this.base(sheetId)}/${id}/merge`, { user, intoId }));
    if (this.session.sheet()?.id !== sheetId) return;
    await Promise.all([this.reload(), this.pools.reload(), this.crews.reload()]);
  }

  /**
   * Undo the last merge into the person (by the steward who made it, on the sheet's today it was made); rejects when
   * the store refuses it. The merged person is back on the list with the claims and aliases that were theirs, so the
   * sheet is read again.
   */
  async mergeUndo(id: number): Promise<void> {
    const { user, sheetId } = this.context();
    await firstValueFrom(this.http.post<Person>(`${this.base(sheetId)}/${id}/merge-undo`, { user }));
    if (this.session.sheet()?.id !== sheetId) return;
    await Promise.all([this.reload(), this.pools.reload(), this.crews.reload()]);
  }

  /**
   * Transfer the person to another sheet by id (a steward only); rejects when the store refuses it. The person leaves
   * this sheet with their claims, and the links to them are dropped, so the sheet is read again.
   */
  async transfer(id: number, toSheet: string): Promise<void> {
    const { user, sheetId } = this.context();
    await firstValueFrom(this.http.post(`${this.base(sheetId)}/${id}/transfer`, { user, toSheet }));
    if (this.session.sheet()?.id !== sheetId) return;
    await Promise.all([this.reload(), this.pools.reload(), this.crews.reload()]);
  }

  /**
   * Undo the transfer that brought the person to this sheet (a steward only, on the sheet's today they arrived);
   * rejects when the store refuses it. The person goes back to the sheet they came from, so the sheet is read again.
   */
  async transferUndo(id: number): Promise<void> {
    const { user, sheetId } = this.context();
    await firstValueFrom(this.http.post(`${this.base(sheetId)}/${id}/transfer-undo`, { user }));
    if (this.session.sheet()?.id !== sheetId) return;
    await Promise.all([this.reload(), this.pools.reload(), this.crews.reload()]);
  }

  /** Start (true) or stop (false) watching the person as the signed-in user; rejects when the store refuses it. */
  async watch(id: number, watch: boolean): Promise<void> {
    const { user, sheetId } = this.context();
    const res = await firstValueFrom(
      this.http.put<{ personId: number; user: string; watched: boolean }>(`${this.base(sheetId)}/${id}/watch`, { user, watch }),
    );
    if (this.session.sheet()?.id !== sheetId) return;
    this.watchLinks.update((l) => {
      const rest = l.filter((w) => !(w.personId === res.personId && w.user === res.user));
      return res.watched ? [...rest, { personId: res.personId, user: res.user }] : rest;
    });
  }

  private replace(sheetId: string, person: Person): void {
    if (this.session.sheet()?.id === sheetId) {
      this.list.update((l) => l.map((p) => (p.id === person.id ? person : p)));
    }
  }

  private context(): { user: string; sheetId: string } {
    const user = this.session.user();
    const sheet = this.session.sheet();
    if (!user || !sheet) throw new Error('Load a sheet first.');
    return { user, sheetId: sheet.id };
  }
}
