import { Injectable, computed, inject } from '@angular/core';
import { Session } from '../../core/session';
import { Claim, ClaimsStore, LateTerms, claimDueCents, holderPartCents, countsAsOf, countsLive, isBound, isOpenStatus, isOverdue, pendingDayOf, reviewDayOf, roundsHalfUp, statusAsOf, tagsOf } from '../claims/claims-store';
import { GradesStore } from '../grades/grades-store';
import { Grade, PeopleStore, gradeOn, personTagsOf } from '../people/people-store';
import { Period, PeriodsStore } from '../periods/periods-store';
import { NA, RatesStore, fixed2 } from '../rates/rates-store';
import { SettingsStore } from '../settings/settings-store';
import { Crew, CrewsStore } from '../crews/crews-store';
import { PoolsStore } from '../pools/pools-store';

/** Every status a claim may be counted under. */
export const STATUSES = ['DRAFT', 'OPEN', 'PENDING', 'SETTLED', 'VOID', 'REVIEW'] as const;

/** The sum of the figures, leaving out the single highest and single lowest when there are three or more. */
export function trimmedSum(figures: readonly bigint[]): bigint {
  const sum = figures.reduce((a, b) => a + b, 0n);
  if (figures.length < 3) return sum;
  let lo = figures[0];
  let hi = figures[0];
  for (const f of figures) {
    if (f < lo) lo = f;
    if (f > hi) hi = f;
  }
  return sum - lo - hi;
}

/** The date (yyyy-mm-dd) the given number of days after another (before it when negative). */
export function addDays(date: string, days: number): string {
  const [y, m, d] = date.split('-').map(Number);
  // days since 1970-01-01 in the proleptic Gregorian calendar
  const toDays = (y: number, m: number, d: number) => {
    const yy = m <= 2 ? y - 1 : y;
    const era = Math.floor(yy / 400);
    const yoe = yy - era * 400;
    const doy = Math.floor((153 * (m + (m > 2 ? -3 : 9)) + 2) / 5) + d - 1;
    const doe = yoe * 365 + Math.floor(yoe / 4) - Math.floor(yoe / 100) + doy;
    return era * 146097 + doe - 719468;
  };
  let z = toDays(y, m, d) + days + 719468;
  const era = Math.floor(z / 146097);
  const doe = z - era * 146097;
  const yoe = Math.floor((doe - Math.floor(doe / 1460) + Math.floor(doe / 36524) - Math.floor(doe / 146096)) / 365);
  const doy = doe - (365 * yoe + Math.floor(yoe / 4) - Math.floor(yoe / 100));
  const mp = Math.floor((5 * doy + 2) / 153);
  const dd = doy - Math.floor((153 * mp + 2) / 5) + 1;
  const mm = mp < 10 ? mp + 3 : mp - 9;
  const yy = yoe + era * 400 + (mm <= 2 ? 1 : 0);
  const pad = (n: number, w: number) => String(n).padStart(w, '0');
  return `${pad(yy, 4)}-${pad(mm, 2)}-${pad(dd, 2)}`;
}

/** The due figures the list shows, worked out once so every panel that shows them agrees. */
@Injectable({ providedIn: 'root' })
export class DueTotals {
  private readonly session = inject(Session);
  private readonly people = inject(PeopleStore);
  private readonly grades = inject(GradesStore);
  private readonly claims = inject(ClaimsStore);
  private readonly rates = inject(RatesStore);
  private readonly periods = inject(PeriodsStore);
  private readonly settings = inject(SettingsStore);
  private readonly crews = inject(CrewsStore);
  private readonly pools = inject(PoolsStore);

  /** The sheet's today and late percent: what a late charge follows; and how each claim rounds. */
  readonly late = computed<LateTerms>(() => {
    this.settings.history();
    const today = this.session.today();
    const policy = this.settings.policyDate();
    const byPerson = this.claims.byPerson();
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    return {
      today,
      latePct: (date) => this.settings.lateHundredthsOn(date),
      overdueFrom: (c) => {
        const person = persons.get(c.personId);
        const grace = person ? this.settings.graceDaysOn(gradeOn(person, c.date), c.date) : 0;
        return grace ? addDays(c.dueBy, grace) : c.dueBy;
      },
      halfUp: (c) => roundsHalfUp(c, byPerson.get(c.personId) ?? [], policy, today, (d) => this.settings.roundingOn(d)),
    };
  });

