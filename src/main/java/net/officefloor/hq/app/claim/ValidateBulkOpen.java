package net.officefloor.hq.app.claim;

import java.util.List;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a bulk open on a sheet that exists. */
public class ValidateBulkOpen {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody BulkOpenRequest request,
            SheetRepository sheets, Out<BulkOpenChange> out) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        List<String> ids = request.claimIds() == null ? List.of() : request.claimIds();
        out.set(new BulkOpenChange(id, request.user().trim(), ids));
    }
}
