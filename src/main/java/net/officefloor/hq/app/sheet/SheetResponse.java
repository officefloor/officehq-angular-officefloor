package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a loaded sheet holds. Later features add their collections here. dueTotal adds up the people's
 * dueTotal, skipping those with none, and overdueTotal the people's overdueTotal; both leave out the single highest
 * and single lowest figure when three or more people have one. rates holds each grade's rate in force on the sheet's today;
 * rateList holds every rate with its from-date. periods holds the periods in date order, each with its
 * due-total (a closed period's fixed when it was closed) and whether it is closed. roles holds the roles set
 * by user name; clerkLimit is the clerk limit with two decimals (null = no limit); floor is the floor a
 * claim's live due is at least, with two decimals; terms is the days from a claim's date to its due-by;
 * overdueCount and overdueTotal add up the people's;
 * latePct is the late percent an overdue claim's due gains per full 30 days, with two decimals; policyDate is
 * the policy date as set (null = blank, the sheet's today); periodNumberingFrom is the period numbering
 * from-date (null = off); gradeTerms holds each grade's own terms (a grade without its own uses terms); cap is the
 * cap a person's due-total is at most, with two decimals (null = no cap); proofThreshold is the proof threshold in
 * force on the sheet's today, with two decimals (null = none); permissions holds each action's roles in the
 * permission matrix (blank = the standing rule); graceDays is the grace days (null = off); delegations holds the
 * delegations of the steward role in the order they were made; archived is whether the sheet is archived;
 * noteThreshold is the note threshold in force on the sheet's today, with two decimals (null = none); entryDate is
 * the entry date (null = off), the default date of a new claim in place of the sheet's today. settledTotal and
 * openTotal add up the people's, leaving out the single highest and single lowest figure when three or more people
 * have one. holidays holds the
 * sheet's holidays in date order. tagDues holds, for every tag ever used on the sheet's claims, sorted, the dues of
 * the claims that count which carry it. gradeGrace holds each grade's grace days in force on the sheet's today (a grade
 * without grace is absent): a claim is overdue only once its due-by plus its grade's grace is before today.
 * gradeProofThreshold holds each grade's own proof threshold in force on the sheet's today (a grade without is absent):
 * a claim's threshold is its person's grade's on its date when set, else the sheet's.
 * gradeClerkLimit holds each grade's own clerk limit in force on the sheet's today (a grade without is absent):
 * a claim's limit is its person's grade's when set, else the sheet's.
 * settleBatch is the number of the sheet's last settle batch (null when none).
 * templates holds the sheet's claim templates by name.
 * pools holds the sheet's pools in the order added (see {@link SheetStore#pools}); each member of a balanced pool
 * shows a cut of the pot. pot is the sheet's pot, two decimals (null = none; not dated). parent is the parent
 * sheet's id (null = none; not dated). The tree is the sheet and all its descendants (the sheets naming it as
 * their parent, then theirs, and so on). consolidatedPeopleCount counts the tree's people (retired included) once
 * each: people whose names or aliases match (stripped, ignoring case) are one person. consolidatedDueTotal and
 * consolidatedOverdueTotal add up every person's due-total (those with none skipped) and overdue-total over the
 * tree, leaving out the single highest and single lowest figure over the whole tree when three or more have one. consolidatedGradeDueTotals holds, per grade, the due-totals of the people on that grade (retired
 * left out) added up over the same tree; consolidatedStatusCounts holds, per claim status, the count of claims in
 * that status over the tree; consolidatedOverdueCount counts the overdue claims that count over the tree (each sheet
 * judged on its own today), for the steward's dashboard.
 * voidReasons holds the sheet's void reasons in the order added, each with the count of VOID claims voided with it.
 * monthDues holds, for every calendar month (yyyy-mm) any claim on the sheet is dated in, in month order, the dues of
 * the claims dated in it that count (a plain sum, two decimals).
 * cutTotal adds up the people's cut totals, trimmed the same way, two decimals. consolidatedSettledTotal,
 * consolidatedOpenTotal and consolidatedCutTotal add up every person's settled-total, open-total and cut total over
 * the tree, trimmed once over the whole tree.
 * aged0to30, aged31to60 and aged61 add up the people's age buckets (a plain sum, not trimmed, two decimals).
 * fiscalStartMonth is the fiscal year start month (1 to 12; not dated); each period shows the fiscal year its
 * from-date falls in.
 * alertThreshold is the alert threshold, two decimals (null = off; not dated).
 * rounding is the rounding mode in force on the sheet's today (half-up or half-even; null = none; dated).
 * classicDueTotal is the classic sheet due-total: everyone's due-total added up (those with none skipped; not
 * trimmed), two decimals. Each period also shows its classic due-total (see {@link PeriodResponse}).
 * reviewThreshold is the review threshold in force on the sheet's today, two decimals (null = none; dated): a claim
 * whose due is above the one in force on its date goes to REVIEW when opened, for a steward to review.
 * scoreMid and scoreHigh are the score thresholds (whole numbers; null = blank; not dated): while both are set each
 * person shows a band (HIGH, MID or LOW).
 * scoreLog is the score log switch ("on" or blank; not dated): while on, changing the today writes one SCORE line per
 * person (their score on the day being left) before the SNAPSHOT lines.
 * escalateAfter is the escalation gap (whole days; null = off; not dated): see {@link RemindClaim}.
 * crews holds the sheet's crews in the order added, each with its lead, members and due-total (see {@link CrewResponse}).
 * rateCalendar holds, for each grade with a rate (here or up the parents) and each month of the sheet's today's
 * calendar year, the rate in force on the first day of that month (null = none).
 * reviewSla is the review SLA (whole days; null = none; not dated): a REVIEW claim is late once its review day plus it
 * is before the sheet's today.
 * pendingSla is the pending SLA (whole days; null = none; not dated): a PENDING claim is late once its pending day
 * plus it is before the sheet's today.
 * maxOpen is the most OPEN or PENDING claims a person may have (null = none; not dated).
 * proofKinds is the sheet's proof kinds, comma separated ('' = none; not dated).
 * defaultGrade is the sheet's default grade as set ('' = not set, A; not dated).
 * retiredGrades holds the sheet's retired grades in grade order (not dated).
 * grades holds the sheet's grades: A, B and C, then those added to it in code order (not dated).
 * notes holds the sheet's notes, newest first (in a view as of a date, those added while the sheet's today was on
 * or before it).
 * plans holds the sheet's plans in the order they were added, each with how many claims it has made so far and its next dates.
 */