  /**
   * Each person's due-total in cents: the sum of the rounded figures of their claims that count, a
   * open claims dated within a hold of their person left out unless bound (a settled claim's frozen figure, else the figure a statement
   * bound it to, otherwise its live due; a claim with no figure is skipped). Absent (n/a) when the grade has no rate today, unless a
   * settled or stated claim, or one priced under another grade in force on its date, keeps a figure.
   */
  readonly dueCents = computed(() => {
    const map = new Map<number, bigint>();
    const latest = this.latestDates();
    for (const [id, total] of this.rawDueCents()) {
      // the cap in force on the date of the person's latest claim that counts (none without one)
      const date = latest.get(id);
      const cap = date === undefined ? null : this.settings.capCentsOn(date);
      // the cap covers the due-total and the cut total together: the due-total is held to the cap less the cut total, not below 0
      let room = cap === null ? null : cap - this.pools.cutCentsOf(id);
      if (room !== null && room < 0n) room = 0n;
      map.set(id, room !== null && total > room ? room : total);
    }
    return map;
  });

  /** Per grade: the due-totals in cents of the people on it today (retired people left out, n/a skipped) added up. */
  readonly gradeDueCents = computed(() => {
    const today = this.session.today() ?? '';
    const due = this.dueCents();
    const sums = new Map<Grade, bigint>(this.grades.codes().map((g) => [g, 0n]));
    for (const p of this.people.people()) {
      if (p.retired) continue;
      const g = gradeOn(p, today);
      sums.set(g, (sums.get(g) ?? 0n) + (due.get(p.id) ?? 0n));
    }
    return sums;
  });

  /** Each person's latest date (yyyy-mm-dd) of a claim of theirs that counts, by person id; absent for none. */
  readonly latestDates = computed(() => {
    const map = new Map<number, string>();
    const held = this.claims.held();
    const today = this.session.today();
    for (const [id, list] of this.claims.byPerson()) {
      for (const c of list) {
        if (!countsLive(c, held, today)) continue;
        const was = map.get(id);
        if (was === undefined || c.date > was) map.set(id, c.date);
      }
    }
    return map;
  });

  /** Each person's excess in cents: how far the sum of their figures is above the cap less their cut total (0 otherwise, and for n/a). */
  readonly excessCents = computed(() => {
    const map = new Map<number, bigint>();
    const capped = this.dueCents();
    for (const [id, total] of this.rawDueCents()) map.set(id, total - (capped.get(id) ?? total));
    return map;
  });

  /** Each person's due-total in cents before the cap: as dueCents, uncapped. */
  private readonly rawDueCents = computed(() => {
    const map = new Map<number, bigint>();
    for (const [id, split] of this.splitCents()) if (split.counted) map.set(id, split.settled + split.open);
    return map;
  });

