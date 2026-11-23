package net.officefloor.hq.app.claim;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the selected claim ids; refuse an empty selection before anything is loaded. */
public class ValidateBulkOpen {

    public void validate(@RequestBody BulkOpenRequest request, Out<BulkOpenRequest> selected)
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
            throw new InvalidClaimException("Select the claims to open.");
        }
        selected.set(new BulkOpenRequest(ids.stream().toList()));
    }
}
