package net.officefloor.hq.app.person;

import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithStatement {
    public void respond(@Val Person person, ClaimRepository claims, NameTree tree, ObjectResponse<StatementResponse> response) {
        response.send(new StatementResponse(PersonResponse.from(person, tree),
                claims.listForPerson(person.sheetId(), person.id()).stream().map(ClaimResponse::from).toList()));
    }
}
