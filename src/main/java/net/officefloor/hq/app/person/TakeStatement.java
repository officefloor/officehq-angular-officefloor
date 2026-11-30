package net.officefloor.hq.app.person;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Takes a statement of the person: works out their due-total now (the sum of the dues, late charge
 * included, of their claims that count, open claims of a person whose retirement is reached left out unless already bound (a hold no longer takes them out); n/a when their grade has
 * no rate today and no such claim keeps a fixed figure), binds each claim that counts to its due as
 * shown, late charge included (one already bound keeps its bound due), and unbinds the rest, and records the
 * statement on the person with the sheet's today.
 */
public class TakeStatement {
    public void take(@Val Person person, @Val ValidStatement request, ClaimRepository claims, PersonRepository people,
            net.officefloor.hq.app.setting.SettingRepository settings, net.officefloor.hq.app.pool.PoolRepository pools, StatementAsOf asOf, Out<Statement> statement)
            throws InvalidPersonException {
        if (request.asOf() != null) {
            takeAsOf(person, request.asOf(), claims, people, asOf, statement);
            return;
        }
        var today = people.today(person.sheetId());
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        boolean fixed = false;
        int bound = 0;
        List<ClaimResponse> after = new ArrayList<>();
        var shares = claims.sharesOf(person.sheetId(), (java.time.LocalDate) null);
        for (Claim claim : claims.listOfPerson(person.sheetId(), person.id())) {
            Claim changed;
            if (claim.countsLive(person.liveHolds(today), today)) {
                BigDecimal figure = claims.figure(claim);
                // The claim is bound to its due as shown, late charge included (a bound one keeps its bound due).
                BigDecimal due = claims.due(claim);
                if (figure != null) {
                    // the claim's own person counts its due less the parts of those holding a share of it
                    BigDecimal held = BigDecimal.ZERO;
                    for (var share : shares.getOrDefault(claim.id(), List.of())) {
                        held = held.add(ClaimRepository.part(due, new BigDecimal(share.share())));
                    }
                    total = total.add(due.subtract(held));
                }
                if (claim.settledDue() != null || (claim.bound() && claim.statedDue() != null)) {
                    fixed = true;
                }
                // a claim priced under another grade, the one in force on its date, keeps its figure
                if (figure != null && !person.grade().equals(Person.gradeOn(person.grades(), claim.date()))) {
                    fixed = true;
                }
                // a claim priced by a rate in force on its date, on or before today, keeps its figure after that rate ends
                if (figure != null && !claim.date().isAfter(today)) {
                    fixed = true;
                }
                changed = claim.withStated(true, due);
                bound++;
            } else {
                changed = claim.withStated(false, null);
            }
            claims.updateStated(changed);
            after.add(ClaimResponse.from(changed, claims));
        }
        // a holder's part of each claim shared with them that counts
        for (var entry : shares.entrySet()) {
            for (var share : entry.getValue()) {
                if (share.personId() != person.id()) continue;
                Claim claim = claims.find(person.sheetId(), entry.getKey()).orElse(null);
                if (claim == null) continue;
                Person owner = people.find(person.sheetId(), claim.personId()).orElse(null);
                if (owner == null || !claim.countsLive(owner.liveHolds(today), today)) continue;
                BigDecimal due = claims.due(claim);
                if (due == null) continue;
                total = total.add(ClaimRepository.part(due, new BigDecimal(share.share())));
                fixed = true;
            }
        }
        String dueTotal = fixed || people.hasRateOn(person.sheetId(), person.grade(), today)
                ? net.officefloor.hq.app.setting.SettingRepository.capped(total.setScale(2), settings.cap(person.sheetId()),
                        pools.cutTotals(person.sheetId(), null).get(person.id())).toPlainString()
                : "n/a";
        Person stated = new Person(person.id(), person.sheetId(), person.name(), person.grade(), person.version(),
                person.statementCount() + 1, dueTotal, today, person.retiredFrom(), person.holds(), person.grades(), person.terms(), person.contact(), person.retirements(), person.tags(), person.termsNow());
        people.recordStatement(stated);
        statement.set(new Statement(PersonResponse.from(stated, null, null, null,
                people.statementLines(stated.sheetId(), null).getOrDefault(stated.id(), List.of())), after, bound));
    }

    /**
     * Takes the statement as of the date: binds the person's claims that counted at the end of that
     * date to their figures as they stood then (see {@link StatementAsOf}), unbinds the rest, and
     * records the statement with that date. A person not yet on the sheet then is refused.
     */
    private static void takeAsOf(Person person, java.time.LocalDate date, ClaimRepository claims, PersonRepository people,
            StatementAsOf asOf, Out<Statement> statement) throws InvalidPersonException {
        if (!asOf.existed(person.sheetId(), person.id(), date)) {
            throw new InvalidPersonException(person.name() + " was not on the sheet on " + date + ".");
        }
        StatementAsOf.Result result = asOf.take(person, date);
        int bound = 0;
        List<ClaimResponse> after = new ArrayList<>();
        for (Claim claim : claims.listOfPerson(person.sheetId(), person.id())) {
            Claim changed;
            if (result.bound().containsKey(claim.id())) {
                changed = claim.withStated(true, result.bound().get(claim.id()));
                bound++;
            } else {
                changed = claim.withStated(false, null);
            }
            claims.updateStated(changed);
            after.add(ClaimResponse.from(changed, claims));
        }
        Person stated = new Person(person.id(), person.sheetId(), person.name(), person.grade(), person.version(),
                person.statementCount() + 1, result.dueTotal(), date, person.retiredFrom(), person.holds(), person.grades(),
                person.terms(), person.contact(), person.retirements(), person.tags(), person.termsNow());
        people.recordStatement(stated);
        statement.set(new Statement(PersonResponse.from(stated, null, null, null,
                people.statementLines(stated.sheetId(), null).getOrDefault(stated.id(), List.of())), after, bound));
    }
}
