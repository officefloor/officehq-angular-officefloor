package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Bind and validate a deferral of a claim on a sheet that exists. */
public class ValidateClaimDefer {
    public void validate(@PathVariable("sheetId") String sheetId, @RequestBody ClaimDeferRequest request,
            SheetRepository sheets, Out<ClaimDeferChange> out) throws InvalidClaimException {
        String id = sheetId == null ? "" : sheetId.trim();
        if (id.isEmpty() || sheets.find(id).isEmpty()) {
            throw new InvalidClaimException("Load the sheet first");
        }
        if (request == null || request.user() == null || request.user().isBlank()) {
            throw new InvalidClaimException("Sign in first");
        }
        String raw = request.until() == null ? "" : request.until().trim();
        if (raw.isEmpty()) {
            throw new InvalidClaimException("Pick the date to defer the claim until");
        }
        LocalDate until;
        try {
            until = LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            throw new InvalidClaimException("The date to defer until must be yyyy-mm-dd");
        }
        out.set(new ClaimDeferChange(id, request.user().trim(), until));
    }
}
