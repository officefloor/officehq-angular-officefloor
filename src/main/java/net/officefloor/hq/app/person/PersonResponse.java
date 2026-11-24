package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.period.Period;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.statement.Statement;

/** A person with their claims (newest first), claimed: the sum of the amounts of their
 *  claims that count (OPEN, PENDING and SETTLED), leaving out corrections (claims that correct another), and
 *  dueTotal: the sum of the (already rounded) due figures of their claims that count, skipping those
 *  that are n/a (0.00 when none); "n/a" when no rate of their grade is in force on the sheet's today,
 *  unless a counting settled or stated claim keeps a fixed figure, or a counting claim dated under
 *  another of their grades has a rate. The grade is the one in force on the sheet's today. Each claim's due uses the rate in
 *  force on the claim's date. statementCount is how many statements were taken of the person;
 *  statedTotal and statementDate are the last statement's due-total and the sheet's today when it
 *  was taken ("" when none was). retired is yes once a retirement date is set (whatever the date),
 *  retiredFrom that date ("" when none). hold is yes while the person has any hold (holds lists them): a hold takes nothing
 *  out of any total (their claims, and held claims, count as any other); it only takes them out of pool cuts. overdueCount is how
 *  many of their claims that count are overdue, overdueTotal the sum of those claims' due figures,
 *  skipping those that are n/a (two decimals). A claim's due includes its late charge while
 *  it is overdue. patrons are the names of the people they named as patrons (sorted, comma and
 *  space separated) and backing the sum of those patrons' recent SETTLED claims' frozen figures (see
 *  {@link #withPatrons}). excess is how far the sum of their due figures is above the sheet's
 *  cap in force on the date of their latest claim that counts (see {@link #capFor}) less their cut total (0.00 when not, see {@link #withCap}). terms are the person's own terms in days ("" when none). periodTotals are their due-totals for each of the
 *  sheet's periods (see {@link #withPeriodTotals}). active is yes when they have an OPEN or PENDING
 *  claim that counts dated within the 30 days up to and including the sheet's today, else no.
 *  aged0to30, aged31to60 and aged61 split the due of their OPEN and PENDING claims that count by
 *  age on the sheet's today (see {@link #aged}). settledTotal is the due of their SETTLED claims that
 *  count (at their frozen figures, corrections included) and openTotal the due of their OPEN and
 *  PENDING claims that count, each skipping n/a (two decimals): together they make the due-total
 *  before the cap (see {@link #statusTotal}). contact is the person's contact ("" when none). aliases are the
 *  person's aliases, sorted as names are compared, comma and space separated ("" when none). origin is
 *  the id of the sheet the person was transferred from ("" for a person never transferred). retirements are
 *  the person's past retirements, one "from to to" line each, in the order they were unretired. tags are the
 *  person's tags sorted, comma and space separated ("" when none). snapshots are the person's snapshot
 *  lines, "<the day being left> <due-total>", one per SNAPSHOT written for them, oldest first. statementLines
 *  are the person's standing statements, "<statement date> <due-total>", oldest made first (by the day
 *  each was made, then in the order kept; those a merge or transfer brought over fall in among them by
 *  that day). flag is the reason of the person's flag while it is in force on the sheet's today (on or
 *  before its until-date), else "". approver is the user who may approve or reject the person's PENDING
 *  claims as a steward may ("" when none). scoreSettledTotal is the settled figure the score uses: the due of
 *  their SETTLED claims that count and correct nothing (corrections left out), skipping n/a (two decimals). */
