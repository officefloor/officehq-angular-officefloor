package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/status: open a DRAFT claim, settle an OPEN claim, or
 * void a DRAFT, OPEN or PENDING claim, or (a steward, within 7 days of its settlement) a SETTLED one. VOID
 * claims cannot change status. A clerk's settle of
 * a claim whose due is above the sheet's clerk limit leaves it PENDING; a steward (not its opener)
 * approves it (SETTLED) or rejects it with a reason (back to OPEN).
 */
public class ChangeClaimStatus {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimStatusRequest request, ClaimStore store, PeriodStore periods, SettingsStore settings, Audit audit, Rollup rollup,
            net.officefloor.hq.app.statement.SheetHistory history, ObjectResponse<Claim> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String action = request == null || request.action() == null ? "" : request.action().trim();
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        String reason = request == null ? null : request.reason();
        String rawOn = request == null || request.on() == null ? "" : request.on().trim();
        java.time.LocalDate on = null;
        if (!rawOn.isEmpty()) {
            try {
                on = java.time.LocalDate.parse(rawOn);
            } catch (java.time.format.DateTimeParseException e) {
                throw new InvalidClaimException("Enter the settle date as yyyy-mm-dd.");
            }
        }
        response.send(ClaimStatusChanger.change(sheet, user, action, reason, id, store, periods, settings, audit, rollup,
                on, history));
    }
}
