package net.officefloor.hq.app.claim;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind the selected claim ids; refuse an empty selection before anything is loaded. */
public class ValidateBulkSettle {

    public void validate(@RequestBody BulkSettleRequest request, Out<BulkSettleRequest> selected)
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
            throw new InvalidClaimException("Select the claims to settle.");
        }
        selected.set(new BulkSettleRequest(ids.stream().toList()));
    }
}
