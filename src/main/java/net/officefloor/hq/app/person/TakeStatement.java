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
 * included, of their claims that count, open claims dated within one of the person's holds left out unless already bound; n/a when their grade has
 * no rate today and no such claim keeps a fixed figure), binds each claim that counts to the figure
 * under its late charge and unbinds the rest, and records the
 * statement on the person with the sheet's today.
 */
public class TakeStatement {
    public void take(@Val Person person, ClaimRepository claims, PersonRepository people,
            net.officefloor.hq.app.setting.SettingRepository settings, Out<Statement> statement) {
        var today = people.today(person.sheetId());
        BigDecimal total = BigDecimal.ZERO.setScale(2);
        boolean fixed = false;
        int bound = 0;
        List<ClaimResponse> after = new ArrayList<>();
        for (Claim claim : claims.listOfPerson(person.sheetId(), person.id())) {
            Claim changed;
            if (claim.countsLive(person.liveHolds(today), today)) {
                BigDecimal figure = claims.figure(claim);
                if (figure != null) {
                    // The due-total includes the late charge; the claim is bound to the figure under it.
                    total = total.add(claims.due(claim));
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
                changed = claim.withStated(true, figure);
                bound++;
            } else {
                changed = claim.withStated(false, null);
            }
            claims.updateStated(changed);
            after.add(ClaimResponse.from(changed, claims));
        }
        String dueTotal = fixed || people.hasRateOn(person.sheetId(), person.grade(), today)
                ? net.officefloor.hq.app.setting.SettingRepository.capped(total.setScale(2), settings.cap(person.sheetId())).toPlainString()
                : "n/a";
        Person stated = new Person(person.id(), person.sheetId(), person.name(), person.grade(), person.version(),
                person.statementCount() + 1, dueTotal, today, person.retiredFrom(), person.holds(), person.grades(), person.terms());
        people.recordStatement(stated);
        statement.set(new Statement(PersonResponse.from(stated), after, bound));
    }
}
