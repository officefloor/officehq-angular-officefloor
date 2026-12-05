package net.officefloor.hq.app.quickadd;

import net.officefloor.hq.app.claim.Claim;
import net.officefloor.hq.app.claim.ClaimLog;
import net.officefloor.hq.app.claim.ClaimResponse;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.plugin.section.clazz.Parameter;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the claim just added and its person. */
public class RespondWithQuickAddCreated {
    public void respond(@Parameter Claim claim, @Val Person person, ClaimLog log,
            ObjectResponse<ResponseEntity<QuickAddResponse>> response) {
        response.send(new ResponseEntity<>(
                new QuickAddResponse(PersonResponse.from(person), ClaimResponse.from(claim, log.lines(claim.sheetId(), claim.id()))), HttpStatus.CREATED));
    }
}