public record PersonResponse(long id, String name, String grade, long version, String claimed, List<ClaimResponse> claims,
        String dueTotal, int statementCount, String statedTotal, String statementDate,
        String retired, String retiredFrom, String hold, int overdueCount, String overdueTotal,
        String patrons, String backing, List<HoldRow> holds, String excess, List<PeriodTotal> periodTotals, String terms, String active,
        String aged0to30, String aged31to60, String aged61, String settledTotal, String openTotal, String contact, String aliases,
        String origin, List<String> retirements, String tags, List<String> snapshots, List<String> statementLines, String flag, String approver, String scoreSettledTotal, List<String> timeline) {

    /** The person's due-total for one of the sheet's periods: the period's name and the due of their
     *  claims that count whose due-by falls in it, skipping n/a (two decimals; the figure fixed when the period was
     *  closed, once closed). carried is the due of their counting claims belonging to a period ending
     *  before this one starts that were still OPEN or PENDING at the end of its last day (two decimals). */
    public record PeriodTotal(String period, String dueTotal, String carried) {
    }

    /** The person with their due-totals for the sheet's periods. */
    public PersonResponse withPeriodTotals(List<PeriodTotal> totals) {
        return new PersonResponse(id, name, grade, version, claimed, claims, dueTotal, statementCount, statedTotal,
                statementDate, retired, retiredFrom, hold, overdueCount, overdueTotal, patrons, backing, holds, excess,
                totals, terms, active, aged0to30, aged31to60, aged61, settledTotal, openTotal, contact, aliases, origin, retirements, tags, snapshots, statementLines, flag, approver, scoreSettledTotal, timeline);
    }

    /** The person with their claims as shown (with their holders) and their due-, settled- and open-totals
     *  moved by the claim shares (see {@link net.officefloor.hq.app.sheet.ClaimShares}). */
    public PersonResponse withShared(List<ClaimResponse> shownClaims, String due, String settled, String open) {
        return new PersonResponse(id, name, grade, version, claimed, shownClaims, due, statementCount, statedTotal,
                statementDate, retired, retiredFrom, hold, overdueCount, overdueTotal, patrons, backing, holds, excess,
                periodTotals, terms, active, aged0to30, aged31to60, aged61, settled, open, contact, aliases, origin, retirements, tags, snapshots, statementLines, flag, approver, scoreSettledTotal, timeline);
    }

    /** One of the person's holds: from (yyyy-MM-dd, "" for the beginning of time) to (yyyy-MM-dd,
     *  "" when open-ended). */
    public record HoldRow(String from, String to) {
        boolean covers(LocalDate date) {
            return (from.isEmpty() || !date.isBefore(LocalDate.parse(from)))
                    && (to.isEmpty() || !date.isAfter(LocalDate.parse(to)));
        }
    }

    /** Whether this person's retirement date is reached on {@code today} (today on or after it). */
    public boolean retiredOn(LocalDate today) {
        return !retiredFrom.isEmpty() && today != null && !today.isBefore(LocalDate.parse(retiredFrom));
    }

    /** Whether the shown {@code claim} of this person counts toward live totals on the sheet's
     *  {@code today}: its status counts, and once the person's retirement date is reached, a statement
     *  binds it when OPEN or PENDING. A hold does not take it out. */
    public boolean counts(ClaimResponse claim, LocalDate today) {
        net.officefloor.hq.app.claim.ClaimStatus status = net.officefloor.hq.app.claim.ClaimStatus.valueOf(claim.status());
        boolean bound = "yes".equals(claim.stated());
        if ("yes".equals(claim.deferred())) {
            return false;
        }
        return status.countsFor(!bound && retiredOn(today));
    }

    private static final java.util.regex.Pattern LOG_LINE =
            java.util.regex.Pattern.compile("^([A-Z]+) by .* on (\\d{4}-\\d{2}-\\d{2}) due=.*$");

    /** The status the shown {@code claim} had at the end of {@code end}, as its status log records it
     *  (the last line dated on or before it); null when it had none then (added after it). A claim
     *  with no log at all (older than the log) is taken to have its status now. */
    public static net.officefloor.hq.app.claim.ClaimStatus statusAsOf(ClaimResponse claim, LocalDate end) {
        if (claim.log() == null || claim.log().isEmpty()) {
            return net.officefloor.hq.app.claim.ClaimStatus.valueOf(claim.status());
        }
        net.officefloor.hq.app.claim.ClaimStatus status = null;
        for (String line : claim.log()) {
            java.util.regex.Matcher m = LOG_LINE.matcher(line);
            if (m.matches() && !LocalDate.parse(m.group(2)).isAfter(end)) {
                status = net.officefloor.hq.app.claim.ClaimStatus.valueOf(m.group(1));
            }
        }
        return status;
    }

    /** Whether the shown {@code claim} of this person counts toward a period ending {@code end}: by the
     *  status it had at the end of that day (see {@link #statusAsOf}), a deferred claim left out, and a
     *  claim still open now (OPEN or PENDING), unbound and of a person whose
     *  retirement date is reached on the sheet's {@code today}, left out as the live rules say. */
    public boolean countsAsOf(ClaimResponse claim, LocalDate end, LocalDate today) {
        net.officefloor.hq.app.claim.ClaimStatus status = statusAsOf(claim, end);
        if (status == null || "yes".equals(claim.deferred())) {
            return false;
        }
        net.officefloor.hq.app.claim.ClaimStatus now = net.officefloor.hq.app.claim.ClaimStatus.valueOf(claim.status());
        boolean bound = "yes".equals(claim.stated());
        if (now.isOpen() && !bound && retiredOn(today)) {
            return false; // a retirement reached takes a claim still open out of totals (a hold does not)
        }
        return status.counts();
    }

    /** The person with their {@code patrons} (in the order they were named) and backing. Each patron
     *  carries a share: 100.00 split equally, each rounded half to even to two decimals, with the
     *  remainder given to the first-named. The patrons show as "<name> (<grade>) <share>", sorted by name, comma
     *  and space separated. Backing is the sum over the patrons of the patron's figure (their SETTLED
     *  claims dated within the 90 days up to and including the sheet's {@code today}, each at its
     *  frozen (settled) figure, skipping n/a) times their share / 100, rounded half to even. */
    /** The name as the screen shows it: "<name> (<grade in force on the sheet's today>)". */
    public String shownName() {
        return name + " (" + grade + ")";
    }

    public PersonResponse withPatrons(List<PersonResponse> patronsOf, LocalDate today) {
        List<BigDecimal> shares = shares(patronsOf.size());
        List<String[]> entries = new java.util.ArrayList<>();
        for (int i = 0; i < patronsOf.size(); i++) {
            entries.add(new String[] { patronsOf.get(i).name(), shares.get(i).toPlainString(), patronsOf.get(i).shownName() });
        }
        String names = entries.stream()
                .sorted(java.util.Comparator.comparing((String[] e) -> e[0].toLowerCase(java.util.Locale.ROOT))
                        .thenComparing(e -> e[0]))
                .map(e -> e[2] + " " + e[1])
                .collect(java.util.stream.Collectors.joining(", "));
        LocalDate from = today == null ? null : today.minusDays(89);
        BigDecimal backingSum = BigDecimal.ZERO;
        if (today != null) {
            for (int i = 0; i < patronsOf.size(); i++) {
                BigDecimal figure = patronsOf.get(i).claims().stream()
                        .filter(c -> "SETTLED".equals(c.status()) && !"n/a".equals(c.due()))
                        .filter(c -> {
                            LocalDate d = LocalDate.parse(c.date());
                            return !d.isBefore(from) && !d.isAfter(today);
                        })
                        .map(c -> new BigDecimal(c.due())).reduce(BigDecimal.ZERO, BigDecimal::add);
                backingSum = backingSum.add(figure.multiply(shares.get(i)).divide(BigDecimal.valueOf(100)));
            }
        }
        BigDecimal backingTotal = backingSum.setScale(2, java.math.RoundingMode.HALF_EVEN);
        return new PersonResponse(id, name, grade, version, claimed, claims, dueTotal, statementCount, statedTotal,
                statementDate, retired, retiredFrom, hold, overdueCount, overdueTotal, names,
                backingTotal.toPlainString(), holds, excess, periodTotals, terms, active, aged0to30, aged31to60, aged61, settledTotal, openTotal, contact, aliases, origin, retirements, tags, snapshots, statementLines, flag, approver, scoreSettledTotal, timeline);
    }

    /** Shares of 100.00 among {@code n} patrons in the order they were named: each the equal split
     *  rounded half to even to two decimals, the first-named also taking the remainder. */
    public static List<BigDecimal> shares(int n) {
        List<BigDecimal> out = new java.util.ArrayList<>();
        if (n == 0) {
            return out;
        }
        BigDecimal hundred = new BigDecimal("100.00");
        BigDecimal each = hundred.divide(BigDecimal.valueOf(n), 2, java.math.RoundingMode.HALF_EVEN);
        BigDecimal rest = each.multiply(BigDecimal.valueOf(n - 1));
        out.add(hundred.subtract(rest).setScale(2));
        for (int i = 1; i < n; i++) {
            out.add(each);
        }
        return out;
    }

    /** The cap that applies to {@code person}: the one in force on the date of their latest claim among
     *  {@code claims} that counts on the sheet's today, or on the sheet's today when none counts (null: no cap). */
    public static BigDecimal capFor(Person person, List<Claim> claims, Sheet sheet) {
        LocalDate today = sheet.getToday();
        LocalDate latest = person == null ? null : claims.stream()
                .filter(c -> c.countsFor(person, today))
                .map(Claim::getDate)
                .max(LocalDate::compareTo).orElse(null);
        return sheet.capOn(latest != null ? latest : today);
    }

    /** The person with their due-total held to the sheet's {@code cap} (null: no cap) less their
     *  {@code cutTotal} (not below 0.00): above that limit, the due-total shows the limit and excess what
     *  the due-total exceeds it by; otherwise excess is 0.00. An n/a due-total is not capped. */
    public PersonResponse withCap(BigDecimal cap, BigDecimal cutTotal) {
        if (cap == null || "n/a".equals(dueTotal)) {
            return this;
        }
        BigDecimal limit = cap.subtract(cutTotal == null ? BigDecimal.ZERO : cutTotal).max(BigDecimal.ZERO);
        BigDecimal sum = new BigDecimal(dueTotal);
        if (sum.compareTo(limit) <= 0) {
            return this;
        }
        return new PersonResponse(id, name, grade, version, claimed, claims, limit.setScale(2).toPlainString(),
                statementCount, statedTotal, statementDate, retired, retiredFrom, hold, overdueCount, overdueTotal,
                patrons, backing, holds, sum.subtract(limit).setScale(2).toPlainString(), periodTotals, terms, active, aged0to30, aged31to60, aged61, settledTotal, openTotal, contact, aliases, origin, retirements, tags, snapshots, statementLines, flag, approver, scoreSettledTotal, timeline);
    }

    /** {@code claims} are the person's claims, newest first; {@code rates} are the sheet's rates;
     *  {@code statements} are the person's statements in the order they were taken; each claim shows
     *  the name of the {@code periods} one containing its date. Each claim's floor, late percent and
     *  terms are the {@code sheet}'s in force on its date; the grade, rate and overdue are as of the
     *  sheet's today. */
    public static PersonResponse from(Person person, List<Claim> claims, List<Rate> rates, Sheet sheet,
            List<Statement> statements, List<Period> periods) {
        LocalDate today = sheet.getToday();
        List<Claim> overdue = claims.stream()
                .filter(c -> c.countsFor(person, sheet.getToday()) && ClaimResponse.isOverdue(c, sheet, person.gradeOn(c.getDate()))).toList();
        BigDecimal overdueTotal = overdue.stream()
                .map(c -> ClaimResponse.shownDue(c, Rate.pctFor(rates, person.gradeOn(c.getDate()), c), sheet,
                        person.gradeOn(c.getDate())))
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
        Statement last = statements.isEmpty() ? null : statements.get(statements.size() - 1);
        BigDecimal claimed = claimed(person, claims, sheet);
        BigDecimal pct = Rate.pctOn(rates, person.gradeOn(today), today);
        return new PersonResponse(person.getId(), person.getName(), person.gradeOn(today), person.getVersion(),
                claimed.toPlainString(),
                claims.stream().map(c -> ClaimResponse.from(c, Rate.pctFor(rates, person.gradeOn(c.getDate()), c),
                        sheet, Period.nameOn(periods, ClaimResponse.dueBy(c, sheet)), person.gradeOn(c.getDate()))).toList(),
                dueTotal(person, claims, rates, pct, sheet), statements.size(),
                last == null ? "" : last.getDueTotal(), last == null ? "" : last.getTakenOn().toString(),
                person.isRetired() ? "yes" : "no",
                person.isRetired() ? person.getRetiredFrom().toString() : "",
                person.isHeld() ? "yes" : "no", overdue.size(), overdueTotal.toPlainString(), "", "0.00",
                person.getHolds().stream().map(h -> new HoldRow(h.getFrom() == null ? "" : h.getFrom().toString(),
                        h.getTo() == null ? "" : h.getTo().toString())).toList(), "0.00", List.of(),
                person.ownTermsOn(today) == null ? "" : person.ownTermsOn(today).toString(),
                isActive(person, claims, today) ? "yes" : "no",
                aged(person, claims, rates, sheet, 0, 30), aged(person, claims, rates, sheet, 31, 60),
                aged(person, claims, rates, sheet, 61, Long.MAX_VALUE),
                statusTotal(person, claims, rates, sheet, false), statusTotal(person, claims, rates, sheet, true),
                person.getContact() == null ? "" : person.getContact(), person.aliasesShown(),
                person.getOrigin() == null ? "" : person.getOrigin(),
                person.getPastRetirements().stream().map(PastRetirement::line).toList(),
                net.officefloor.hq.app.claim.ClaimTags.shown(person.getTags()), person.snapshotLines(),
                statementLines(statements), person.flagShownOn(today),
                person.getApprover() == null ? "" : person.getApprover(),
                scoreSettledTotal(person, claims, rates, sheet), timeline(person, claims));
    }

    /** The person's timeline: one line per dated thing about them, by date; on one date their grade
     *  changes, then claims (by their line's text), then holds, then retirements, then unretirements:
     *  "<date> grade <grade>", "<date> claim <amount> <status>", "<date> hold[ to <date>]",
     *  "<date> retired", "<date> unretired". Undated things (a first grade, a hold from the beginning
     *  of time) are left out. */
    static List<String> timeline(Person person, List<Claim> claims) {
        record Entry(LocalDate date, int kind, long seq, String line) {
        }
        List<Entry> entries = new java.util.ArrayList<>();
        for (PersonGrade g : person.getGrades()) {
            if (g.getFrom() != null) {
                entries.add(new Entry(g.getFrom(), 0, 0, g.getFrom() + " grade " + g.getGrade()));
            }
        }
        for (Claim c : claims) {
            entries.add(new Entry(c.getDate(), 1, c.getId() == null ? 0 : c.getId(),
                    c.getDate() + " claim " + c.getAmount().setScale(2, java.math.RoundingMode.HALF_EVEN).toPlainString()
                            + " " + c.getStatus().name()));
        }
        long i = 0;
        for (PersonHold h : person.getHolds()) {
            if (h.getFrom() != null) {
                entries.add(new Entry(h.getFrom(), 2, i++,
                        h.getFrom() + " hold" + (h.getTo() == null ? "" : " to " + h.getTo())));
            }
        }
        i = 0;
        for (PastRetirement r : person.getPastRetirements()) {
            entries.add(new Entry(r.getFrom(), 3, i++, r.getFrom() + " retired"));
            entries.add(new Entry(r.getTo(), 4, i, r.getTo() + " unretired"));
        }
        if (person.getRetiredFrom() != null) {
            entries.add(new Entry(person.getRetiredFrom(), 3, i, person.getRetiredFrom() + " retired"));
        }
        return entries.stream()
                .sorted(java.util.Comparator.comparing(Entry::date).thenComparingInt(Entry::kind)
                        .thenComparing(e -> e.kind() == 1 ? e.line() : "").thenComparingLong(Entry::seq))
                .map(Entry::line).toList();
    }

    /** The person's statements as "<statement date> <due-total>" lines, oldest made first: by the day
     *  each was made (the sheet's today then; a statement taken as of an earlier date is made on the day
     *  it was taken), a stable sort of the kept order, so those made on one day stay in the order kept. */
    static List<String> statementLines(List<Statement> statements) {
        return statements.stream()
                .sorted(java.util.Comparator.comparing(Statement::getMadeOn))
                .map(s -> s.getTakenOn() + " " + s.getDueTotal()).toList();
    }

    /** The sum of the due figures (skipping n/a, two decimals) of the person's OPEN and PENDING claims
     *  that count whose age on the sheet's today (days from the claim's date) is within
     *  {@code from}..{@code to}; a claim dated after today is aged 0. */
    public static String aged(Person person, List<Claim> claims, List<Rate> rates, Sheet sheet, long from, long to) {
        LocalDate today = sheet.getToday();
        if (today == null) {
            return "0.00";
        }
        return claims.stream()
                .filter(c -> c.getStatus().isOpen() && c.countsFor(person, today))
                .filter(c -> {
                    long age = Math.max(0, java.time.temporal.ChronoUnit.DAYS.between(c.getDate(), today));
                    return age >= from && age <= to;
                })
                .map(c -> ClaimResponse.shownDue(c, Rate.pctFor(rates, person.gradeOn(c.getDate()), c), sheet,
                        person.gradeOn(c.getDate())))
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2).toPlainString();
    }

    /** The sum of the due figures (skipping n/a, two decimals) of the person's claims that count that
     *  are OPEN or PENDING ({@code open}) or SETTLED (not {@code open}). */
    public static String statusTotal(Person person, List<Claim> claims, List<Rate> rates, Sheet sheet, boolean open) {
        return claims.stream()
                .filter(c -> c.countsFor(person, sheet.getToday()))
                .filter(c -> open ? c.getStatus().isOpen()
                        : c.getStatus() == net.officefloor.hq.app.claim.ClaimStatus.SETTLED)
                .map(c -> ClaimResponse.shownDue(c, Rate.pctFor(rates, person.gradeOn(c.getDate()), c), sheet,
                        person.gradeOn(c.getDate())))
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2).toPlainString();
    }

    /** The due (skipping n/a, two decimals) of the person's SETTLED claims that count and correct
     *  nothing: the settled figure the person's score uses. */
    public static String scoreSettledTotal(Person person, List<Claim> claims, List<Rate> rates, Sheet sheet) {
        return claims.stream()
                .filter(c -> c.countsFor(person, sheet.getToday()))
                .filter(c -> c.getStatus() == net.officefloor.hq.app.claim.ClaimStatus.SETTLED && c.getCorrects() == null)
                .map(c -> ClaimResponse.shownDue(c, Rate.pctFor(rates, person.gradeOn(c.getDate()), c), sheet,
                        person.gradeOn(c.getDate())))
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2).toPlainString();
    }

    /** Whether the person is active: they have an OPEN or PENDING claim that counts, dated within the
     *  30 days up to and including the sheet's {@code today}. */
    public static boolean isActive(Person person, List<Claim> claims, LocalDate today) {
        if (today == null) {
            return false;
        }
        LocalDate from = today.minusDays(29);
        return claims.stream().anyMatch(c -> c.getStatus().isOpen() && c.countsFor(person, today)
                && !c.getDate().isBefore(from) && !c.getDate().isAfter(today));
    }

    private static String dueTotal(Person person, List<Claim> claims, List<Rate> rates, BigDecimal pctToday,
            Sheet sheet) {
        LocalDate today = sheet.getToday();
        List<Claim> counting = claims.stream().filter(c -> c.countsFor(person, sheet.getToday())).toList();
        // n/a when no rate of today's grade is in force, unless a claim keeps a fixed figure or one
        // dated under another grade has a rate of that grade, or one dated by today had a rate on its
        // date (a rate since ended by its to-date)
        String gradeToday = person.gradeOn(today);
        if (pctToday == null && counting.stream()
                .noneMatch(c -> c.getSettledDue() != null || (c.isBound() && c.getStatedDue() != null)
                        || ((!gradeToday.equals(person.gradeOn(c.getDate())) || !c.getDate().isAfter(today))
                                && Rate.pctFor(rates, person.gradeOn(c.getDate()), c) != null))) {
            return "n/a";
        }
        return counting.stream()
                .map(c -> ClaimResponse.shownDue(c, Rate.pctFor(rates, person.gradeOn(c.getDate()), c), sheet,
                        person.gradeOn(c.getDate())))
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2).toPlainString();
    }

    /** The sum of the amounts of the person's claims that count toward claimed (OPEN, PENDING and SETTLED,
     *  held or not; see {@link Claim#countsInClaimedFor}), leaving out corrections (claims that correct another), with two decimals. */
    public static BigDecimal claimed(Person person, List<Claim> claims, Sheet sheet) {
        return claims.stream().filter(c -> c.countsInClaimedFor(person, sheet.getToday()) && c.getCorrects() == null).map(Claim::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
    }
}
