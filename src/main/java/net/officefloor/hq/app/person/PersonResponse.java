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
 *  claims that count (OPEN, PENDING and SETTLED), and
 *  dueTotal: the sum of the (already rounded) due figures of their claims that count, skipping those
 *  that are n/a (0.00 when none); "n/a" when no rate of their grade is in force on the sheet's today,
 *  unless a counting settled or stated claim keeps a fixed figure, or a counting claim dated under
 *  another of their grades has a rate. The grade is the one in force on the sheet's today. Each claim's due uses the rate in
 *  force on the claim's date. statementCount is how many statements were taken of the person;
 *  statedTotal and statementDate are the last statement's due-total and the sheet's today when it
 *  was taken ("" when none was). retired is yes once a retirement date is set (whatever the date),
 *  retiredFrom that date ("" when none). hold is yes while the person has any hold (holds lists them): their OPEN claims
 *  dated within a hold, unless a statement binds them, count in neither claimed nor dueTotal (their SETTLED claims still do). overdueCount is how
 *  many of their claims that count are overdue, overdueTotal the sum of those claims' due figures,
 *  skipping those that are n/a (two decimals). A claim's due includes its late charge while
 *  it is overdue. patrons are the names of the people they named as patrons (sorted, comma and
 *  space separated) and backing those patrons' due-totals added up, skipping n/a (see
 *  {@link #withPatrons}). excess is how far the sum of their due figures is above the sheet's
 *  cap (0.00 when not, see {@link #withCap}). periodTotals are their due-totals for each of the
 *  sheet's periods (see {@link #withPeriodTotals}). */
public record PersonResponse(long id, String name, String grade, long version, String claimed, List<ClaimResponse> claims,
        String dueTotal, int statementCount, String statedTotal, String statementDate,
        String retired, String retiredFrom, String hold, int overdueCount, String overdueTotal,
        String patrons, String backing, List<HoldRow> holds, String excess, List<PeriodTotal> periodTotals) {

    /** The person's due-total for one of the sheet's periods: the period's name and the due of their
     *  claims that count dated in it, skipping n/a (two decimals; the figure fixed when the period was
     *  closed, once closed). */
    public record PeriodTotal(String period, String dueTotal) {
    }

    /** The person with their due-totals for the sheet's periods. */
    public PersonResponse withPeriodTotals(List<PeriodTotal> totals) {
        return new PersonResponse(id, name, grade, version, claimed, claims, dueTotal, statementCount, statedTotal,
                statementDate, retired, retiredFrom, hold, overdueCount, overdueTotal, patrons, backing, holds, excess,
                totals);
    }

    /** One of the person's holds: from (yyyy-MM-dd, "" for the beginning of time) to (yyyy-MM-dd,
     *  "" when open-ended). */
    public record HoldRow(String from, String to) {
        boolean covers(LocalDate date) {
            return (from.isEmpty() || !date.isBefore(LocalDate.parse(from)))
                    && (to.isEmpty() || !date.isAfter(LocalDate.parse(to)));
        }
    }

    /** Whether the shown {@code claim} of this person counts toward live totals: its status counts,
     *  and when OPEN or PENDING and dated within a hold, a statement binds it. */
    public boolean counts(ClaimResponse claim) {
        net.officefloor.hq.app.claim.ClaimStatus status = net.officefloor.hq.app.claim.ClaimStatus.valueOf(claim.status());
        boolean bound = "yes".equals(claim.stated()) && status != net.officefloor.hq.app.claim.ClaimStatus.PENDING;
        LocalDate date = LocalDate.parse(claim.date());
        return status.countsFor(!bound && holds.stream().anyMatch(h -> h.covers(date)));
    }

    /** The person with their {@code patrons}' names (sorted, comma and space separated) and backing:
     *  those patrons' due-totals added up, skipping n/a (0.00 with no patrons). */
    public PersonResponse withPatrons(List<PersonResponse> patronsOf) {
        String names = patronsOf.stream().map(PersonResponse::name)
                .sorted(java.util.Comparator.comparing((String n) -> n.toLowerCase(java.util.Locale.ROOT))
                        .thenComparing(java.util.Comparator.naturalOrder()))
                .collect(java.util.stream.Collectors.joining(", "));
        BigDecimal backingTotal = patronsOf.stream().map(PersonResponse::dueTotal).filter(d -> !"n/a".equals(d))
                .map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
        return new PersonResponse(id, name, grade, version, claimed, claims, dueTotal, statementCount, statedTotal,
                statementDate, retired, retiredFrom, hold, overdueCount, overdueTotal, names,
                backingTotal.toPlainString(), holds, excess, periodTotals);
    }

    /** The person with their due-total held to the sheet's {@code cap} (null: no cap): above it, the
     *  due-total shows the cap and excess the difference; otherwise excess is 0.00. An n/a due-total
     *  is not capped. */
    public PersonResponse withCap(BigDecimal cap) {
        if (cap == null || "n/a".equals(dueTotal)) {
            return this;
        }
        BigDecimal sum = new BigDecimal(dueTotal);
        if (sum.compareTo(cap) <= 0) {
            return this;
        }
        return new PersonResponse(id, name, grade, version, claimed, claims, cap.setScale(2).toPlainString(),
                statementCount, statedTotal, statementDate, retired, retiredFrom, hold, overdueCount, overdueTotal,
                patrons, backing, holds, sum.subtract(cap).setScale(2).toPlainString(), periodTotals);
    }

    /** {@code claims} are the person's claims, newest first; {@code rates} are the sheet's rates;
     *  {@code statements} are the person's statements in the order they were taken. */
    public static PersonResponse from(Person person, List<Claim> claims, List<Rate> rates, LocalDate today,
            BigDecimal floor, List<Statement> statements) {
        return from(person, claims, rates, today, floor, statements, List.of());
    }

    /** As above, each claim showing the name of the {@code periods} one containing its date. */
    public static PersonResponse from(Person person, List<Claim> claims, List<Rate> rates, LocalDate today,
            BigDecimal floor, List<Statement> statements, List<Period> periods) {
        return from(person, claims, rates, today, floor, statements, periods, Sheet.DEFAULT_TERMS);
    }

    /** As above, with the sheet's {@code terms}: a claim's due-by is its date plus that many days. */
    public static PersonResponse from(Person person, List<Claim> claims, List<Rate> rates, LocalDate today,
            BigDecimal floor, List<Statement> statements, List<Period> periods, int terms) {
        return from(person, claims, rates, today, floor, statements, periods, terms, Sheet.DEFAULT_LATE_PCT);
    }

    /** As above, with the sheet's {@code latePct}: an overdue claim's due (and so every total it
     *  counts in) carries its late charge. */
    public static PersonResponse from(Person person, List<Claim> claims, List<Rate> rates, LocalDate today,
            BigDecimal floor, List<Statement> statements, List<Period> periods, int terms, BigDecimal latePct) {
        return from(person, claims, rates, today, floor, statements, periods, terms, latePct, today);
    }

    /** As above, with the sheet's policy date in force ({@code policyDate}): it decides how each
     *  claim's live figures round. */
    public static PersonResponse from(Person person, List<Claim> claims, List<Rate> rates, LocalDate today,
            BigDecimal floor, List<Statement> statements, List<Period> periods, int terms, BigDecimal latePct,
            LocalDate policyDate) {
        List<Claim> overdue = claims.stream()
                .filter(c -> c.countsFor(person) && ClaimResponse.isOverdue(c, terms, today)).toList();
        BigDecimal overdueTotal = overdue.stream()
                .map(c -> ClaimResponse.shownDue(c, Rate.pctOn(rates, person.gradeOn(c.getDate()), c.getDate()), floor,
                        terms, today, latePct, policyDate))
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
        Statement last = statements.isEmpty() ? null : statements.get(statements.size() - 1);
        BigDecimal claimed = claimed(person, claims);
        BigDecimal pct = Rate.pctOn(rates, person.gradeOn(today), today);
        return new PersonResponse(person.getId(), person.getName(), person.gradeOn(today), person.getVersion(),
                claimed.toPlainString(),
                claims.stream().map(c -> ClaimResponse.from(c, Rate.pctOn(rates, person.gradeOn(c.getDate()), c.getDate()), floor,
                        Period.nameOn(periods, c.getDate()), terms, today, latePct, policyDate)).toList(),
                dueTotal(person, claims, rates, pct, floor, terms, today, latePct, policyDate), statements.size(),
                last == null ? "" : last.getDueTotal(), last == null ? "" : last.getTakenOn().toString(),
                person.isRetired() ? "yes" : "no",
                person.isRetired() ? person.getRetiredFrom().toString() : "",
                person.isHeld() ? "yes" : "no", overdue.size(), overdueTotal.toPlainString(), "", "0.00",
                person.getHolds().stream().map(h -> new HoldRow(h.getFrom() == null ? "" : h.getFrom().toString(),
                        h.getTo() == null ? "" : h.getTo().toString())).toList(), "0.00", List.of());
    }

    private static String dueTotal(Person person, List<Claim> claims, List<Rate> rates, BigDecimal pctToday,
            BigDecimal floor, int terms, LocalDate today, BigDecimal latePct, LocalDate policyDate) {
        List<Claim> counting = claims.stream().filter(c -> c.countsFor(person)).toList();
        // n/a when no rate of today's grade is in force, unless a claim keeps a fixed figure or one
        // dated under another grade has a rate of that grade, or one dated by today had a rate on its
        // date (a rate since ended by its to-date)
        String gradeToday = person.gradeOn(today);
        if (pctToday == null && counting.stream()
                .noneMatch(c -> c.getSettledDue() != null || (c.isBound() && c.getStatedDue() != null)
                        || ((!gradeToday.equals(person.gradeOn(c.getDate())) || !c.getDate().isAfter(today))
                                && Rate.pctOn(rates, person.gradeOn(c.getDate()), c.getDate()) != null))) {
            return "n/a";
        }
        return counting.stream()
                .map(c -> ClaimResponse.shownDue(c, Rate.pctOn(rates, person.gradeOn(c.getDate()), c.getDate()), floor,
                        terms, today, latePct, policyDate))
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2).toPlainString();
    }

    /** The sum of the amounts of the person's claims that count (OPEN, PENDING and SETTLED; SETTLED only
     *  while the person is held), with two decimals. */
    public static BigDecimal claimed(Person person, List<Claim> claims) {
        return claims.stream().filter(c -> c.countsFor(person)).map(Claim::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
    }
}
