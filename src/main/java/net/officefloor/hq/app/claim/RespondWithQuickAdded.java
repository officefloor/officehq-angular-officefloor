package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.person.PersonResponse;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Responds 201 with the person and the added claim. */
public class RespondWithQuickAdded {
    public void respond(@Val QuickAdded added, ClaimRepository repository, ObjectResponse<ResponseEntity<QuickAddResponse>> response) {
        response.send(new ResponseEntity<>(new QuickAddResponse(PersonResponse.from(added.person()),
                ClaimResponse.from(added.claim(), repository), added.personAdded()), HttpStatus.CREATED));
    }
}
