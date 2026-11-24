package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/status: open a DRAFT claim, settle an OPEN claim, or
 * void a DRAFT or OPEN claim. SETTLED and VOID claims cannot change status. A clerk settles only a
 * claim whose due is within the sheet's clerk limit; a steward settles any.
 */
public class ChangeClaimStatus {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimStatusRequest request, ClaimStore store, PeriodStore periods, SettingsStore settings, Audit audit, Rollup rollup,
            ObjectResponse<Claim> response) throws InvalidClaimException {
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
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        ClaimGuard.notClosed(periods, sheet, LocalDate.parse(claim.date()));
        String from = claim.status();
        String to;
        String event;
        switch (action) {
            case "open" -> {
                if (!"DRAFT".equals(from)) throw new InvalidClaimException("Only a draft claim can be opened.");
                to = "OPEN";
                event = "CLAIM_OPENED";
            }
            case "settle" -> {
                if (!"OPEN".equals(from)) throw new InvalidClaimException("Only an open claim can be settled.");
                if (user.equals(claim.openedBy()))
                    throw new InvalidClaimException("You opened this claim; someone else must settle it.");
                // A clerk settles only within the sheet's clerk limit; a due of n/a is within any limit.
                if (!Role.STEWARD.equals(settings.role(sheet, user))) {
                    Long limit = settings.clerkLimit(sheet);
                    Long figure = limit == null ? null : rollup.settleFigure(sheet, claim);
                    Long due = figure == null ? null : figure + rollup.lateCents(sheet, claim, figure);
                    if (due != null && due > limit)
                        throw new InvalidClaimException("The due is above the clerk limit; a steward must settle it.");
                }
                to = "SETTLED";
                event = "CLAIM_SETTLED";
            }
            case "void" -> {
                if (!"DRAFT".equals(from) && !"OPEN".equals(from))
                    throw new InvalidClaimException("Only a draft or open claim can be voided.");
                to = "VOID";
                event = "CLAIM_VOIDED";
            }
            default -> throw new InvalidClaimException("Unknown claim action.");
        }
        Rollup.Snapshot before = rollup.snapshot(sheet);
        // Only move from the status read, so a concurrent change by another user is refused.
        // Settling fixes the claim's due as it stands now; later rate changes do not alter it.
        // The late charge on the figure, as it stands on the sheet's today, is frozen in with it.
        Long fixed = null;
        if ("SETTLED".equals(to)) {
            Long figure = rollup.settleFigure(sheet, claim);
            fixed = figure == null ? null : figure + rollup.lateCents(sheet, claim, figure);
        }
        boolean changed = "SETTLED".equals(to) ? store.settle(sheet, id, user, fixed)
                : "OPEN".equals(to) ? store.open(sheet, id, user)
                : store.changeStatus(sheet, id, from, to);
        if (!changed)
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        // Opening numbers the claim; voiding keeps its number (never reused), carried on its audit line.
        String due = "SETTLED".equals(to) ? store.find(sheet, id).due() : claim.due();
        Long number = claim.number();
        if ("OPEN".equals(to)) number = store.number(sheet, id);
        String openedBy = "OPEN".equals(to) ? user : claim.openedBy();
        Claim audited = new Claim(claim.id(), claim.personId(), claim.amount(), claim.date(), claim.note(), to,
                number, due, openedBy, claim.stated(), claim.statedDue(), claim.corrects(), claim.roundOn());
        Claim saved = store.find(sheet, id);
        String[] fields = audited.auditFields(store.personName(sheet, saved.personId()));
        if ("SETTLED".equals(to)) {
            fields = java.util.Arrays.copyOf(fields, fields.length + 1);
            fields[fields.length - 1] = "due=" + (due == null ? "n/a" : due);
        }
        audit.change(event, sheet, user, fields);
        rollup.audit(sheet, user, before);
        response.send(saved);
    }
}
