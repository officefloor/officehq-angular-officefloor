package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the selected claim ids (none when it names none) and the person they move to; a missing person is refused. */
public class ValidateBulkReassign {
    public void validate(@RequestBody(required = false) BulkReassignRequest request, Out<BulkReassignRequest> body)
            throws InvalidClaimException {
        String personId = request == null || request.personId() == null ? "" : request.personId().trim();
        if (personId.isEmpty()) {
            throw new InvalidClaimException("Choose the person to move the claims to.");
        }
        List<String> ids = request.ids() == null ? List.of() : request.ids();
        body.set(new BulkReassignRequest(ids, personId));
    }
}
