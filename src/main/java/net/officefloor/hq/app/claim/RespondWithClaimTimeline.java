package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/**
 * Responds with the claim's timeline: the audit lines about it, newest first, as the file holds them — those carrying
 * its number, or for a claim with no number those naming its person, amount and date together.
 */
public class RespondWithClaimTimeline {
    public void respond(@Val Claim claim, PersonRepository people, Audit audit,
            ObjectResponse<List<String>> response) {
        Person person = people.find(claim.sheetId(), claim.personId());
        ClaimResponse shown = ClaimResponse.from(claim);
        response.send(audit.claimLines(claim.sheetId(), claim.number(), person == null ? "" : person.name(),
                shown.amount(), shown.date()));
    }
}
