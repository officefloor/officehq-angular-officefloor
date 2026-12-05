package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the selected claim ids (none when it names none) and the void reason, trimmed (null when blank). */
public class ValidateBulkVoid {
    public void validate(@RequestBody(required = false) BulkVoidRequest request, Out<ValidBulkVoid> body) {
        String reason = request == null || request.reason() == null ? "" : request.reason().trim();
        List<String> ids = request == null || request.ids() == null ? List.of() : request.ids();
        body.set(new ValidBulkVoid(ids, new VoidRequest(reason.isEmpty() ? null : reason)));
    }
}
