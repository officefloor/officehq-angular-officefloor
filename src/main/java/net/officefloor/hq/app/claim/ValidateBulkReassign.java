package net.officefloor.hq.app.claim;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the selected claim ids and the person they move to; refuse an empty selection or no person
 *  before anything is loaded. */
public class ValidateBulkReassign {

    public void validate(@RequestBody BulkReassignRequest request, Out<BulkReassignSelection> selected)
            throws InvalidClaimException {
        Set<Long> ids = new LinkedHashSet<>();
        if (request != null && request.claimIds() != null) {
            for (Long id : request.claimIds()) {
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        if (ids.isEmpty()) {
            throw new InvalidClaimException("Select the claims to move.");
        }
        String to = request.toPersonId() == null ? "" : request.toPersonId().trim();
        long toId;
        try {
            toId = Long.parseLong(to);
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("Choose the person the claims move to.");
        }
        selected.set(new BulkReassignSelection(ids.stream().toList(), toId));
    }
}