  /**
   * Each person's due in cents of the claims that count toward their due-total, split into their settled
   * claims (at their frozen figures) and their open and pending ones; `counted` is false when the
   * due-total is n/a. The two add up to the due-total before the cap. `scored` is the part of `settled`
   * from claims that correct nothing (what the score counts).
   */
  readonly splitCents = computed(() => {
    const map = new Map<number, { settled: bigint; scored: bigint; open: bigint; counted: boolean }>();
    const rates = this.rates.byGrade();
    const byPerson = this.claims.byPerson();
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    // each holder's parts of the claims shared with them that count, by the claim's status
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    const parts = new Map<number, { settled: bigint; scored: bigint; open: bigint }>();
    // each shared claim's parts held by others, added up, by claim id
    const heldOf = new Map<number, bigint>();
    for (const c of this.claims.claims()) {
      if (!c.shares?.length || !countsLive(c, held, this.session.today())) continue;
      if (!persons.has(c.personId)) continue;
      const shared = new Map<number, bigint>();
      for (const s of c.shares) {
        const holder = persons.get(s.personId);
        const rate = holder ? this.rates.rateOn(gradeOn(holder, c.date), c.date, c) : null;
        // a holder whose grade has no rate holds 0.00 of it
        const part = holderPartCents(c, s.share, rate, late.halfUp(c));
        if (part === null) continue;
        shared.set(s.personId, (shared.get(s.personId) ?? 0n) + part);
        heldOf.set(c.id, (heldOf.get(c.id) ?? 0n) + part);
      }
      for (const [personId, part] of shared) {
        let b = parts.get(personId);
        if (!b) parts.set(personId, (b = { settled: 0n, scored: 0n, open: 0n }));
        if (c.status === 'SETTLED') {
          b.settled += part;
          if (!c.corrects) b.scored += part;
        } else b.open += part;
      }
    }
    for (const p of this.people.people()) {
      const sheetToday = this.session.today() ?? '';
      const today = gradeOn(p, sheetToday);
      const holderParts = parts.get(p.id);
      let settled = holderParts?.settled ?? 0n;
      let scored = holderParts?.scored ?? 0n;
      let open = holderParts?.open ?? 0n;
      let frozen = holderParts !== undefined;
      for (const c of byPerson.get(p.id) ?? []) {
        if (!countsLive(c, held, this.session.today())) continue;
        if (c.settledDue !== null || (isBound(c) && c.statedDue !== null)) frozen = true;
        const grade = gradeOn(p, c.date);
        const full = claimDueCents(c, this.rates.rateOn(grade, c.date, c), floor(c.date), late);
        // the claim's own person counts its due less the parts of those holding a share of it
        const due = full === null ? null : full - (heldOf.get(c.id) ?? 0n);
        if (due !== null) {
          if (c.status === 'SETTLED') {
            settled += due;
            if (!c.corrects) scored += due;
          } else open += due;
        }
        // a claim priced under another grade, the one in force on its date, keeps its figure
        if (due !== null && grade !== today) frozen = true;
        // a claim priced by a rate in force on its date, on or before today, keeps its figure after that rate ends
        if (due !== null && c.date <= sheetToday) frozen = true;
      }
      map.set(p.id, { settled, scored, open, counted: rates.has(today) || frozen });
    }
    return map;
  });

  /**
   * Per tag ever used on the sheet, sorted: the due in cents of the claims that count which carry it (as
   * each person's due-total counts them; a claim with no figure, or of a person whose due-total is n/a,
   * adds nothing). A claim counts for a tag when it or its person carries it, once; a claim with several
   * tags counts in each.
   */
  readonly byTag = computed(() => {
    const cents = new Map<string, bigint>(this.claims.tags().map((t) => [t, 0n]));
    for (const p of this.people.people()) for (const t of personTagsOf(p)) if (!cents.has(t)) cents.set(t, 0n);
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    const split = this.splitCents();
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    for (const c of this.claims.claims()) {
      const person = persons.get(c.personId);
      const tags = new Set([...tagsOf(c), ...(person ? personTagsOf(person) : [])]);
      if (!tags.size || !countsLive(c, held, late.today)) continue;
      if (!person || !split.get(person.id)?.counted) continue;
      const due = claimDueCents(c, this.rates.rateOn(gradeOn(person, c.date), c.date, c), floor(c.date), late);
      if (due === null) continue;
      for (const t of tags) cents.set(t, (cents.get(t) ?? 0n) + due);
    }
    return [...cents.keys()].sort().map((tag) => ({ tag, due: fixed2(cents.get(tag)!) }));
  });

