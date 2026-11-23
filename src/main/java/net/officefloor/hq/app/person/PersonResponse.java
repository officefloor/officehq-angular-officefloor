package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimResponse;

/** A person with their claims (newest first) and claimed: the sum of their claims' amounts. */
public record PersonResponse(long id, String name, String grade, String claimed, List<ClaimResponse> claims) {

    /** {@code claims} are the person's claims, newest first. */
    public static PersonResponse from(Person person, List<Claim> claims) {
        return new PersonResponse(person.getId(), person.getName(), person.getGrade(),
                claimed(claims).toPlainString(), claims.stream().map(ClaimResponse::from).toList());
    }

    /** The sum of the claims' amounts, with two decimals. */
    public static BigDecimal claimed(List<Claim> claims) {
        return claims.stream().map(Claim::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
    }
}
