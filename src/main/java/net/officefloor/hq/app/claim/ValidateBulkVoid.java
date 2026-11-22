package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a bulk void on a sheet that exists; each claim's own refusals are decided as it is voided. */
public class ValidateBulkVoid {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkVoidRequest request,
            SheetRepository sheets, Out<BulkVoidChange> out) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        String chosen = request.reason() == null ? "" : request.reason().trim();
        List<String> ids = request.claimIds() == null ? List.of() : request.claimIds();
        out.set(new BulkVoidChange(id, request.user().trim(), chosen.isEmpty() ? null : chosen, ids));
    }
}