  /**
   * Per policy version (the one in force on a claim's date; 0 before any): the due in cents of the
   * claims of that version that count (as each person's due-total counts them; a claim with no figure,
   * or of a person whose due-total is n/a, adds nothing).
   */
  readonly byPolicyVersion = computed(() => {
    const cents = new Map<number, bigint>();
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    const split = this.splitCents();
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    for (const c of this.claims.claims()) {
      if (!countsLive(c, held, late.today)) continue;
      const person = persons.get(c.personId);
      if (!person || !split.get(person.id)?.counted) continue;
      const due = claimDueCents(c, this.rates.rateOn(gradeOn(person, c.date), c.date, c), floor(c.date), late);
      if (due === null) continue;
      const v = this.settings.policyVersionOn(c.date);
      cents.set(v, (cents.get(v) ?? 0n) + due);
    }
    return cents;
  });

  /**
   * Per calendar month (yyyy-mm) any claim on the sheet is dated in, sorted: the due in cents of the
   * claims dated in it that count (as each person's due-total counts them; a claim with no figure, or of
   * a person whose due-total is n/a, adds nothing).
   */
  readonly byMonth = computed(() => {
    const cents = new Map<string, bigint>();
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    const split = this.splitCents();
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    for (const c of this.claims.claims()) {
      const month = c.date.slice(0, 7);
      if (!cents.has(month)) cents.set(month, 0n);
      if (!countsLive(c, held, late.today)) continue;
      const person = persons.get(c.personId);
      if (!person || !split.get(person.id)?.counted) continue;
      const due = claimDueCents(c, this.rates.rateOn(gradeOn(person, c.date), c.date, c), floor(c.date), late);
      if (due === null) continue;
      cents.set(month, cents.get(month)! + due);
    }
    return [...cents.keys()].sort().map((month) => ({ month, due: fixed2(cents.get(month)!) }));
  });

  /** Each person's settled-total in cents. */
  readonly settledCents = computed(() => [...this.splitCents().values()].map((s) => s.settled));

  /** Each person's open-total in cents. */
  readonly openCents = computed(() => [...this.splitCents().values()].map((s) => s.open));

  /** Each person's cut total in cents (0 for one with no cut). */
  readonly cutCents = computed(() => this.people.people().map((p) => this.pools.cutCentsOf(p.id)));

  /** Everyone's settled-total added up; with three or more the single highest and single lowest are left out. */
  readonly settledTotal = computed(() => fixed2(trimmedSum(this.settledCents())));

  /** Everyone's open-total added up; with three or more the single highest and single lowest are left out. */
  readonly openTotal = computed(() => fixed2(trimmedSum(this.openCents())));

  /** Everyone's cut total added up; with three or more the single highest and single lowest are left out. */
  readonly cutTotal = computed(() => fixed2(trimmedSum(this.cutCents())));

  /**
   * Everyone's due-total added up, skipping those that are n/a: the sheet's due-total. With three or
   * more figures the single highest and single lowest are left out.
   */
  readonly dueTotal = computed(() => fixed2(trimmedSum([...this.dueCents().values()])));

  /**
   * Each person's overdue claims that count (open and not dated within a hold unless bound, due-by before the sheet's
   * today): how many, and the sum in cents of their rounded figures (a claim with no figure adds nothing).
   */
  readonly overdue = computed(() => {
    const map = new Map<number, { count: number; cents: bigint }>();
    const byPerson = this.claims.byPerson();
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    const { today } = late;
    for (const p of this.people.people()) {
      let count = 0;
      let cents = 0n;
      for (const c of byPerson.get(p.id) ?? []) {
        if (!countsLive(c, held, today) || !isOverdue(c, today, late.overdueFrom(c))) continue;
        count++;
        const figure = claimDueCents(c, this.rates.rateOn(gradeOn(p, c.date), c.date, c), floor(c.date), late);
        if (figure !== null) cents += figure;
      }
      map.set(p.id, { count, cents });
    }
    return map;
  });

