package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the selected claim ids from the body (none when it names none). */
public class ValidateBulkOpen {
    public void validate(@RequestBody BulkOpenRequest request, Out<BulkOpenRequest> body) {
        body.set(request == null || request.ids() == null ? new BulkOpenRequest(List.of()) : request);
    }
}
