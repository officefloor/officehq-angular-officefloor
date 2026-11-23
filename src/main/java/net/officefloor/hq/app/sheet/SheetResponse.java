package net.officefloor.hq.app.sheet;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.statement.Statement;

/** The sheet: its today, its people (each with their claims), claimedTotal (everyone's claimed
 *  added up), rates (each grade's rate in force on the sheet's today as a percent with two
 *  decimals; a grade with none in force is absent), dueTotal (everyone's due-total added up,
 *  skipping those that are n/a) and rateRows (every rate set, by grade then from-date). */
public record SheetResponse(String id, String today, List<PersonResponse> people, String claimedTotal,
        Map<String, String> rates, String dueTotal, List<RateRow> rateRows) {

    /** One of the sheet's rates: its grade, from-date ("" when none) and percent with two decimals. */
    public record RateRow(String grade, String from, String pct) {
    }

    /** {@code claims} are the sheet's claims, newest first; {@code statements} its statements in the
     *  order they were taken. */
    public static SheetResponse from(Sheet sheet, List<Person> people, List<Claim> claims, List<Rate> rates,
            List<Statement> statements) {
        Map<Long, List<Claim>> byPerson = claims.stream().collect(Collectors.groupingBy(Claim::getPersonId));
        Map<Long, List<Statement>> statementsOf = statements.stream()
                .collect(Collectors.groupingBy(Statement::getPersonId));
        LocalDate today = sheet.getToday();
        List<PersonResponse> shown = people.stream()
                .map(p -> PersonResponse.from(p, byPerson.getOrDefault(p.getId(), List.of()), rates, today,
                        statementsOf.getOrDefault(p.getId(), List.of())))
                .toList();
        BigDecimal dueTotal = shown.stream().map(PersonResponse::dueTotal).filter(d -> !"n/a".equals(d))
                .map(BigDecimal::new).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2);
        Map<String, String> rateText = new TreeMap<>();
        rates.stream().map(Rate::getGrade).distinct().forEach(g -> {
            BigDecimal pct = Rate.pctOn(rates, g, today);
            if (pct != null) {
                rateText.put(g, pct.setScale(2).toPlainString());
            }
        });
        List<RateRow> rateRows = rates.stream()
                .sorted(Comparator.comparing(Rate::getGrade)
                        .thenComparing(Rate::getFrom, Comparator.nullsFirst(Comparator.naturalOrder())))
                .map(r -> new RateRow(r.getGrade(), r.getFrom() == null ? "" : r.getFrom().toString(),
                        r.getPct().setScale(2).toPlainString()))
                .toList();
        return new SheetResponse(sheet.getId(), sheet.getToday().toString(), shown,
                PersonResponse.claimed(claims).toPlainString(), rateText, dueTotal.toPlainString(), rateRows);
    }
}