  /**
   * Each person's due in cents of their open and pending claims that count, split by the claim's age on the
   * sheet's today (days from its date): 0 to 30, 31 to 60, 61 or more; one dated after today is 0 to 30.
   * A claim with no figure adds nothing.
   */
  readonly aged = computed(() => {
    const map = new Map<number, { d30: bigint; d60: bigint; d61: bigint }>();
    const byPerson = this.claims.byPerson();
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    const { today } = late;
    const since30 = today ? addDays(today, -30) : '';
    const since60 = today ? addDays(today, -60) : '';
    for (const p of this.people.people()) {
      const b = { d30: 0n, d60: 0n, d61: 0n };
      for (const c of byPerson.get(p.id) ?? []) {
        if (!isOpenStatus(c.status) || !countsLive(c, held, today)) continue;
        const figure = claimDueCents(c, this.rates.rateOn(gradeOn(p, c.date), c.date, c), floor(c.date), late);
        if (figure === null) continue;
        if (!today || c.date >= since30) b.d30 += figure;
        else if (c.date >= since60) b.d60 += figure;
        else b.d61 += figure;
      }
      map.set(p.id, b);
    }
    return map;
  });

  /** Everyone's age buckets added up (not trimmed): the sheet's due by age, 0–30, 31–60 and 61+ days. */
  readonly agedTotals = computed(() => {
    let d30 = 0n;
    let d60 = 0n;
    let d61 = 0n;
    for (const b of this.aged().values()) {
      d30 += b.d30;
      d60 += b.d60;
      d61 += b.d61;
    }
    return { d30: fixed2(d30), d60: fixed2(d60), d61: fixed2(d61) };
  });

  /**
   * The sheet's overdue count and overdue-total, over everyone on it (the total trimmed of the single
   * highest and lowest person's figure when there are three or more people).
   */
  readonly overdueTotals = computed(() => {
    let count = 0;
    const figures: bigint[] = [];
    for (const o of this.overdue().values()) {
      count += o.count;
      figures.push(o.cents);
    }
    return { count, total: fixed2(trimmedSum(figures)) };
  });

  /**
   * Who is active: someone with an open or pending claim that counts (not deferred, not dated within a
   * hold unless bound) dated within the 30 days up to and including the sheet's today.
   */
  readonly active = computed(() => {
    const set = new Set<number>();
    const today = this.session.today();
    if (!today) return set;
    const since = addDays(today, -29);
    const held = this.claims.held();
    for (const c of this.claims.claims()) {
      if (!isOpenStatus(c.status) || !countsLive(c, held, today)) continue;
      if (c.date >= since && c.date <= today) set.add(c.personId);
    }
    return set;
  });

  /**
   * The signed-in user's own figures: the due-total and overdue-total of the person on the sheet whose
   * name or an alias is the user's name (as names are compared: trimmed, without regard to case); null
   * when there is no such person.
   */
  /** The people on the sheet carrying the signed-in user's name (as their name or an alias). */
  private readonly myPeople = computed(() => {
    const user = this.session.user()?.trim().toLowerCase();
    if (!user) return [];
    const aliases = this.people.aliases();
    const same = (n: string) => n.trim().toLowerCase() === user;
    return this.people.people().filter((p) => same(p.name) || (aliases.get(p.id) ?? []).some(same));
  });

  readonly mine = computed<{ due: string; overdue: string } | null>(() => {
    const person = this.myPeople()[0];
    if (!person) return null;
    const due = this.dueCents().get(person.id);
    return {
      due: due === undefined ? NA : fixed2(due),
      overdue: fixed2(this.overdue().get(person.id)?.cents ?? 0n),
    };
  });

  /** A crew's due-total in cents: its lead's and members' due-totals added up, skipping those that are n/a. */
  crewDueCents(crew: Crew): bigint {
    const due = this.dueCents();
    let sum = 0n;
    for (const id of [crew.leadId, ...crew.members.map((m) => m.personId)]) {
      if (id !== null) sum += due.get(id) ?? 0n;
    }
    return sum;
  }

  /**
   * The signed-in user's crew total: the due-totals of the crews led by a person with the user's
   * name, added up; null when no such person leads a crew.
   */
  readonly myCrewDue = computed<string | null>(() => {
    const mine = new Set(this.myPeople().map((p) => p.id));
    const led = this.crews.crews().filter((c) => c.leadId !== null && mine.has(c.leadId));
    if (led.length === 0) return null;
    return fixed2(led.reduce((sum, c) => sum + this.crewDueCents(c), 0n));
  });

