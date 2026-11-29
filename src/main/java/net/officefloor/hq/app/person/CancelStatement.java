package net.officefloor.hq.app.person;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Cancels the person's last statement: every claim it bound is unbound (live again; a figure an
 * earlier statement bound is not restored), and the person shows the statement before it, or none.
 * A person with no statement is refused. Publishes the cancelled statement's due-total.
 */
public class CancelStatement {
    public void cancel(@Val Person person, ClaimRepository claims, PersonRepository people,
            Out<Statement> statement, Out<CancelledStatement> cancelled) throws InvalidPersonException {
        if (person.statementCount() <= 0) {
            throw new InvalidPersonException(person.name() + " has no statement to cancel.");
        }
        String cancelledTotal = person.statedTotal();
        List<ClaimResponse> after = new ArrayList<>();
        for (Claim claim : claims.listOfPerson(person.sheetId(), person.id())) {
            Claim changed = claim;
            if (claim.stated() || claim.statedDue() != null) {
                changed = claim.withStated(false, null);
                claims.updateStated(changed);
            }
            after.add(ClaimResponse.from(changed, claims));
        }
        int count = person.statementCount() - 1;
        PersonRepository.StatedEntry previous = people.statementAt(person.sheetId(), person.id(), count);
        Person restored = new Person(person.id(), person.sheetId(), person.name(), person.grade(), person.version(),
                count, previous == null ? null : previous.dueTotal(), previous == null ? null : previous.date(),
                person.retiredFrom(), person.holds(), person.grades(), person.terms(), person.contact(), person.retirements(), person.tags(), person.termsNow());
        people.cancelStatement(restored, person.statementCount());
        statement.set(new Statement(PersonResponse.from(restored, null, null, null,
                people.statementLines(restored.sheetId(), null).getOrDefault(restored.id(), List.of())), after, 0));
        cancelled.set(new CancelledStatement(person.name(), cancelledTotal));
    }
}
