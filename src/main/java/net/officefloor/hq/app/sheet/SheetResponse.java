package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.person.Patron;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.statement.Statement;

/** The sheet: its today, its people (each with their claims), claimedTotal (everyone's claimed
 *  added up), rates (each grade's rate in force on the sheet's today as a percent with two
 *  decimals; a grade with none in force is absent), dueTotal (everyone's due-total added up,
 *  skipping those that are n/a, leaving out the single highest and lowest when three or more remain), rateRows (every rate set, by grade then from-date) and periods
 *  (the sheet's periods by from-date, each with its due-total: the due figures of the claims that
 *  count by the status each had at the end of the period's last day, per its status log (deferred claims do not) whose due-by falls in it, each at its due shown now, skipping n/a),
 *  clerkLimit (two decimals; "" when there is no limit; like the floor, terms, late percent, grade
 *  terms and cap, the value in force on the sheet's today) roles (the roles assigned, by user name) and
 *  floor (two decimals: the least a claim's live due may be), terms (days: a claim's due-by is its
 *  date plus them), overdueCount and overdueTotal (everyone's added up; the
 *  overdueTotal leaves out the single highest and lowest person's figure when there are three or more), latePct (two decimals: an overdue claim's
 *  due gains it of its figure for every full 30 days it is overdue), policyDate (yyyy-MM-dd, "" when blank: the
 *  sheet's today is in force), periodNumberingFrom (yyyy-MM-dd, "" when off), gradeTerms (each grade's own terms in days, ""
 *  when it has none and uses the sheet's terms), cap (two decimals, "" when none: each person's due-total
 *  is at most it, and every sum of due-totals uses the capped figure), proofThreshold (two decimals, "" when none,
 *  the value in force on the sheet's today), perms (the permission matrix: each action's roles, comma
 *  separated, "" when blank and the standing rule applies), graceDays (whole days, "" when off), archived (yes/no), noteThreshold (two decimals, "" when none, the value in force on the sheet's today), entryDate (yyyy-MM-dd, "" when off), watched (the ids of the people the signed-in user watches), holidays (the sheet's holidays, yyyy-MM-dd, earliest first), settledTotal and openTotal (everyone's settled- and open-totals added up, leaving out the single highest and lowest person's figure when there are three or more), gradeGrace (each grade's grace days in force on the sheet's today, "" when none), tagTotals (for every tag ever used on the sheet, sorted: the due of the claims that count carrying it, skipping n/a, two decimals; a claim counts under each of its tags), gradeProof (each grade's own proof threshold in force on the sheet's today, two decimals, "" when none), voidReasons (the sheet's list of void reasons, sorted, each with the count of VOID claims voided with it), lastBatch (the number of the sheet's last bulk-settle batch, "" when none), templates (the sheet's claim templates, sorted by name), pools (the sheet's pools in the order added, each with its total share and balanced, see {@link PoolRow}), pot (two decimals, "" when none), alertThreshold (two decimals, "" when off), parent (the parent sheet's id, "" when none), clashing (the ids of its people whose name or an alias another sheet of its tree uses, see {@link #withClashing}), monthTotals (for every calendar month, yyyy-MM, any claim on the sheet is dated in, earliest first: the due of the claims dated in it that count, skipping n/a, two decimals), rounding (the rounding mode in force on the sheet's today, half-up or half-even, "" when none), escalateAfter (the escalation gap in whole days, "" when off), proofKinds (the proof kinds, comma separated, "" when none), defaultGrade (the default grade, "" when blank, A), gradeClerkLimit (each grade's own clerk limit in force on the sheet's today, two decimals, "" when none), aged0to30, aged31to60 and aged61 (everyone's age buckets simply added up, not trimmed), scoreMid and scoreHigh (the score thresholds, whole numbers, "" when blank), scoreLog (the score log switch, "on" or "" when off), pendingSla (the pending SLA in whole days, "" when none), policyVersion (the number of the current policy version: how many policy versions have been made, see {@link Sheet#getPolicyVersion}), policyLines (the policy versions, oldest first, see {@link #policyLines}), policyRows (the policy versions as export rows, see {@link #policyRows}). Each person shows their
 *  patrons and backing (see {@link PersonResponse#withPatrons}). */
