package net.officefloor.hq.app.claim;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the selected claim ids and the reason; refuse an empty selection before anything is loaded. */
public class ValidateBulkVoid {

    public void validate(@RequestBody BulkVoidRequest request, Out<BulkVoidRequest> selected)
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
            throw new InvalidClaimException("Select the claims to void.");
        }
        String reason = request.reason() == null ? "" : request.reason().trim().replaceAll("\\s+", " ");
        selected.set(new BulkVoidRequest(ids.stream().toList(), reason));
    }
}
