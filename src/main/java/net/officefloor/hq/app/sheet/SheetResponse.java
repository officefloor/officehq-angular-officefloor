package net.officefloor.hq.app.sheet;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonResponse;

/** The sheet: its today, its people (each with their claims) and claimedTotal, everyone's claimed
 *  added up. */
public record SheetResponse(String id, String today, List<PersonResponse> people, String claimedTotal) {

    /** {@code claims} are the sheet's claims, newest first. */
    public static SheetResponse from(Sheet sheet, List<Person> people, List<Claim> claims) {
        Map<Long, List<Claim>> byPerson = claims.stream().collect(Collectors.groupingBy(Claim::getPersonId));
        return new SheetResponse(sheet.getId(), sheet.getToday().toString(),
                people.stream().map(p -> PersonResponse.from(p, byPerson.getOrDefault(p.getId(), List.of()))).toList(),
                PersonResponse.claimed(claims).toPlainString());
    }
}