public record SheetResponse(String id, String today, List<PersonResponse> people, String claimedTotal,
        Map<String, String> rates, String dueTotal, List<RateRow> rateRows, List<PeriodRow> periods,
        String clerkLimit, List<RoleRow> roles, String floor, int terms, int overdueCount, String overdueTotal, String latePct,
        String policyDate, String periodNumberingFrom, Map<String, String> gradeTerms,
        String cap, String proofThreshold, Map<String, String> perms, String graceDays, List<Long> watched,
        List<DelegationRow> delegations, String archived, String noteThreshold, String entryDate, String settledTotal, String openTotal,
        List<String> holidays, Map<String, String> gradeGrace, Map<String, String> tagTotals,
        List<VoidReasonRow> voidReasons, Map<String, String> gradeProof, Map<String, String> monthTotals,
        String lastBatch, List<TemplateRow> templates, List<PoolRow> pools, String pot, String parent,
        List<Long> clashing, List<PlanRow> plans, String fiscalStartMonth, String alertThreshold, String rounding,
        String classicDueTotal, String reviewThreshold, String escalateAfter, List<CrewRow> crews,
        Map<String, String> rateCalendar, String reviewSla, String proofKinds, List<String> notes, String defaultGrade,
        Map<String, String> gradeClerkLimit, String aged0to30, String aged31to60, String aged61,
        String scoreMid, String scoreHigh, String scoreLog, String maxOpen,
        List<String> retiredGrades, List<String> grades, String pendingSla, String policyVersion,
        List<String> policyLines, List<List<String>> policyRows) {

    /** A person's plan: its id (its place in the order plans were added), the person's id, amount (two
     *  decimals), start, every (days; 0 for a monthly plan), end, how many claims it has made so far and
     *  the day of the month a monthly plan runs on (null for a plan every N days), and its next dates: the
     *  first five plan dates after the sheet's today, on or before its end, leaving out those skipped by a
     *  pause; whether it is paused now; and its amount changes, oldest first, as "<date> amount=<amount>"; and the descendant sheet
 *  it makes its claims on ("" for this sheet). */
    public record PlanRow(int id, long personId, String amount, String start, int every, String end, int generated,
            Integer day, List<String> nextDates, boolean paused, List<String> changes, String sheet) {
    }

    /** The sheet with the ids of the people the signed-in user watches. */
    public SheetResponse withWatched(List<Long> ids) {
        return new SheetResponse(id, today, people, claimedTotal, rates, dueTotal, rateRows, periods, clerkLimit, roles,
                floor, terms, overdueCount, overdueTotal, latePct, policyDate, periodNumberingFrom, gradeTerms, cap,
                proofThreshold, perms, graceDays, ids, delegations, archived, noteThreshold, entryDate, settledTotal, openTotal, holidays, gradeGrace, tagTotals, voidReasons, gradeProof, monthTotals, lastBatch, templates, pools, pot, parent, clashing, plans, fiscalStartMonth, alertThreshold, rounding, classicDueTotal, reviewThreshold, escalateAfter, crews, rateCalendar, reviewSla, proofKinds, notes, defaultGrade, gradeClerkLimit, aged0to30, aged31to60, aged61, scoreMid, scoreHigh, scoreLog, maxOpen, retiredGrades, grades, pendingSla, policyVersion, policyLines, policyRows);
    }

    /** The sheet with the ids of its people whose name or an alias is used on another sheet of its tree
     *  (see {@link net.officefloor.hq.app.person.SheetTree}). */
    public SheetResponse withClashing(List<Long> ids) {
        return new SheetResponse(id, today, people, claimedTotal, rates, dueTotal, rateRows, periods, clerkLimit, roles,
                floor, terms, overdueCount, overdueTotal, latePct, policyDate, periodNumberingFrom, gradeTerms, cap,
                proofThreshold, perms, graceDays, watched, delegations, archived, noteThreshold, entryDate, settledTotal, openTotal, holidays, gradeGrace, tagTotals, voidReasons, gradeProof, monthTotals, lastBatch, templates, pools, pot, parent, ids, plans, fiscalStartMonth, alertThreshold, rounding, classicDueTotal, reviewThreshold, escalateAfter, crews, rateCalendar, reviewSla, proofKinds, notes, defaultGrade, gradeClerkLimit, aged0to30, aged31to60, aged61, scoreMid, scoreHigh, scoreLog, maxOpen, retiredGrades, grades, pendingSla, policyVersion, policyLines, policyRows);
    }

    /** The sheet showing {@code shownToday} as its today (a preview keeps the sheet's real today on show). */
    public SheetResponse withToday(String shownToday) {
        return new SheetResponse(id, shownToday, people, claimedTotal, rates, dueTotal, rateRows, periods, clerkLimit, roles,
                floor, terms, overdueCount, overdueTotal, latePct, policyDate, periodNumberingFrom, gradeTerms, cap,
                proofThreshold, perms, graceDays, watched, delegations, archived, noteThreshold, entryDate, settledTotal, openTotal, holidays, gradeGrace, tagTotals, voidReasons, gradeProof, monthTotals, lastBatch, templates, pools, pot, parent, clashing, plans, fiscalStartMonth, alertThreshold, rounding, classicDueTotal, reviewThreshold, escalateAfter, crews, rateCalendar, reviewSla, proofKinds, notes, defaultGrade, gradeClerkLimit, aged0to30, aged31to60, aged61, scoreMid, scoreHigh, scoreLog, maxOpen, retiredGrades, grades, pendingSla, policyVersion, policyLines, policyRows);
    }

    /** The sheet with the notes {@code sheet} holds that were added while its today was on or before
     *  {@code asOf} (every note when null), newest first. */
    public SheetResponse withNotesOf(Sheet sheet, LocalDate asOf) {
        return new SheetResponse(id, today, people, claimedTotal, rates, dueTotal, rateRows, periods, clerkLimit, roles,
                floor, terms, overdueCount, overdueTotal, latePct, policyDate, periodNumberingFrom, gradeTerms, cap,
                proofThreshold, perms, graceDays, watched, delegations, archived, noteThreshold, entryDate, settledTotal, openTotal, holidays, gradeGrace, tagTotals, voidReasons, gradeProof, monthTotals, lastBatch, templates, pools, pot, parent, clashing, plans, fiscalStartMonth, alertThreshold, rounding, classicDueTotal, reviewThreshold, escalateAfter, crews, rateCalendar, reviewSla, proofKinds, notesOf(sheet, asOf), defaultGrade, gradeClerkLimit, aged0to30, aged31to60, aged61, scoreMid, scoreHigh, scoreLog, maxOpen, retiredGrades, grades, pendingSla, policyVersion, policyLines, policyRows);
    }

    /** The sheet's notes, newest first, as "<sheet's today when added> <user>: <text>": those added while
     *  its today was on or before {@code asOf}, or all of them when it is null. */
    static List<String> notesOf(Sheet sheet, LocalDate asOf) {
        List<SheetNote> all = sheet.getNotes();
        java.util.ArrayList<String> lines = new java.util.ArrayList<>();
        for (int i = all.size() - 1; i >= 0; i--) {
            SheetNote n = all.get(i);
            if (asOf == null || !n.getAddedOn().isAfter(asOf)) {
                lines.add(n.line());
            }
        }
        return lines;
    }

    /** The sheet with its delegations, in the order they were made. */
    public SheetResponse withDelegations(List<DelegationRow> rows) {
        return new SheetResponse(id, today, people, claimedTotal, rates, dueTotal, rateRows, periods, clerkLimit, roles,
                floor, terms, overdueCount, overdueTotal, latePct, policyDate, periodNumberingFrom, gradeTerms, cap,
                proofThreshold, perms, graceDays, watched, rows, archived, noteThreshold, entryDate, settledTotal, openTotal, holidays, gradeGrace, tagTotals, voidReasons, gradeProof, monthTotals, lastBatch, templates, pools, pot, parent, clashing, plans, fiscalStartMonth, alertThreshold, rounding, classicDueTotal, reviewThreshold, escalateAfter, crews, rateCalendar, reviewSla, proofKinds, notes, defaultGrade, gradeClerkLimit, aged0to30, aged31to60, aged61, scoreMid, scoreHigh, scoreLog, maxOpen, retiredGrades, grades, pendingSla, policyVersion, policyLines, policyRows);
    }

    /** The sheet with the people {@code user} watches and the sheet's delegations. */
    public SheetResponse forUser(String user, net.officefloor.hq.app.person.PersonWatchRepository watches,
            net.officefloor.hq.app.setting.DelegationRepository delegations) {
        return withWatchesOf(user, watches).withDelegations(delegations.findBySheetIdOrderByIdAsc(id).stream()
                .map(d -> new DelegationRow(d.getId(), d.getDelegator(), d.getUser(), d.getFromDate().toString(),
                        d.getToDate().toString()))
                .toList());
    }

    /** The sheet with the people {@code user} watches among {@code watches} and the delegations given
     *  (in the order they were made): for a sheet as it stood on a past day. */
    public SheetResponse forUser(String user, List<net.officefloor.hq.app.person.PersonWatch> watches,
            List<net.officefloor.hq.app.setting.Delegation> delegations) {
        return withWatched(watches.stream().filter(w -> user.equals(w.getUser()))
                .map(net.officefloor.hq.app.person.PersonWatch::getPersonId).sorted().toList())
                .withDelegations(delegations.stream()
                        .map(d -> new DelegationRow(d.getId(), d.getDelegator(), d.getUser(),
                                d.getFromDate().toString(), d.getToDate().toString()))
                        .toList());
    }

    /** The sheet as held in {@code state} (its today standing in as the sheet's today), for {@code user}. */
    public static SheetResponse of(net.officefloor.hq.app.history.SheetState state, String user) {
        return from(state.sheet, state.people, state.claims, state.rates, state.statements,
                state.periods.stream().sorted(Comparator.comparing(Period::getFrom)).toList(),
                state.roles.stream().map(r -> new RoleRow(r.getUser(), r.getRole())).toList(), state.patrons)
                .forUser(user, state.watches, state.delegations)
                .withNotesOf(state.sheet, state.sheet.getToday());
    }

    /** A delegation of the steward role: who delegated, to whom, and its from- and to-dates (yyyy-MM-dd). */
    public record DelegationRow(long id, String by, String user, String from, String to) {
    }

    /** The sheet with the ids of the people {@code user} watches on it. */
    public SheetResponse withWatchesOf(String user, net.officefloor.hq.app.person.PersonWatchRepository watches) {
        return withWatched(watches.findBySheetIdAndUser(id, user).stream()
                .map(net.officefloor.hq.app.person.PersonWatch::getPersonId).sorted().toList());
    }

    /** A role assigned on the sheet: the user name and the role (clerk or steward). */
    public record RoleRow(String user, String role) {
    }

    /** As {@link #from(Sheet, List, List, List, List, List, List)} with the roles left out. */
    public static SheetResponse from(Sheet sheet, List<Person> people, List<Claim> claims, List<Rate> rates,
            List<Statement> statements, List<Period> periods) {
        return from(sheet, people, claims, rates, statements, periods, List.of());
    }

    /** One of the sheet's periods: its name, from and to dates, due-total with two decimals (the sum of
     *  its people's figures for it, fixed when it was closed, once closed) and closed (yes/no, or soft while soft-closed) and fy (FY<yyyy>, the fiscal year its from-date falls in) and cap (its cap on open claims per person, "" when none) and claimsCount (how many claims belong to it, VOID and DELETED left out). */
    public record PeriodRow(String name, String from, String to, String dueTotal, String closed, String fy, String cap,
            String classicDueTotal, String locked, int claimsCount) {
    }

    /** One of the sheet's rates: its grade, from-date ("" when none) and percent with two decimals and to-date ("" when none), and how many
     *  versions it has had (the values shown are the newest, the one in force). */
    public record RateRow(String grade, String from, String pct, String to, int version) {
    }

    /** As {@link #from(Sheet, List, List, List, List, List, List, List)} with no patrons. */
    public static SheetResponse from(Sheet sheet, List<Person> people, List<Claim> claims, List<Rate> rates,
            List<Statement> statements, List<Period> periods, List<RoleRow> roles) {
        return from(sheet, people, claims, rates, statements, periods, roles, List.of());
    }

    /** {@code claims} are the sheet's claims, newest first; {@code statements} its statements in the
     *  order they were taken; {@code patrons} the patrons its people named. */
    public static SheetResponse from(Sheet sheet, List<Person> people, List<Claim> claims, List<Rate> rates,
            List<Statement> statements, List<Period> periods, List<RoleRow> roles, List<Patron> patrons) {
        Map<Long, List<Claim>> byPerson = claims.stream().collect(Collectors.groupingBy(Claim::getPersonId));
        Map<Long, List<Statement>> statementsOf = statements.stream()
                .collect(Collectors.groupingBy(Statement::getPersonId));
        LocalDate today = sheet.getToday();
        List<PersonResponse> shown = ClaimShares.apply(people.stream()
                .map(p -> PersonResponse.from(p, byPerson.getOrDefault(p.getId(), List.of()), rates, sheet,
                        statementsOf.getOrDefault(p.getId(), List.of()), periods))
                .toList(), people, claims, rates, sheet).stream()
                .toList();
        Map<Long, BigDecimal> cutsOf = cutTotals(pools(sheet, people));
        Map<Long, Person> personOf = people.stream().collect(Collectors.toMap(Person::getId, p -> p, (a, b) -> a));
        shown = shown.stream()
                .map(p -> p.withCap(PersonResponse.capFor(personOf.get(p.id()), byPerson.getOrDefault(p.id(), List.of()), sheet),
                        cutsOf.getOrDefault(p.id(), BigDecimal.ZERO)))
                .toList();
        Map<Long, PersonResponse> byId = shown.stream()
                .collect(Collectors.toMap(PersonResponse::id, p -> p));
        Map<Long, List<PersonResponse>> patronsOf = patrons.stream()
                .filter(pt -> byId.containsKey(pt.getPatronId()))
                .collect(Collectors.groupingBy(Patron::getPersonId,
                        Collectors.mapping(pt -> byId.get(pt.getPatronId()), Collectors.toList())));
        shown = shown.stream().map(p -> p.withPatrons(patronsOf.getOrDefault(p.id(), List.of()), today)).toList();
        BigDecimal dueTotal = trimmedSum(shown.stream().map(PersonResponse::dueTotal).filter(d -> !"n/a".equals(d))
                .map(BigDecimal::new).toList());
        Map<String, String> rateText = new TreeMap<>();
        rates.stream().map(Rate::getGrade).distinct().forEach(g -> {
            BigDecimal pct = Rate.pctOn(rates, g, today);
            if (pct != null) {
                rateText.put(g, pct.setScale(2).toPlainString());
            }
        });
        List<RateRow> rateRows = rates.stream().filter(r -> !r.isInherited())
                .sorted(Comparator.comparing(Rate::getGrade)
                        .thenComparing(Rate::getFrom, Comparator.nullsFirst(Comparator.naturalOrder())))
                .map(r -> new RateRow(r.getGrade(), r.getFrom() == null ? "" : r.getFrom().toString(),
                        r.getPct().setScale(2).toPlainString(), r.getTo() == null ? "" : r.getTo().toString(), r.getVersion()))
                .toList();
        List<Period> sortedPeriods = periods.stream().sorted(Comparator.comparing(Period::getFrom)).toList();
        shown = shown.stream().map(p -> p.withPeriodTotals(sortedPeriods.stream()
                .map(pd -> new PersonResponse.PeriodTotal(pd.getName(), personPeriodDue(p, pd, sheet.getToday()).toPlainString(),
                        carriedInto(p, pd, sortedPeriods, sheet.getToday()).toPlainString()))
                .toList())).toList();
        final List<PersonResponse> withPeriods = shown;
        List<PeriodRow> periodRows = sortedPeriods.stream()
                .map(pd -> new PeriodRow(pd.getName(), pd.getFrom().toString(), pd.getTo().toString(),
                        (withPeriods.stream().flatMap(p -> p.periodTotals().stream())
                                        .filter(t -> t.period().equals(pd.getName()))
                                        .map(t -> new BigDecimal(t.dueTotal()))
                                        .reduce(BigDecimal.ZERO, BigDecimal::add)).setScale(2).toPlainString(),
                        pd.isSoftClosed() ? "soft" : pd.isClosed() ? "yes" : "no", sheet.fiscalYearOf(pd.getFrom()),
                        pd.getCap() == null ? "" : pd.getCap().toString(),
                        classicPeriodDue(withPeriods, pd, today).toPlainString(), pd.isLocked() ? "yes" : "no",
                        periodClaimsCount(withPeriods, pd)))
                .toList();
        return new SheetResponse(sheet.getId(), sheet.getToday().toString(), shown,
                shown.stream().map(p -> new BigDecimal(p.claimed())).reduce(BigDecimal.ZERO, BigDecimal::add)
                        .setScale(2).toPlainString(), rateText, dueTotal.toPlainString(), rateRows,
                periodRows, sheet.getClerkLimit() == null ? "" : sheet.getClerkLimit().setScale(2).toPlainString(),
                roles, sheet.getFloor().setScale(2).toPlainString(), sheet.getTerms(),
                shown.stream().mapToInt(PersonResponse::overdueCount).sum(),
                trimmedSum(shown.stream().map(p -> new BigDecimal(p.overdueTotal())).toList()).toPlainString(),
                sheet.getLatePct().setScale(2).toPlainString(),
                sheet.getPolicyDate() == null ? "" : sheet.getPolicyDate().toString(),
                sheet.getPeriodNumberingFrom() == null ? "" : sheet.getPeriodNumberingFrom().toString(),
                gradeTerms(sheet), sheet.getCap() == null ? "" : sheet.getCap().setScale(2).toPlainString(),
                sheet.getProofThreshold() == null ? "" : sheet.getProofThreshold().toPlainString(),
                permsOf(sheet), sheet.getGraceDays() == null ? "" : String.valueOf(sheet.getGraceDays()), List.of(),
                List.of(), sheet.isArchived() ? "yes" : "no",
                sheet.getNoteThreshold() == null ? "" : sheet.getNoteThreshold().toPlainString(),
                sheet.getEntryDate() == null ? "" : sheet.getEntryDate().toString(),
                trimmedSum(shown.stream().map(p -> new BigDecimal(p.settledTotal())).toList()).toPlainString(),
                trimmedSum(shown.stream().map(p -> new BigDecimal(p.openTotal())).toList()).toPlainString(),
                sheet.getHolidays().stream().map(LocalDate::toString).toList(), gradeGrace(sheet),
                tagTotals(sheet, claims, shown), voidReasons(sheet, claims), gradeProof(sheet),
                monthTotals(claims, shown, today), sheet.getLastBatch() == null ? "" : sheet.getLastBatch().toString(),
                sheet.getTemplates().stream().map(t -> new TemplateRow(t.getName(),
                        t.getAmount().setScale(2).toPlainString(), t.getNote())).toList(),
                pools(sheet, people), sheet.getPot() == null ? "" : sheet.getPot().setScale(2).toPlainString(),
                sheet.getParent() == null ? "" : sheet.getParent(), List.of(),
                sheet.getPlans().stream().map(pl -> new PlanRow(pl.getSeq(), pl.getPersonId(),
                        pl.getAmount().setScale(2).toPlainString(), pl.getStart().toString(), pl.getEvery(),
                        pl.getEnd().toString(), pl.madeCount(), pl.getDay(),
                        pl.nextDates(sheet.getToday(), 5).stream().map(LocalDate::toString).toList(), pl.isPaused(),
                        pl.changeLines(), pl.getTarget() == null ? "" : pl.getTarget())).toList(),
                String.valueOf(sheet.getFiscalStartMonth()),
                sheet.getAlertThreshold() == null ? "" : sheet.getAlertThreshold().setScale(2).toPlainString(),
                sheet.getRounding() == null ? "" : sheet.getRounding(),
                plainSum(shown.stream().map(PersonResponse::dueTotal).filter(d -> !"n/a".equals(d)).toList()),
                sheet.getReviewThreshold() == null ? "" : sheet.getReviewThreshold().setScale(2).toPlainString(),
                sheet.getEscalateAfter() == null ? "" : String.valueOf(sheet.getEscalateAfter()),
                crews(sheet, shown), rateCalendar(rates, today, sheet.getGrades()),
                sheet.getReviewSla() == null ? "" : String.valueOf(sheet.getReviewSla()),
                sheet.getProofKinds() == null ? "" : sheet.getProofKinds(), notesOf(sheet, null),
                sheet.getDefaultGrade() == null ? "" : sheet.getDefaultGrade(), gradeClerkLimit(sheet),
                plainSum(shown.stream().map(PersonResponse::aged0to30).toList()),
                plainSum(shown.stream().map(PersonResponse::aged31to60).toList()),
                plainSum(shown.stream().map(PersonResponse::aged61).toList()),
                sheet.getScoreMid() == null ? "" : String.valueOf(sheet.getScoreMid()),
                sheet.getScoreHigh() == null ? "" : String.valueOf(sheet.getScoreHigh()),
                sheet.isScoreLog() ? "on" : "",
                sheet.getMaxOpen() == null ? "" : String.valueOf(sheet.getMaxOpen()),
                sheet.getRetiredGrades(), sheet.getGrades(),
                sheet.getPendingSla() == null ? "" : String.valueOf(sheet.getPendingSla()),
                String.valueOf(sheet.getPolicyVersion()), policyLines(sheet, claims), policyRows(sheet, claims, shown, today));
    }

    /** The sheet's policy versions, oldest first, each as "<version> <from-date> <key>=<value> <count>":
     *  its number, the date it is in force from ("start" when always), the setting it changed and the
     *  value set ("" when cleared), and how many of the sheet's claims (DELETED left out) it is the policy
     *  version of (see {@link Sheet#policyVersionOn}). */
    static List<String> policyLines(Sheet sheet, List<Claim> claims) {
        Map<Integer, Long> counts = claims.stream()
                .filter(c -> c.getStatus() != net.officefloor.hq.app.claim.ClaimStatus.DELETED)
                .collect(Collectors.groupingBy(c -> sheet.policyVersionOn(c.getDate()), Collectors.counting()));
        List<PolicyVersion> versions = sheet.getPolicyVersions();
        java.util.ArrayList<String> lines = new java.util.ArrayList<>();
        for (int i = 0; i < versions.size(); i++) {
            PolicyVersion v = versions.get(i);
            int number = i + 1;
            lines.add(number + " " + (v.getFrom() == null ? "start" : v.getFrom().toString()) + " "
                    + (v.getKey() == null ? "" : v.getKey()) + "=" + (v.getValue() == null ? "" : v.getValue())
                    + " " + counts.getOrDefault(number, 0L));
        }
        return lines;
    }

    /** The sheet's policy versions, oldest first, each as the fields of a policy export line: its number,
     *  the date it is in force from ("" when always), the setting it changed, the value set ("" when
     *  cleared), how many of the sheet's claims (DELETED left out) it is the policy version of, and the
     *  due of those of them that count on the sheet's today, skipping n/a, added up (two decimals). */
    static List<List<String>> policyRows(Sheet sheet, List<Claim> claims, List<PersonResponse> people,
            LocalDate today) {
        Map<Integer, Long> counts = claims.stream()
                .filter(c -> c.getStatus() != net.officefloor.hq.app.claim.ClaimStatus.DELETED)
                .collect(Collectors.groupingBy(c -> sheet.policyVersionOn(c.getDate()), Collectors.counting()));
        Map<Integer, BigDecimal> dues = new java.util.HashMap<>();
        for (PersonResponse p : people) {
            for (ClaimResponse c : p.claims()) {
                if ("n/a".equals(c.due()) || !p.counts(c, today)) {
                    continue;
                }
                dues.merge(c.policy(), new BigDecimal(c.due()), BigDecimal::add);
            }
        }
        List<PolicyVersion> versions = sheet.getPolicyVersions();
        java.util.ArrayList<List<String>> rows = new java.util.ArrayList<>();
        for (int i = 0; i < versions.size(); i++) {
            PolicyVersion v = versions.get(i);
            int number = i + 1;
            rows.add(List.of(String.valueOf(number), v.getFrom() == null ? "" : v.getFrom().toString(),
                    v.getKey() == null ? "" : v.getKey(), v.getValue() == null ? "" : v.getValue(),
                    String.valueOf(counts.getOrDefault(number, 0L)),
                    dues.getOrDefault(number, BigDecimal.ZERO).setScale(2).toPlainString()));
        }
        return rows;
    }

    /** The rate calendar: for each grade (A, B, C) and each month of the sheet's today's calendar year,
     *  keyed "grade-yyyy-MM", the rate in force on the first day of that month (two decimals, "" when none). */
    static Map<String, String> rateCalendar(List<Rate> rates, LocalDate today, List<String> grades) {
        Map<String, String> calendar = new java.util.LinkedHashMap<>();
        for (String g : grades) {
            for (int m = 1; m <= 12; m++) {
                LocalDate first = LocalDate.of(today.getYear(), m, 1);
                BigDecimal pct = Rate.pctOn(rates, g, first);
                calendar.put(g + "-" + first.toString().substring(0, 7), pct == null ? "" : pct.setScale(2).toPlainString());
            }
        }
        return calendar;
    }

    /** A crew member: the person's id and name. */
    public record CrewMemberRow(long personId, String name) {
    }

    /** One of the sheet's crews: its name, its lead's id and shown name, "<name> (<grade>)" ("" when the lead is no longer on the
     *  sheet), its members in the order added and its due-total (the lead's and the members' due-totals
     *  added up, n/a skipped, two decimals). */
    public record CrewRow(String name, long leadId, String lead, List<CrewMemberRow> members, String dueTotal) {
    }

    /** The sheet's crews in the order they were added, worked out from {@code shown}. */
    static List<CrewRow> crews(Sheet sheet, List<PersonResponse> shown) {
        Map<Long, PersonResponse> byId = shown.stream().collect(Collectors.toMap(PersonResponse::id, p -> p));
        return sheet.getCrews().stream().map(c -> {
            PersonResponse lead = byId.get(c.getLeadId());
            List<PersonResponse> in = new java.util.ArrayList<>();
            if (lead != null) {
                in.add(lead);
            }
            List<CrewMemberRow> members = new java.util.ArrayList<>();
            for (CrewMember m : sheet.crewMembers(c.getName())) {
                PersonResponse p = byId.get(m.getPersonId());
                if (p != null) {
                    in.add(p);
                    members.add(new CrewMemberRow(p.id(), p.name()));
                }
            }
            BigDecimal due = in.stream().map(PersonResponse::dueTotal).filter(d -> d != null && !"n/a".equals(d))
                    .map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
            return new CrewRow(c.getName(), c.getLeadId(), lead == null ? "" : lead.shownName(), members,
                    due.toPlainString());
        }).toList();
    }

    /** A member of a pool: the person's id and name (for a pool as the member: 0 and the pool's name, with
     *  memberPool its name; "" for a person), their share (two decimals), whether they are retired (a
     *  pool: no) and their cut of the pool's pot (two decimals; "" when the pool is not balanced or has
     *  no pot). */
    public record PoolMemberRow(long personId, String name, String share, String retired, String cut,
            String memberPool) {
    }

    /** One of the sheet's pools: its name, total share (two decimals; a retired member's share counts as
     *  given), balanced (yes when the total is exactly 100.00, else no) and its members in the order added. */
    public record PoolRow(String name, String totalShare, String balanced, List<PoolMemberRow> members) {
    }

    /** A pool member's key among all pools: the pool's name, a newline, then the member's key
     *  ("pool-&lt;name&gt;" for a pool as the member, else the person's id). */
    public static String cutKey(PoolRow pool, PoolMemberRow m) {
        return pool.name() + "\n" + (m.memberPool().isEmpty() ? String.valueOf(m.personId()) : "pool-" + m.memberPool());
    }

    /** Each person's cut total: their cuts added up across every pool they are a member of (a pool
     *  showing no cuts adds nothing), by person id. */
    public static Map<Long, BigDecimal> cutTotals(List<PoolRow> pools) {
        Map<Long, BigDecimal> out = new java.util.HashMap<>();
        for (PoolRow pool : pools) {
            for (PoolMemberRow m : pool.members()) {
                if (!m.memberPool().isEmpty() || m.cut().isEmpty()) {
                    continue;
                }
                out.merge(m.personId(), new BigDecimal(m.cut()), BigDecimal::add);
            }
        }
        return out;
    }

    /** As {@link #cutTotals(List)} for the {@code sheet}'s pools among {@code people}. */
    public static Map<Long, BigDecimal> cutTotals(Sheet sheet, List<Person> people) {
        return cutTotals(pools(sheet, people));
    }

    private static final BigDecimal FULL_SHARE = new BigDecimal("100.00");

    /** A pool worked out: its members shown, whether each is retired, total, balanced and cuts (null: none). */
    private record PoolWork(List<PoolMember> shown, List<String> names, List<Boolean> retired, BigDecimal total,
            boolean balanced, List<BigDecimal> cuts) {
    }

    /** The sheet's pools in the order they were added, then its crews as pools (in the order they were
     *  added, members from {@link Sheet#crewPoolMembers}), each with its members among {@code people}. A pool
     *  that is a member of none splits the sheet's pot; a pool that is a member of another splits its cut
     *  there (none when that pool has no cuts). */
    static List<PoolRow> pools(Sheet sheet, List<Person> people) {
        Map<Long, Person> byId = people.stream().collect(Collectors.toMap(Person::getId, p -> p, (a, b) -> a));
        Map<String, PoolWork> done = new java.util.HashMap<>();
        List<String> names = new java.util.ArrayList<>(sheet.getPools().stream().map(Pool::getName).toList());
        sheet.getCrews().forEach(c -> names.add(c.getName()));
        return names.stream().map(poolName -> {
            PoolWork work = work(sheet, poolName, byId, done, new java.util.HashSet<>());
            List<PoolMemberRow> members = new java.util.ArrayList<>();
            for (int i = 0; i < work.shown().size(); i++) {
                PoolMember m = work.shown().get(i);
                members.add(new PoolMemberRow(m.getPersonId() == null ? 0L : m.getPersonId(), work.names().get(i),
                        m.getShare().setScale(2).toPlainString(), work.retired().get(i) ? "yes" : "no",
                        work.cuts() == null || work.cuts().get(i) == null ? "" : work.cuts().get(i).toPlainString(),
                        m.getMemberPool() == null ? "" : m.getMemberPool()));
            }
            return new PoolRow(poolName, work.total().toPlainString(), work.balanced() ? "yes" : "no", members);
        }).toList();
    }

    /** Work out the pool named {@code name}, its pot from the pool above it (worked out first). */
    private static PoolWork work(Sheet sheet, String name, Map<Long, Person> byId, Map<String, PoolWork> done,
            java.util.Set<String> visiting) {
        PoolWork known = done.get(name);
        if (known != null) {
            return known;
        }
        visiting.add(name);
        BigDecimal pot = sheet.getPot();
        String above = sheet.parentPool(name);
        if (above != null) {
            pot = null;
            if (!visiting.contains(above)) {
                PoolWork up = work(sheet, above, byId, done, visiting);
                if (up.cuts() != null) {
                    for (int i = 0; i < up.shown().size(); i++) {
                        if (name.equals(up.shown().get(i).getMemberPool())) {
                            pot = up.cuts().get(i);
                        }
                    }
                }
            }
        }
        List<PoolMember> shown = new java.util.ArrayList<>();
        List<String> names = new java.util.ArrayList<>();
        List<Boolean> retired = new java.util.ArrayList<>();
        List<Boolean> held = new java.util.ArrayList<>();
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        List<Boolean> inDates = new java.util.ArrayList<>();
        for (PoolMember m : sheet.hasPool(name) ? sheet.poolMembers(name) : sheet.crewPoolMembers(name, byId.keySet())) {
            boolean gone;
            boolean onHold = false;
            if (m.getMemberPool() != null) {
                names.add(m.getMemberPool());
                gone = false;
            } else {
                Person person = byId.get(m.getPersonId());
                if (person == null) {
                    continue;
                }
                names.add(person.getName());
                gone = person.isRetired();
                onHold = person.heldOn(sheet.getToday());
            }
            boolean active = m.activeOn(sheet.getToday());
            shown.add(m);
            retired.add(gone);
            held.add(onHold);
            inDates.add(active);
            if (active) {
                total = total.add(m.getShare());
            }
        }
        total = total.setScale(2);
        boolean balanced = total.compareTo(FULL_SHARE) == 0;
        boolean anyIn = false;
        boolean allRetired = true;
        for (int i = 0; i < shown.size(); i++) {
            if (inDates.get(i)) {
                anyIn = true;
                allRetired = allRetired && retired.get(i);
            }
        }
        List<BigDecimal> cuts = balanced && pot != null && !(anyIn && allRetired)
                ? cuts(pot, shown, retired, held, inDates) : null;
        PoolWork work = new PoolWork(shown, names, retired, total, balanced, cuts);
        done.put(name, work);
        visiting.remove(name);
        return work;
    }

    /** Each member's cut of {@code pot}, in the order of {@code members}. A member with a cut is one neither
     *  retired nor on a hold in force on the sheet's today; any other member gets 0.00. Each member with a cut
     *  gets the pot times their share over the shares of the members with a cut added up, rounded half to
     *  even to two decimals; the remainder (the pot minus the cuts added up) goes to the member with
     *  the smallest non-zero cut, the latest added on a tie (when no cut is non-zero, to the last member with
     *  a cut), so a retired or held member's share is spread
     *  over the members with a cut in proportion to their shares. When no member has a cut, each gets 0.00
     *  (a pool whose every member is retired has no cuts at all: see {@link #work}). A member
     *  whose membership dates do not include the sheet's today is left out entirely: its cut is null. */
    private static List<BigDecimal> cuts(BigDecimal pot, List<PoolMember> members, List<Boolean> retired,
            List<Boolean> held, List<Boolean> inDates) {
        BigDecimal shares = BigDecimal.ZERO;
        for (int i = 0; i < members.size(); i++) {
            if (inDates.get(i) && !retired.get(i) && !held.get(i)) {
                shares = shares.add(members.get(i).getShare());
            }
        }
        List<BigDecimal> cuts = new java.util.ArrayList<>();
        BigDecimal sum = BigDecimal.ZERO.setScale(2);
        int last = -1;
        for (int i = 0; i < members.size(); i++) {
            if (!inDates.get(i)) {
                cuts.add(null);
                continue;
            }
            BigDecimal cut = BigDecimal.ZERO.setScale(2);
            if (!retired.get(i) && !held.get(i) && shares.signum() > 0) {
                BigDecimal share = members.get(i).getShare();
                cut = pot.multiply(share).divide(shares, 2, java.math.RoundingMode.HALF_EVEN);
                if (share.signum() > 0) {
                    last = i;
                }
            }
            cuts.add(cut);
            sum = sum.add(cut);
        }
        int smallest = -1;
        for (int i = 0; i < cuts.size(); i++) {
            BigDecimal cut = cuts.get(i);
            if (cut != null && cut.signum() != 0
                    && (smallest < 0 || cut.compareTo(cuts.get(smallest)) <= 0)) {
                smallest = i;
            }
        }
        int to = smallest >= 0 ? smallest : last;
        if (to >= 0) {
            cuts.set(to, cuts.get(to).add(pot.subtract(sum)).setScale(2));
        }
        return cuts;
    }

    /** A claim template on the sheet: its name, amount (two decimals) and note. */
    public record TemplateRow(String name, String amount, String note) {
    }

    /** A reason on the sheet's list of void reasons and how many VOID claims were voided with it. */
    public record VoidReasonRow(String reason, int count) {
    }

    /** Every reason on the sheet's list of void reasons, sorted, with the count of VOID claims voided with it. */
    static List<VoidReasonRow> voidReasons(Sheet sheet, List<Claim> claims) {
        return sheet.getVoidReasons().stream()
                .map(r -> new VoidReasonRow(r, (int) claims.stream()
                        .filter(c -> c.getStatus() == net.officefloor.hq.app.claim.ClaimStatus.VOID
                                && r.equals(c.getVoidReason()))
                        .count()))
                .toList();
    }

    /** For every tag ever used on the sheet (those it records and those its claims carry), sorted: the due
     *  of the claims that count (see {@link PersonResponse#counts}) carrying it, or whose person carries it
     *  (a claim counted once per tag), skipping n/a (two decimals). */
    static Map<String, String> tagTotals(Sheet sheet, List<Claim> claims, List<PersonResponse> people) {
        Map<String, BigDecimal> totals = new TreeMap<>();
        sheet.getTags().forEach(t -> totals.put(t, BigDecimal.ZERO));
        claims.forEach(c -> net.officefloor.hq.app.claim.ClaimTags.list(c.getTags())
                .forEach(t -> totals.putIfAbsent(t, BigDecimal.ZERO)));
        LocalDate today = sheet.getToday();
        for (PersonResponse p : people) {
            for (ClaimResponse c : p.claims()) {
                // a claim counts once for each tag it or its person carries
                java.util.Set<String> tags = new java.util.TreeSet<>();
                if (!c.tags().isEmpty()) {
                    tags.addAll(List.of(c.tags().split(", ")));
                }
                if (!p.tags().isEmpty()) {
                    tags.addAll(List.of(p.tags().split(", ")));
                }
                if (tags.isEmpty() || "n/a".equals(c.due()) || !p.counts(c, today)) {
                    continue;
                }
                BigDecimal due = new BigDecimal(c.due());
                for (String t : tags) {
                    totals.merge(t, due, BigDecimal::add);
                }
            }
        }
        Map<String, String> shown = new java.util.LinkedHashMap<>();
        totals.forEach((t, v) -> shown.put(t, v.setScale(2).toPlainString()));
        return shown;
    }

    /** For every calendar month (yyyy-MM) any claim on the sheet is dated in, earliest first: the due of
     *  the claims dated in it that count (see {@link PersonResponse#counts}), skipping n/a (two decimals). */
    static Map<String, String> monthTotals(List<Claim> claims, List<PersonResponse> people, LocalDate today) {
        Map<String, BigDecimal> totals = new TreeMap<>();
        claims.forEach(c -> totals.putIfAbsent(c.getDate().toString().substring(0, 7), BigDecimal.ZERO));
        for (PersonResponse p : people) {
            for (ClaimResponse c : p.claims()) {
                if ("n/a".equals(c.due()) || !p.counts(c, today)) {
                    continue;
                }
                totals.merge(c.date().substring(0, 7), new BigDecimal(c.due()), BigDecimal::add);
            }
        }
        Map<String, String> shown = new java.util.LinkedHashMap<>();
        totals.forEach((m, v) -> shown.put(m, v.setScale(2).toPlainString()));
        return shown;
    }

    /** The figures added up (two decimals), none left out. */
    static String plainSum(List<String> figures) {
        return figures.stream().map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2)
                .toPlainString();
    }

    /** The figures added up (two decimals), leaving out the single highest and the single lowest
     *  when there are three or more. */
    static BigDecimal trimmedSum(List<BigDecimal> figures) {
        BigDecimal sum = figures.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (figures.size() >= 3) {
            sum = sum.subtract(figures.stream().max(Comparator.naturalOrder()).orElseThrow())
                    .subtract(figures.stream().min(Comparator.naturalOrder()).orElseThrow());
        }
        return sum.setScale(2);
    }

    /** The permission matrix: each action's entry, its roles comma separated ("" when blank). */
    private static Map<String, String> permsOf(Sheet sheet) {
        Map<String, String> m = new java.util.LinkedHashMap<>();
        Sheet.PERM_ACTIONS.forEach(a -> m.put(a, sheet.getPermission(a)));
        return m;
    }

    /** The person's due-total for the period: fixed when it was closed (0.00 for a person added since),
     *  else the due of their claims
     *  that count dated in it, skipping n/a. */
    private static BigDecimal personPeriodDue(PersonResponse person, Period period, LocalDate today) {
        if (period.isClosed()) {
            return period.closedTotalOf(person.id());
        }
        return livePeriodDue(person, period, today);
    }

    /** How many claims belong to the period (their period is it), leaving out VOID and DELETED ones. */
    private static int periodClaimsCount(List<PersonResponse> people, Period period) {
        return (int) people.stream().flatMap(p -> p.claims().stream())
                .filter(c -> period.getName().equals(c.period()) && !"VOID".equals(c.status())
                        && !"DELETED".equals(c.status()))
                .count();
    }

    /** The classic due-total of the period: fixed when it was closed (each person's figure added up),
     *  else the due of every person's claims in it that count by the status they have now (OPEN,
     *  SETTLED and PENDING), each at the due shown now, skipping n/a. */
    private static BigDecimal classicPeriodDue(List<PersonResponse> people, Period period, LocalDate today) {
        BigDecimal total = BigDecimal.ZERO;
        for (PersonResponse p : people) {
            if (period.isClosed()) {
                total = total.add(period.closedTotalOf(p.id()));
                continue;
            }
            for (ClaimResponse c : p.claims()) {
                if (c.period().equals(period.getName()) && p.counts(c, today) && !"n/a".equals(c.due())) {
                    total = total.add(new BigDecimal(c.due()));
                }
            }
        }
        return total.setScale(2);
    }

    /** The due of the person's claims dated in the period that counted by the status they had at the end
     *  of its last day (see {@link PersonResponse#countsAsOf}), each at the due shown now, skipping n/a
     *  (two decimals). */
    private static BigDecimal livePeriodDue(PersonResponse person, Period period, LocalDate today) {
        return person.claims().stream()
                .filter(c -> c.period().equals(period.getName()) && person.countsAsOf(c, period.getTo(), today)
                        && !"n/a".equals(c.due()))
                .map(c -> new BigDecimal(c.due())).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
    }

    /** The due carried into the period: fixed when it was closed (0.00 for a person added since), else
     *  the person's opening balance for it plus the due of the person's claims belonging to a period ending before it
     *  starts, those that count at the end of its last day (see {@link PersonResponse#countsAsOf}) and were
     *  then still OPEN or PENDING by their status log, each at the due shown now, skipping n/a (two decimals). */
    private static BigDecimal carriedInto(PersonResponse person, Period period, List<Period> periods, LocalDate today) {
        if (period.isClosed()) {
            return period.closedCarriedOf(person.id());
        }
        java.util.Set<String> earlier = periods.stream().filter(pd -> pd.getTo().isBefore(period.getFrom()))
                .map(Period::getName).collect(Collectors.toSet());
        return person.claims().stream()
                .filter(c -> earlier.contains(c.period()) && !"n/a".equals(c.due())
                        && person.countsAsOf(c, period.getTo(), today))
                .filter(c -> {
                    net.officefloor.hq.app.claim.ClaimStatus s = PersonResponse.statusAsOf(c, period.getTo());
                    return s != null && s.isOpen();
                })
                .map(c -> new BigDecimal(c.due())).reduce(period.openingOf(person.id()), BigDecimal::add).setScale(2);
    }

    private static Map<String, String> gradeClerkLimit(Sheet sheet) {
        Map<String, String> limit = new TreeMap<>();
        for (String g : sheet.getGrades()) {
            BigDecimal own = sheet.getGradeClerkLimit(g);
            limit.put(g, own == null ? "" : own.toPlainString());
        }
        return limit;
    }

    private static Map<String, String> gradeProof(Sheet sheet) {
        Map<String, String> proof = new TreeMap<>();
        for (String g : sheet.getGrades()) {
            BigDecimal own = sheet.getGradeProofThreshold(g);
            proof.put(g, own == null ? "" : own.toPlainString());
        }
        return proof;
    }

    private static Map<String, String> gradeGrace(Sheet sheet) {
        Map<String, String> grace = new TreeMap<>();
        for (String g : sheet.getGrades()) {
            Integer own = sheet.getGradeGrace(g);
            grace.put(g, own == null ? "" : own.toString());
        }
        return grace;
    }

    private static Map<String, String> gradeTerms(Sheet sheet) {
        Map<String, String> terms = new TreeMap<>();
        for (String g : sheet.getGrades()) {
            Integer own = sheet.getGradeTerms(g);
            terms.put(g, own == null ? "" : own.toString());
        }
        return terms;
    }
}