public record SheetResponse(String id, String today, List<PersonResponse> people, String claimedTotal,
        List<RateResponse> rates, String dueTotal, List<RateResponse> rateList, List<PeriodResponse> periods,
        List<RoleResponse> roles, String clerkLimit, String floor,
        int terms, int overdueCount, String overdueTotal, String latePct, String policyDate,
        String periodNumberingFrom, Map<String, Integer> gradeTerms, String cap, String proofThreshold,
        Map<String, String> permissions, Integer graceDays,
        List<DelegationResponse> delegations, boolean archived, String noteThreshold,
        String entryDate, String settledTotal, String openTotal, List<String> holidays,
        Map<String, Integer> gradeGrace, List<TagDueResponse> tagDues, List<VoidReasonResponse> voidReasons,
        Map<String, String> gradeProofThreshold, List<MonthDueResponse> monthDues, Integer settleBatch,
        List<TemplateResponse> templates, List<PoolResponse> pools, String pot, String parent,
        int consolidatedPeopleCount, String consolidatedDueTotal, String consolidatedOverdueTotal, String cutTotal,
        List<PlanResponse> plans, int fiscalStartMonth, String alertThreshold, String rounding,
        String classicDueTotal, String reviewThreshold, Integer escalateAfter, List<CrewResponse> crews,
        List<RateMonthResponse> rateCalendar, Integer reviewSla, String proofKinds,
        List<NoteResponse> notes, String defaultGrade, Map<String, String> gradeClerkLimit,
        String aged0to30, String aged31to60, String aged61, Map<String, String> consolidatedGradeDueTotals,
        Map<String, Integer> consolidatedStatusCounts, Integer scoreMid, Integer scoreHigh, String scoreLog, Integer maxOpen,
        int consolidatedOverdueCount, List<String> retiredGrades, List<String> grades, Integer pendingSla,
        String consolidatedSettledTotal, String consolidatedOpenTotal, String consolidatedCutTotal, int policyVersion,
        List<PolicyVersionResponse> policyVersions) {

    /** The same sheet shown under another id (a view read from a snapshot shows the sheet's own id). */
    SheetResponse withId(String sheetId) {
        return new SheetResponse(sheetId, today, people, claimedTotal, rates, dueTotal, rateList, periods, roles,
                clerkLimit, floor, terms, overdueCount, overdueTotal, latePct, policyDate, periodNumberingFrom,
                gradeTerms, cap, proofThreshold, permissions, graceDays, delegations, archived, noteThreshold, entryDate,
                settledTotal, openTotal, holidays, gradeGrace, tagDues, voidReasons, gradeProofThreshold, monthDues, settleBatch, templates, pools, pot, parent,
                consolidatedPeopleCount, consolidatedDueTotal, consolidatedOverdueTotal, cutTotal, plans, fiscalStartMonth, alertThreshold, rounding, classicDueTotal, reviewThreshold, escalateAfter, crews, rateCalendar, reviewSla, proofKinds, notes, defaultGrade, gradeClerkLimit, aged0to30, aged31to60, aged61, consolidatedGradeDueTotals, consolidatedStatusCounts, scoreMid, scoreHigh, scoreLog, maxOpen, consolidatedOverdueCount, retiredGrades, grades, pendingSla,
                consolidatedSettledTotal, consolidatedOpenTotal, consolidatedCutTotal, policyVersion, policyVersions);
    }

    /** The same sheet with another today shown (a preview shows the sheet's real today). */
    SheetResponse withToday(String sheetToday) {
        return new SheetResponse(id, sheetToday, people, claimedTotal, rates, dueTotal, rateList, periods, roles,
                clerkLimit, floor, terms, overdueCount, overdueTotal, latePct, policyDate, periodNumberingFrom,
                gradeTerms, cap, proofThreshold, permissions, graceDays, delegations, archived, noteThreshold, entryDate,
                settledTotal, openTotal, holidays, gradeGrace, tagDues, voidReasons, gradeProofThreshold, monthDues, settleBatch, templates, pools, pot, parent,
                consolidatedPeopleCount, consolidatedDueTotal, consolidatedOverdueTotal, cutTotal, plans, fiscalStartMonth, alertThreshold, rounding, classicDueTotal, reviewThreshold, escalateAfter, crews, rateCalendar, reviewSla, proofKinds, notes, defaultGrade, gradeClerkLimit, aged0to30, aged31to60, aged61, consolidatedGradeDueTotals, consolidatedStatusCounts, scoreMid, scoreHigh, scoreLog, maxOpen, consolidatedOverdueCount, retiredGrades, grades, pendingSla,
                consolidatedSettledTotal, consolidatedOpenTotal, consolidatedCutTotal, policyVersion, policyVersions);
    }

    /**
     * A preview of the sheet (see {@link SheetStore#preview}): its records as they stand, every figure worked out as
     * if the sheet's today were {@code date}. The today shown is the sheet's real today, which every change uses.
     */
    static SheetResponse preview(String id, SheetStore store, java.time.LocalDate date) {
        SheetStore.View view = store.preview(id, date);
        return of(view.id(), view.store()).withToday(store.today(id).toString());
    }

    /** The same sheet with its consolidated figures. */
    private SheetResponse consolidated(int peopleCount, String due, String overdue, Map<String, String> gradeDues,
            Map<String, Integer> statusCounts, int overdueCountTree, String settledTree, String openTree,
            String cutTree) {
        return new SheetResponse(id, today, people, claimedTotal, rates, dueTotal, rateList, periods, roles,
                clerkLimit, floor, terms, overdueCount, overdueTotal, latePct, policyDate, periodNumberingFrom,
                gradeTerms, cap, proofThreshold, permissions, graceDays, delegations, archived, noteThreshold, entryDate,
                settledTotal, openTotal, holidays, gradeGrace, tagDues, voidReasons, gradeProofThreshold, monthDues, settleBatch, templates, pools, pot, parent,
                peopleCount, due, overdue, cutTotal, plans, fiscalStartMonth, alertThreshold, rounding, classicDueTotal, reviewThreshold, escalateAfter, crews, rateCalendar, reviewSla, proofKinds, notes, defaultGrade, gradeClerkLimit, aged0to30, aged31to60, aged61, gradeDues, statusCounts, scoreMid, scoreHigh, scoreLog, maxOpen, overdueCountTree, retiredGrades, grades, pendingSla,
                settledTree, openTree, cutTree, policyVersion, policyVersions);
    }

    /**
     * The sheet as the store holds it as of a date (see {@link SheetStore#asOf}). Its consolidated figures are
     * dated too: each sheet of the tree as it stood at the end of that date, with the date as its today.
     */
    static SheetResponse asOf(String id, SheetStore store, java.time.LocalDate date) {
        SheetStore.View view = store.asOf(id, date);
        return of(view.id(), view.store()).withId(id);
    }

    /** The sheet as the store holds it now. */
    static SheetResponse of(String id, SheetStore store) {
        return of(id, store, null);
    }

    /** The sheet as the store holds it now, with the figures of the period named {@code live} worked out live. */
    static SheetResponse of(String id, SheetStore store, String live) {
        SheetResponse own = own(id, store, live);
        List<PersonResponse> treePeople = new ArrayList<>(own.people());
        Map<String, BigDecimal> gradeDues = new java.util.LinkedHashMap<>();
        for (String g : own.grades()) {
            gradeDues.put(g, BigDecimal.ZERO.setScale(2));
        }
        Map<String, Integer> statusCounts = new java.util.LinkedHashMap<>();
        for (String st : CONSOLIDATED_STATUSES) {
            statusCounts.put(st, 0);
        }
        addBreakdown(own.people(), gradeDues, statusCounts);
        int overdueCountTree = own.overdueCount();
        java.util.Set<String> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>(store.children(id));
        while (!queue.isEmpty()) {
            String child = queue.poll();
            if (!seen.add(child)) {
                continue;
            }
            SheetStore.View view = store.view(child);
            SheetResponse figures = own(view.id(), view.store(), null);
            treePeople.addAll(figures.people());
            addBreakdown(figures.people(), gradeDues, statusCounts);
            overdueCountTree += figures.overdueCount();
            queue.addAll(store.children(child));
        }
        int count = distinctPeople(treePeople);
        BigDecimal due = trimmedSum(treePeople.stream().filter(p -> p.dueTotal() != null)
                .map(p -> new BigDecimal(p.dueTotal())).toList());
        BigDecimal overdue = trimmedSum(treePeople.stream().map(p -> new BigDecimal(p.overdueTotal())).toList());
        Map<String, String> gradeDueStrings = new java.util.LinkedHashMap<>();
        gradeDues.forEach((g, v) -> gradeDueStrings.put(g, v.setScale(2).toPlainString()));
        return own.consolidated(count, due.setScale(2).toPlainString(), overdue.setScale(2).toPlainString(),
                gradeDueStrings, statusCounts, overdueCountTree,
                trimmedSum(treePeople.stream().map(p -> new BigDecimal(p.settledTotal())).toList()).toPlainString(),
                trimmedSum(treePeople.stream().map(p -> new BigDecimal(p.openTotal())).toList()).toPlainString(),
                trimmedSum(treePeople.stream().map(p -> new BigDecimal(p.cutTotal())).toList()).toPlainString());
    }

    /**
     * How many distinct people the list holds: people whose names or aliases match (stripped, ignoring case) are one
     * person, and so on transitively.
     */
    private static int distinctPeople(List<PersonResponse> people) {
        int[] parent = new int[people.size()];
        for (int i = 0; i < parent.length; i++) {
            parent[i] = i;
        }
        Map<String, Integer> byName = new HashMap<>();
        int groups = people.size();
        for (int i = 0; i < people.size(); i++) {
            PersonResponse p = people.get(i);
            List<String> names = new ArrayList<>();
            names.add(p.name());
            if (p.aliases() != null) {
                names.addAll(p.aliases());
            }
            for (String n : names) {
                if (n == null) {
                    continue;
                }
                String key = n.strip().toLowerCase(java.util.Locale.ROOT);
                Integer other = byName.putIfAbsent(key, i);
                if (other != null) {
                    int a = root(parent, i);
                    int b = root(parent, other);
                    if (a != b) {
                        parent[a] = b;
                        groups--;
                    }
                }
            }
        }
        return groups;
    }

    private static int root(int[] parent, int i) {
        while (parent[i] != i) {
            parent[i] = parent[parent[i]];
            i = parent[i];
        }
        return i;
    }

    private static final List<String> CONSOLIDATED_STATUSES = List.of("DRAFT", "OPEN", "PENDING", "SETTLED", "VOID",
            "REVIEW");

    /**
     * Adds one sheet's people into the consolidated breakdowns: per grade the due-totals of the people on it
     * (retired people left out, those with none skipped), per status the count of claims in it (retired included).
     */
    private static void addBreakdown(List<PersonResponse> people, Map<String, BigDecimal> gradeDues,
            Map<String, Integer> statusCounts) {
        for (PersonResponse p : people) {
            if (!p.retired() && p.dueTotal() != null && p.grade() != null) {
                gradeDues.merge(p.grade(), new BigDecimal(p.dueTotal()), BigDecimal::add);
            }
            for (ClaimResponse c : p.claims()) {
                if (c.status() != null) {
                    statusCounts.merge(c.status(), 1, Integer::sum);
                }
            }
        }
    }

    /** The sheet's own figures (its consolidated figures are its own). */
    private static SheetResponse own(String id, SheetStore store, String live) {
        RateTable rates = store.rates(id);
        LocalDate today = store.today(id);
        BigDecimal limit = store.clerkLimit(id);
        List<Period> periodList = store.periods(id).stream()
                .map(p -> p.name().equals(live) ? p.live() : p).toList();
        List<PoolResponse> pools = withCutHistory(store.pools(id), periodList, today, id, store);
        List<PersonResponse> people = withCutTotals(withPeriods(store.people(id, rates, today), periodList,
                store.closedPersonTotals(id), store.closedPersonCarried(id), store.openings(id), today), pools,
                p -> store.capFor(id, p.claims()));
        BigDecimal total = people.stream().map(p -> new BigDecimal(p.claimed()))
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        BigDecimal due = trimmedSum(people.stream().filter(p -> p.dueTotal() != null)
                .map(p -> new BigDecimal(p.dueTotal())).toList());
        return new SheetResponse(id, today.toString(), people, total.toPlainString(), rates.inForce(today),
                due.toPlainString(), rates.all(), periods(periodList, people, store.fiscalStartMonth(id), store.periodNamesAdded(id)),
                store.roles(id), limit == null ? null : limit.toPlainString(),
                store.floor(id).toPlainString(), store.terms(id),
                people.stream().mapToInt(PersonResponse::overdueCount).sum(),
                trimmedSum(people.stream().map(p -> new BigDecimal(p.overdueTotal())).toList()).toPlainString(),
                store.latePct(id).toPlainString(),
                store.policyDateSet(id) == null ? null : store.policyDateSet(id).toString(),
                store.periodNumberingFrom(id) == null ? null : store.periodNumberingFrom(id).toString(),
                store.gradeTerms(id), store.cap(id) == null ? null : store.cap(id).toPlainString(),
                store.proofThreshold(id, today) == null ? null : store.proofThreshold(id, today).toPlainString(),
                Permissions.of(id, store), store.graceDays(id), store.delegations(id),
                store.archived(id),
                store.noteThreshold(id, today) == null ? null : store.noteThreshold(id, today).toPlainString(),
                store.entryDate(id) == null ? null : store.entryDate(id).toString(),
                trimmedSum(people.stream().map(p -> new BigDecimal(p.settledTotal())).toList()).toPlainString(),
                trimmedSum(people.stream().map(p -> new BigDecimal(p.openTotal())).toList()).toPlainString(),
                store.holidays(id).stream().map(LocalDate::toString).toList(),
                store.gradeGrace(id), tagDues(store.tags(id), people), store.voidReasonCounts(id),
                store.gradeProofThreshold(id), monthDues(people), store.lastSettleBatch(id),
                store.templates(id), pools, store.pot(id) == null ? null : store.pot(id).toPlainString(),
                store.parent(id), 0, null, null,
                trimmedSum(people.stream().map(p -> new BigDecimal(p.cutTotal())).toList()).toPlainString(),
                store.plans(id).stream().map(pl -> PlanResponse.of(pl, today)).toList(), store.fiscalStartMonth(id),
                store.alertThreshold(id) == null ? null : store.alertThreshold(id).toPlainString(),
                store.rounding(id),
                sum(people.stream().filter(p -> p.dueTotal() != null).map(p -> new BigDecimal(p.dueTotal()))
                        .toList()).toPlainString(),
                store.reviewThreshold(id, today) == null ? null : store.reviewThreshold(id, today).toPlainString(),
                store.escalateAfter(id), crews(store.crews(id), people), rates.calendar(today.getYear()), store.reviewSla(id),
                String.join(",", store.proofKindsSetting(id)), store.notes(id), store.defaultGradeSetting(id),
                store.gradeClerkLimit(id),
                sum(people.stream().map(p -> new BigDecimal(p.aged0to30())).toList()).toPlainString(),
                sum(people.stream().map(p -> new BigDecimal(p.aged31to60())).toList()).toPlainString(),
                sum(people.stream().map(p -> new BigDecimal(p.aged61())).toList()).toPlainString(), null, null,
                store.scoreMid(id), store.scoreHigh(id), store.scoreLog(id) ? "on" : "", store.maxOpen(id),
                people.stream().mapToInt(PersonResponse::overdueCount).sum(), store.retiredGrades(id), store.gradeList(id), store.pendingSla(id),
                null, null, null, store.policyVersion(id), policyVersions(store.policyVersions(id), people));
    }

    /**
     * The pools with each member's cut history: for every period whose to-date is on or before the sheet's today, the
     * member's cut as it stood at the end of that period (null when the member, its pool or a cut was not there).
     */
    private static List<PoolResponse> withCutHistory(List<PoolResponse> pools, List<Period> periods, LocalDate today,
            String id, SheetStore store) {
        Map<String, Map<String, String>> fixed = store.fixedPoolCuts(id);
        // a period whose cuts were fixed (closed or soft-closed) shows them from then on, whatever its to-date
        List<Period> ended = periods.stream()
                .filter(p -> !p.to().isAfter(today) || (p.fixed() && fixed.containsKey(p.name()))).toList();
        if (ended.isEmpty() || pools.isEmpty()) {
            return pools;
        }
        List<Map<String, String>> then = new ArrayList<>(); // per ended period: "<pool>\n<member key>" -> cut
        for (Period p : ended) {
            if (p.fixed() && fixed.containsKey(p.name())) {
                then.add(fixed.get(p.name()));
                continue;
            }
            Map<String, String> cuts = new HashMap<>();
            for (PoolResponse pool : store.poolsAsOf(id, p.to())) {
                for (PoolMemberResponse m : pool.members()) {
                    cuts.put(pool.name() + "\n" + m.key(), m.cut());
                }
            }
            then.add(cuts);
        }
        List<PoolResponse> list = new ArrayList<>();
        for (PoolResponse pool : pools) {
            List<PoolMemberResponse> members = new ArrayList<>();
            for (PoolMemberResponse m : pool.members()) {
                List<PoolCutResponse> history = new ArrayList<>();
                for (int i = 0; i < ended.size(); i++) {
                    history.add(new PoolCutResponse(ended.get(i).name(), then.get(i).get(pool.name() + "\n" + m.key())));
                }
                members.add(m.withHistory(history));
            }
            list.add(new PoolResponse(pool.name(), members, pool.totalShare(), pool.balanced()));
        }
        return list;
    }

    /**
     * Each crew with its due-total: its lead's and its members' due-totals added up (a person with none, n/a, is
     * skipped), two decimals.
     */
    private static List<CrewResponse> crews(List<CrewResponse> crews, List<PersonResponse> people) {
        Map<Long, String> dues = new HashMap<>();
        Map<Long, String> grades = new HashMap<>();
        for (PersonResponse p : people) {
            dues.put(p.id(), p.dueTotal());
            grades.put(p.id(), p.grade());
        }
        List<CrewResponse> list = new ArrayList<>();
        for (CrewResponse c : crews) {
            BigDecimal sum = BigDecimal.ZERO.setScale(2);
            List<Long> ids = new ArrayList<>();
            if (c.leadId() != null) {
                ids.add(c.leadId());
            }
            c.members().forEach(m -> ids.add(m.personId()));
            for (Long pid : ids) {
                String due = dues.get(pid);
                if (due != null) {
                    sum = sum.add(new BigDecimal(due));
                }
            }
            String grade = c.leadId() == null ? null : grades.get(c.leadId());
            CrewResponse shown = grade == null ? c
                    : new CrewResponse(c.name(), c.leadId(), c.lead() + " (" + grade + ")", c.members(), c.dueTotal());
            list.add(shown.withDueTotal(sum.setScale(2).toPlainString()));
        }
        return list;
    }

    /**
     * For every tag ever used on the sheet, sorted, the dues of the claims that count which carry it, or whose
     * person carries it (once per claim; a claim with several tags counts in each), two decimals.
     */
    private static List<TagDueResponse> tagDues(List<String> tags, List<PersonResponse> people) {
        Map<String, BigDecimal> sums = new HashMap<>();
        for (PersonResponse p : people) {
            for (ClaimResponse c : p.claims()) {
                if (c.counted() && c.due() != null) {
                    java.util.Set<String> carried = new java.util.TreeSet<>(c.tags());
                    carried.addAll(p.tags());
                    for (String tag : carried) {
                        sums.merge(tag, new BigDecimal(c.due()), BigDecimal::add);
                    }
                }
            }
        }
        return tags.stream().map(t -> new TagDueResponse(t,
                sums.getOrDefault(t, BigDecimal.ZERO).setScale(2).toPlainString())).toList();
    }

    /**
     * For every calendar month (yyyy-mm) any claim on the sheet is dated in, in month order, the dues of the claims
     * dated in it that count, two decimals (0.00 when none counts).
     */
    private static List<MonthDueResponse> monthDues(List<PersonResponse> people) {
        Map<String, BigDecimal> sums = new java.util.TreeMap<>();
        for (PersonResponse p : people) {
            for (ClaimResponse c : p.claims()) {
                if (c.date() == null || c.date().length() < 7) {
                    continue;
                }
                String month = c.date().substring(0, 7);
                BigDecimal add = c.counted() && c.due() != null ? new BigDecimal(c.due()) : BigDecimal.ZERO;
                sums.merge(month, add, BigDecimal::add);
            }
        }
        return sums.entrySet().stream()
                .map(e -> new MonthDueResponse(e.getKey(), e.getValue().setScale(2).toPlainString())).toList();
    }

    /**
     * Each person with their cut total: their cuts across every pool they are a member of, added up (a pool that
     * shows no cut for them adds nothing), two decimals.
     */
    private static List<PersonResponse> withCutTotals(List<PersonResponse> people, List<PoolResponse> pools,
            java.util.function.Function<PersonResponse, BigDecimal> caps) {
        Map<Long, BigDecimal> sums = new HashMap<>();
        for (PoolResponse pool : pools) {
            for (PoolMemberResponse m : pool.members()) {
                if (m.personId() != null && m.cut() != null && !m.cut().isEmpty()) {
                    sums.merge(m.personId(), new BigDecimal(m.cut()), BigDecimal::add);
                }
            }
        }
        return people.stream().map(p -> {
            BigDecimal cut = sums.getOrDefault(p.id(), BigDecimal.ZERO).setScale(2);
            BigDecimal cap = caps.apply(p); // the cap in force on the date of the person's latest claim that counts
            if (cap == null || p.dueTotal() == null) {
                return p.withCutTotal(cut.toPlainString());
            }
            // The cap covers the due-total plus the cut total: the due-total is held to the cap less the cut total
            // (not below 0.00); the excess is how far the figures are above what the cap leaves (the difference
            // between the figures and the due-total shown).
            BigDecimal figures = new BigDecimal(p.dueTotal()).add(new BigDecimal(p.excess())).setScale(2);
            BigDecimal room = cap.subtract(cut).max(BigDecimal.ZERO).setScale(2);
            BigDecimal excess = figures.subtract(room).max(BigDecimal.ZERO).setScale(2);
            return p.withCutTotal(cut.toPlainString(), figures.min(room).toPlainString(), excess.toPlainString());
        }).toList();
    }

    /** The plain sum of the people's figures (not trimmed), two decimals. */
    private static BigDecimal sum(List<BigDecimal> figures) {
        return figures.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add).setScale(2);
    }

    /**
     * The sum of the people's figures, leaving out the single highest and the single lowest when there are three
     * or more figures.
     */
    private static BigDecimal trimmedSum(List<BigDecimal> figures) {
        BigDecimal sum = figures.stream().reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        if (figures.size() >= 3) {
            BigDecimal max = figures.stream().max(BigDecimal::compareTo).orElseThrow();
            BigDecimal min = figures.stream().min(BigDecimal::compareTo).orElseThrow();
            sum = sum.subtract(max).subtract(min);
        }
        return sum.setScale(2);
    }

    /**
     * Each person with their due-total for every period: the dues (as shown now) of their claims whose due-by falls in it that
     * counted by their status at the end of the period's last day (claims with no due skipped), and their carried figure;
     * for a closed or soft-closed period, both as fixed when it was closed (0.00 when none was).
     */
    private static List<PersonResponse> withPeriods(List<PersonResponse> people, List<Period> periods,
            Map<String, Map<Long, BigDecimal>> fixed, Map<String, Map<Long, BigDecimal>> fixedCarried,
            Map<String, Map<Long, BigDecimal>> openings, LocalDate today) {
        List<PersonResponse> list = new ArrayList<>();
        for (PersonResponse p : people) {
            Map<String, BigDecimal> sums = new HashMap<>();
            for (ClaimResponse c : p.claims()) {
                if (c.period() == null || c.due() == null) {
                    continue;
                }
                Period period = periods.stream().filter(x -> x.name().equals(c.period())).findFirst().orElse(null);
                if (period != null && countedAtEnd(c, p, period.to(), today)) {
                    sums.merge(c.period(), new BigDecimal(c.due()), BigDecimal::add);
                }
            }
            List<PersonPeriodResponse> figures = new ArrayList<>();
            for (Period period : periods) {
                BigDecimal total = period.fixed()
                        ? fixed.getOrDefault(period.name(), Map.of()).getOrDefault(p.id(), BigDecimal.ZERO)
                        : sums.getOrDefault(period.name(), BigDecimal.ZERO);
                BigDecimal carried = BigDecimal.ZERO;
                for (ClaimResponse c : p.claims()) {
                    if (c.period() == null || c.due() == null) {
                        continue;
                    }
                    Period from = periods.stream().filter(x -> x.name().equals(c.period())).findFirst().orElse(null);
                    if (from == null || !from.to().isBefore(period.from())) {
                        continue;
                    }
                    String status = statusAtEnd(c, p, period.to(), today);
                    if ("OPEN".equals(status) || "PENDING".equals(status)) {
                        carried = carried.add(new BigDecimal(c.due()));
                    }
                }
                carried = carried.add(openings.getOrDefault(period.name(), Map.of()).getOrDefault(p.id(),
                        BigDecimal.ZERO)); // pasted opening balances
                if (period.fixed()) {
                    Map<Long, BigDecimal> kept = fixedCarried.getOrDefault(period.name(), Map.of());
                    if (!kept.containsKey(p.id())) {
                        carried = BigDecimal.ZERO; // added after the period was fixed
                    } else if (kept.get(p.id()) != null) {
                        carried = kept.get(p.id());
                    }
                }
                figures.add(new PersonPeriodResponse(period.name(), total.setScale(2).toPlainString(),
                        carried.setScale(2).toPlainString()));
            }
            list.add(p.withPeriods(figures));
        }
        return list;
    }

    /**
     * Each person's open figure at the end of the day {@code end}: the dues of their claims belonging to one of
     * {@code periodNames} that count and are OPEN or PENDING then. Person id to figure, in the sheet's person order.
     */
    static Map<Long, BigDecimal> openAtEnd(String id, SheetStore store, java.util.Set<String> periodNames,
            LocalDate end) {
        LocalDate today = store.today(id);
        Map<Long, BigDecimal> out = new java.util.LinkedHashMap<>();
        for (PersonResponse p : store.people(id, store.rates(id), today)) {
            BigDecimal open = BigDecimal.ZERO;
            for (ClaimResponse c : p.claims()) {
                if (c.period() == null || c.due() == null || !periodNames.contains(c.period())) {
                    continue;
                }
                String status = statusAtEnd(c, p, end, today);
                if ("OPEN".equals(status) || "PENDING".equals(status)) {
                    open = open.add(new BigDecimal(c.due()));
                }
            }
            out.put(p.id(), open.setScale(2));
        }
        return out;
    }

    /**
     * Whether a claim counts toward a period ending on {@code end}: by the status its log records at the end of
     * that day (none = added after, so it does not count; a claim from before the log counts as it does now),
     * left out when deferred now or held now by a retirement today has reached (a hold no longer leaves it out) as the live rules say
     * (by its status now).
     */
    private static boolean countedAtEnd(ClaimResponse c, PersonResponse p, LocalDate end, LocalDate today) {
        return statusAtEnd(c, p, end, today) != null;
    }

    /**
     * The status a claim had at the end of the day {@code end} when it counts toward a period ending then (as
     * {@link #countedAtEnd} decides), else null. A claim from before the log gives its status now.
     */
    private static String statusAtEnd(ClaimResponse c, PersonResponse p, LocalDate end, LocalDate today) {
        if (c.log().isEmpty()) {
            return c.counted() ? c.status() : null;
        }
        String status = null;
        for (ClaimLogLine line : c.log()) {
            if (!LocalDate.parse(line.on()).isAfter(end)) {
                status = line.status();
            }
        }
        if (status == null || c.deferred()) {
            return null;
        }
        // Left out as the live rules say: by the claim's status now, as deferred is. Only a person whose
        // retirement date today has reached is held over every claim; a hold no longer takes a claim out.
        boolean heldNow = (SheetStore.retiredBy(p.retiredFrom() == null ? null : LocalDate.parse(p.retiredFrom()), today))
                && !SheetStore.counts(c.status(), SheetStore.bound(c.status(), c.stated()), true)
                && SheetStore.counts(c.status(), SheetStore.bound(c.status(), c.stated()), false);
        return !heldNow && SheetStore.counts(status, false, false) ? status : null;
    }

    /**
     * Each period with the sum of the people's due-totals for it, and its classic due-total: the dues (as shown now)
     * of the claims whose due-by falls in it that count by their status now (OPEN, PENDING or SETTLED), or for a
     * closed period the figure fixed when it was closed.
     */
    private static List<PeriodResponse> periods(List<Period> periods, List<PersonResponse> people,
            int fiscalStartMonth, List<String> added) {
        Map<String, BigDecimal> sums = new HashMap<>();
        Map<String, BigDecimal> classic = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        for (PersonResponse p : people) {
            for (PersonPeriodResponse f : p.periods()) {
                sums.merge(f.name(), new BigDecimal(f.dueTotal()), BigDecimal::add);
            }
            for (ClaimResponse c : p.claims()) {
                if (c.period() != null && !"VOID".equals(c.status()) && !"DELETED".equals(c.status())) {
                    counts.merge(c.period(), 1, Integer::sum);
                }
                if (c.period() != null && c.due() != null && c.counted()) {
                    classic.merge(c.period(), new BigDecimal(c.due()), BigDecimal::add);
                }
            }
        }
        List<PeriodResponse> list = new ArrayList<>();
        for (Period p : periods) {
            BigDecimal total = sums.getOrDefault(p.name(), BigDecimal.ZERO);
            list.add(new PeriodResponse(p.name(), p.from().toString(), p.to().toString(),
                    total.setScale(2).toPlainString(), p.closed(), p.soft(),
                    FiscalYears.name(p.from(), fiscalStartMonth), p.cap(),
                    ((p.closed() || p.soft()) && p.closedTotal() != null ? p.closedTotal()
                            : classic.getOrDefault(p.name(), BigDecimal.ZERO)).setScale(2).toPlainString(), p.locked(),
                    added.indexOf(p.name()), counts.getOrDefault(p.name(), 0)));
        }
        return list;
    }

    /**
     * The policy versions, oldest first, each with how many of the people's claims fall under it and the due of
     * those of them that count toward the live totals, added up.
     */
    private static List<PolicyVersionResponse> policyVersions(List<SheetStore.PolicyVersion> versions,
            List<PersonResponse> people) {
        Map<Integer, Integer> counts = new HashMap<>();
        Map<Integer, BigDecimal> dues = new HashMap<>();
        for (PersonResponse p : people) {
            for (ClaimResponse c : p.claims()) {
                counts.merge(c.policy(), 1, Integer::sum);
                if (c.counted() && c.due() != null) {
                    dues.merge(c.policy(), new BigDecimal(c.due()), BigDecimal::add);
                }
            }
        }
        return versions.stream().map(v -> new PolicyVersionResponse(v.version(),
                v.from() == null ? null : v.from().toString(), v.key(), v.value(),
                counts.getOrDefault(v.version(), 0),
                dues.getOrDefault(v.version(), BigDecimal.ZERO).setScale(2, java.math.RoundingMode.HALF_UP)
                        .toPlainString())).toList();
    }
}
