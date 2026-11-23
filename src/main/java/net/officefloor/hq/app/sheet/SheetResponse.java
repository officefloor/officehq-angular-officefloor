package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.Rate;

/** The sheet: its today, its people (each with their claims), claimedTotal (everyone's claimed
 *  added up), rates (each grade's rate as a percent with two decimals; a grade with no rate is
 *  absent) and dueTotal (everyone's due-total added up, skipping those that are n/a). */
public record SheetResponse(String id, String today, List<PersonResponse> people, String claimedTotal,
        Map<String, String> rates, String dueTotal) {

    /** {@code claims} are the sheet's claims, newest first. */
    public static SheetResponse from(Sheet sheet, List<Person> people, List<Claim> claims, List<Rate> rates) {
        Map<Long, List<Claim>> byPerson = claims.stream().collect(Collectors.groupingBy(Claim::getPersonId));
        Map<String, BigDecimal> pctByGrade = rates.stream().collect(Collectors.toMap(Rate::getGrade, Rate::getPct));
        List<PersonResponse> shown = people.stream()
                .map(p -> PersonResponse.from(p, byPerson.getOrDefault(p.getId(), List.of()),
                        pctByGrade.get(p.getGrade())))
                .toList();
        BigDecimal dueTotal = shown.stream().map(PersonResponse::dueTotal).filter(d -> !"n/a".equals(d))
                .map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
        Map<String, String> rateText = new TreeMap<>();
        pctByGrade.forEach((g, pct) -> rateText.put(g, pct.setScale(2).toPlainString()));
        return new SheetResponse(sheet.getId(), sheet.getToday().toString(), shown,
                PersonResponse.claimed(claims).toPlainString(), rateText, dueTotal.toPlainString());
    }
}