  /**
   * The signed-in user's watched total: the due-totals of the people they watch on the sheet, added up,
   * skipping those that are n/a (0.00 when watching no one).
   */
  readonly watchedDue = computed(() => {
    const due = this.dueCents();
    let sum = 0n;
    for (const id of this.people.watched()) sum += due.get(id) ?? 0n;
    return fixed2(sum);
  });

  /** Per status: how many claims on the sheet have it. */
  /**
   * Whether a claim is late in review: it is in REVIEW and the sheet's today it went there, plus the
   * sheet's review SLA days, is before the sheet's today (never late when no SLA is set).
   */
  readonly reviewLate = computed(() => {
    const today = this.session.today();
    const sla = this.settings.reviewSla().trim();
    const days = /^\d+$/.test(sla) ? Number(sla) : null;
    return (claim: Claim): boolean => {
      if (today === null || days === null) return false;
      const day = reviewDayOf(claim);
      return day !== null && addDays(day, days) < today;
    };
  });

  /** How many claims on the sheet are late in review. */
  readonly reviewLateCount = computed(() => {
    const late = this.reviewLate();
    return this.claims.claims().filter((c) => late(c)).length;
  });

  /**
   * Whether a claim is late pending: it is PENDING and the sheet's today it last went there, plus the
   * sheet's pending SLA days, is before the sheet's today (never late when no SLA is set).
   */
  readonly pendingLate = computed(() => {
    const today = this.session.today();
    const sla = this.settings.pendingSla().trim();
    const days = /^\d+$/.test(sla) ? Number(sla) : null;
    return (claim: Claim): boolean => {
      if (today === null || days === null) return false;
      const day = pendingDayOf(claim);
      return day !== null && addDays(day, days) < today;
    };
  });

  /** How many claims on the sheet are late pending. */
  readonly pendingLateCount = computed(() => {
    const late = this.pendingLate();
    return this.claims.claims().filter((c) => late(c)).length;
  });

  readonly byStatus = computed(() => {
    const counts = new Map<string, number>(STATUSES.map((s) => [s, 0]));
    for (const c of this.claims.claims()) counts.set(c.status, (counts.get(c.status) ?? 0) + 1);
    return STATUSES.map((status) => ({ status, count: counts.get(status) ?? 0 }));
  });

  /**
   * Each period's live due-total per person in cents (period id → person id → cents): the figures of
   * the person's claims whose due-by falls in it that count by the status each had at the end of the
   * period's last day (at its due now; one added after then not at all), leaving out open claims dated within a hold
   * of their person (a claim with no figure is skipped).
   */
  readonly periodPersonDue = computed(() => {
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    const totals = new Map<number, Map<number, bigint>>();
    for (const c of this.claims.claims()) {
      const period = this.periods.periodOf(c.dueBy);
      if (!period || !countsAsOf(c, period.to, held, late.today)) continue;
      const person = persons.get(c.personId);
      if (person === undefined) continue;
      const figure = claimDueCents(c, this.rates.rateOn(gradeOn(person, c.date), c.date, c), floor(c.date), late);
      if (figure === null) continue;
      let byPerson = totals.get(period.id);
      if (!byPerson) totals.set(period.id, (byPerson = new Map()));
      byPerson.set(c.personId, (byPerson.get(c.personId) ?? 0n) + figure);
    }
    return totals;
  });

  /**
   * Each period's classic due-total per person in cents (period id → person id → cents): the figures of
   * the person's claims whose due-by falls in it that count by the status each has now (OPEN, PENDING and
   * SETTLED; open claims dated within a hold of their person left out unless bound; a claim with no figure
   * is skipped).
   */
  readonly classicPeriodPersonDue = computed(() => {
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    const totals = new Map<number, Map<number, bigint>>();
    for (const c of this.claims.claims()) {
      const period = this.periods.periodOf(c.dueBy);
      if (!period || !countsLive(c, held, late.today)) continue;
      const person = persons.get(c.personId);
      if (person === undefined) continue;
      const figure = claimDueCents(c, this.rates.rateOn(gradeOn(person, c.date), c.date, c), floor(c.date), late);
      if (figure === null) continue;
      let byPerson = totals.get(period.id);
      if (!byPerson) totals.set(period.id, (byPerson = new Map()));
      byPerson.set(c.personId, (byPerson.get(c.personId) ?? 0n) + figure);
    }
    return totals;
  });

