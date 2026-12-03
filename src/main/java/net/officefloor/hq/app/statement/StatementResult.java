package net.officefloor.hq.app.statement;

import java.util.List;
import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.person.Person;

/** A statement taken: the person as stored now and their claims (newest first) as bound by it. */
public record StatementResult(Person person, List<Claim> claims) {
}
