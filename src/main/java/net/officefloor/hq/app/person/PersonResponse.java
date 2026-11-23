package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.rate.Rate;

/** A person with their claims (newest first), claimed: the sum of the amounts of their
 *  claims that count (OPEN and SETTLED), and
 *  dueTotal: claimed times their grade's rate in force on the sheet's today, divided by 100 (two
 *  decimals), or "n/a" when no rate of their grade is in force then. Each claim's due uses the rate
 *  in force on the claim's date. */
public record PersonResponse(long id, String name, String grade, String claimed, List<ClaimResponse> claims,
        String dueTotal) {

    /** {@code claims} are the person's claims, newest first; {@code rates} are the sheet's rates. */
    public static PersonResponse from(Person person, List<Claim> claims, List<Rate> rates, LocalDate today) {
        BigDecimal claimed = claimed(claims);
        BigDecimal pct = Rate.pctOn(rates, person.getGrade(), today);
        return new PersonResponse(person.getId(), person.getName(), person.getGrade(),
                claimed.toPlainString(),
                claims.stream().map(c -> ClaimResponse.from(c, Rate.pctOn(rates, person.getGrade(), c.getDate()))).toList(),
                pct == null ? "n/a" : Rate.due(claimed, pct).toPlainString());
    }

    /** The sum of the amounts of the claims that count (OPEN and SETTLED), with two decimals. */
    public static BigDecimal claimed(List<Claim> claims) {
        return claims.stream().filter(Claim::counts).map(Claim::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
    }
}
