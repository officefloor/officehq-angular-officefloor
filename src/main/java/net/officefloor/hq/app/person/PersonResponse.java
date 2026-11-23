package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.rate.Rate;

/** A person with their claims (newest first), claimed: the sum of the amounts of their
 *  claims that count (OPEN and SETTLED), and
 *  dueTotal: the sum of the (already rounded) due figures of their claims that count, skipping those
 *  that are n/a (0.00 when none); "n/a" when no rate of their grade is in force on the sheet's today,
 *  unless a counting settled claim keeps a fixed figure. Each claim's due uses the rate in force on
 *  the claim's date. */
public record PersonResponse(long id, String name, String grade, long version, String claimed, List<ClaimResponse> claims,
        String dueTotal) {

    /** {@code claims} are the person's claims, newest first; {@code rates} are the sheet's rates. */
    public static PersonResponse from(Person person, List<Claim> claims, List<Rate> rates, LocalDate today) {
        BigDecimal claimed = claimed(claims);
        BigDecimal pct = Rate.pctOn(rates, person.getGrade(), today);
        return new PersonResponse(person.getId(), person.getName(), person.getGrade(), person.getVersion(),
                claimed.toPlainString(),
                claims.stream().map(c -> ClaimResponse.from(c, Rate.pctOn(rates, person.getGrade(), c.getDate()))).toList(),
                dueTotal(person, claims, rates, pct));
    }

    private static String dueTotal(Person person, List<Claim> claims, List<Rate> rates, BigDecimal pctToday) {
        List<Claim> counting = claims.stream().filter(Claim::counts).toList();
        if (pctToday == null && counting.stream().noneMatch(c -> c.getSettledDue() != null)) {
            return "n/a";
        }
        return counting.stream()
                .map(c -> ClaimResponse.figure(c, Rate.pctOn(rates, person.getGrade(), c.getDate())))
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2).toPlainString();
    }

    /** The sum of the amounts of the claims that count (OPEN and SETTLED), with two decimals. */
    public static BigDecimal claimed(List<Claim> claims) {
        return claims.stream().filter(Claim::counts).map(Claim::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
    }
}
