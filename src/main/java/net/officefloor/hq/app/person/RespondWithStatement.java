package net.officefloor.hq.app.person;

import net.officefloor.hq.app.claim.ClaimRepository;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

public class RespondWithStatement {
    public void respond(@Val Person person, ClaimRepository claims, ObjectResponse<StatementResponse> response) {
        response.send(new StatementResponse(PersonResponse.from(person),
                claims.listForPerson(person.sheetId(), person.id()).stream().map(ClaimResponse::from).toList()));
    }
}
