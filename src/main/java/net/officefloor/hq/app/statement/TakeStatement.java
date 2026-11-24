package net.officefloor.hq.app.statement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.history.SheetHistory;
import net.officefloor.hq.app.history.SheetHistoryRepository;
import net.officefloor.hq.app.history.SheetState;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Take a statement of the person: record their due-total and bind each of their counting claims to its
 *  due as shown, late charge included (while bound it shows and totals that figure, its late charge no
 *  longer following the sheet's today; a claim already bound is bound again to the figure it shows,
 *  a settled one to its frozen due); a claim that does not count is left unbound (live again).
 *  <p>Taken now, the figures are those of the sheet as it is. Taken as of a date on or before the
 *  sheet's today, they are those of the sheet as it stood at the end of that date (every change made
 *  while the sheet's today was on or before it, none made later; see {@link SheetHistory}), with that
 *  date standing in for the sheet's today; the statement is dated that date. A date after the sheet's
 *  today is refused, and so is a date on which the person was not on the sheet. */
public class TakeStatement {

    public void take(@Val Sheet sheet, @Val Person person, @Val StatementAsOf asOf, ClaimRepository claims,
            RateRepository rates, StatementRepository statements, SheetHistoryRepository history,
            net.officefloor.hq.app.history.SheetHistories histories,
            net.officefloor.hq.app.person.PersonRepository people,
            Out<Statement> statementOut) throws StatementRefusedException {
        LocalDate today = sheet.getToday();
        LocalDate date = asOf.date() == null ? today : asOf.date();
        if (date.isAfter(today)) {
            throw new StatementRefusedException("A statement can be taken as of the sheet's today (" + today
                    + ") or an earlier date, not " + date + ".");
        }
        List<Claim> theirs = claims.findBySheetIdAndPersonIdOrderByIdDesc(sheet.getId(), person.getId());

        Sheet basisSheet = sheet;
        Person basisPerson = person;
        List<Claim> basisClaims = theirs;
        List<Rate> basisRates = rates.findInForce(sheet.getId());
        List<Person> basisPeople = people.findBySheetIdOrderByPositionAscIdAsc(sheet.getId());
        List<Claim> basisAll = null; // every claim of the sheet, read only when a share needs it
        List<Statement> basisStatements = null;
        if (date.isBefore(today)) {
            SheetHistory held = history.findFirstBySheetIdAndHeldOnLessThanEqualOrderByIdDesc(sheet.getId(), date)
                    .orElseThrow(() -> new StatementRefusedException(
                            person.getName() + " was not on the sheet on " + date + "."));
            SheetState state = SheetState.restore(held.getState());
            basisPerson = state.person(person.getId());
            if (basisPerson == null) {
                throw new StatementRefusedException(person.getName() + " was not on the sheet on " + date + ".");
            }
            basisSheet = state.sheet;
            basisPeople = state.people;
            basisSheet.setToday(date); // the as-of date stands in for the sheet's today
            basisClaims = state.claimsOf(person.getId());
            basisAll = state.claims;
            basisStatements = state.statements;
            basisRates = new java.util.ArrayList<>(state.rates);
            basisRates.addAll(histories.ancestorRatesAsOf(sheet.getId(), date));
        }

        String dueTotal = PersonResponse.from(basisPerson, basisClaims, basisRates, basisSheet, List.of(), List.of())
                .withCap(PersonResponse.capFor(basisPerson, basisClaims, basisSheet), net.officefloor.hq.app.sheet.SheetResponse.cutTotals(basisSheet, basisPeople)
                        .getOrDefault(basisPerson.getId(), BigDecimal.ZERO)).dueTotal();
        if (basisAll == null) {
            basisAll = claims.findBySheetIdOrderByListedDescIdDesc(sheet.getId());
            basisStatements = statements.findBySheetIdOrderByIdAsc(sheet.getId());
        }
        if (basisAll.stream().anyMatch(c -> !c.getShares().isEmpty())) {
            // claim shares move due between people: record the due-total as the sheet shows it
            long id = basisPerson.getId();
            dueTotal = net.officefloor.hq.app.sheet.SheetResponse.from(basisSheet, basisPeople, basisAll, basisRates,
                    basisStatements, List.of()).people().stream().filter(p -> p.id() == id)
                    .map(PersonResponse::dueTotal).findFirst().orElse(dueTotal);
        }
        Map<Long, BigDecimal> figures = new HashMap<>();
        for (Claim claim : basisClaims) {
            if (claim.countsFor(basisPerson, date)) {
                String grade = basisPerson.gradeOn(claim.getDate());
                figures.put(claim.getId(), ClaimResponse.shownDue(claim,
                        Rate.pctFor(basisRates, grade, claim), basisSheet, grade));
            }
        }
        for (Claim claim : theirs) {
            if (figures.containsKey(claim.getId())) {
                claim.bindShown(figures.get(claim.getId()));
            } else {
                claim.unbind();
            }
        }
        claims.saveAll(theirs);
        statementOut.set(statements.save(new Statement(sheet.getId(), person.getId(), date, dueTotal,
                figures.size(), today)));
    }
}