  /** A period's classic due-total in cents: the figure fixed when it closed, else its claims counted by their status now. */
  classicPeriodCents(period: Period): bigint {
    if (period.closed) return this.periodCents(period);
    let cents = 0n;
    for (const p of this.people.people()) cents += this.classicPeriodPersonDue().get(period.id)?.get(p.id) ?? 0n;
    return cents;
  }

  /** Everyone's due-total added up, skipping those that are n/a, with no trimming: the classic sheet due-total. */
  readonly classicDueTotal = computed(() => fixed2([...this.dueCents().values()].reduce((a, b) => a + b, 0n)));

  /** A person's due-total for a period in cents: fixed when it closed (0 for one added later), else live. */
  private personPeriodCents(period: Period, personId: number): bigint {
    if (period.closed) {
      const fixed = period.personTotals?.[String(personId)];
      return fixed ? BigInt(fixed.replace('.', '')) : 0n;
    }
    return this.periodPersonDue().get(period.id)?.get(personId) ?? 0n;
  }

  /**
   * Each period's carried figure per person in cents (period id → person id → cents): the figures of the
   * person's claims that count whose due-by falls in a period ending before this one starts and that were
   * still OPEN or PENDING at the end of this period's last day, by the status log (as the period figures
   * count; a claim with no figure is skipped).
   */
  readonly carriedPersonDue = computed(() => {
    const persons = new Map(this.people.people().map((p) => [p.id, p]));
    const held = this.claims.held();
    const floor = (date: string) => this.settings.floorCentsOn(date);
    const late = this.late();
    const periods = this.periods.periods();
    const totals = new Map<number, Map<number, bigint>>();
    for (const c of this.claims.claims()) {
      const own = this.periods.periodOf(c.dueBy);
      if (!own) continue;
      const person = persons.get(c.personId);
      if (person === undefined) continue;
      let figure: bigint | null | undefined;
      for (const period of periods) {
        if (!(own.to < period.from)) continue;
        const status = statusAsOf(c, period.to);
        if (status === null || !isOpenStatus(status) || !countsAsOf(c, period.to, held, late.today)) continue;
        if (figure === undefined) {
          figure = claimDueCents(c, this.rates.rateOn(gradeOn(person, c.date), c.date, c), floor(c.date), late);
        }
        if (figure === null) break;
        let byPerson = totals.get(period.id);
        if (!byPerson) totals.set(period.id, (byPerson = new Map()));
        byPerson.set(c.personId, (byPerson.get(c.personId) ?? 0n) + figure);
      }
    }
    return totals;
  });

  /**
   * A person's carried figure for a period with two decimals (0.00 when nothing is carried): fixed when it
   * closed or soft-closed (0.00 for one added later), else live.
   */
  personPeriodCarried(period: Period, personId: number): string {
    if (period.closed) return period.personCarried?.[String(personId)] ?? '0.00';
    const opening = period.personOpening?.[String(personId)];
    const openingCents = opening ? BigInt(opening.replace('.', '')) : 0n;
    return fixed2((this.carriedPersonDue().get(period.id)?.get(personId) ?? 0n) + openingCents);
  }

  /** A person's due-total for a period with two decimals. */
  personPeriodTotal(period: Period, personId: number): string {
    return fixed2(this.personPeriodCents(period, personId));
  }

  /** A period's due-total as listed: the sum of the people's figures for it. */
  periodTotal(period: Period): string {
    return fixed2(this.periodCents(period));
  }

  /** A period's due-total in cents: its people's due in it added up. */
  periodCents(period: Period): bigint {
    let cents = 0n;
    for (const p of this.people.people()) cents += this.personPeriodCents(period, p.id);
    return cents;
  }
}
