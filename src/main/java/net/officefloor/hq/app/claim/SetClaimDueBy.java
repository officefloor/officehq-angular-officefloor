package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/sheets/{sheetId}/claims/{claimId}/due-by: a steward sets a DRAFT, OPEN or PENDING claim's due-by
 * directly. It stays as set (a holiday added later does not move it); overdue, the late charge, grace and the
 * claim's period follow it. Audits CLAIM_DUE_BY_SET ending old= new=, then the roll-up. Refused, writing
 * nothing, for anyone but a steward, a claim of another status, a blank or bad date, or a claim due in a
 * closed period or a new due-by inside one.
 */
public class SetClaimDueBy {
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("uuuu-MM-dd")
            .withResolverStyle(ResolverStyle.STRICT);

    public void setDueBy(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody SetDueByRequest request, ClaimStore store, PeriodStore periods, SettingsStore settings,
            @RequestHeader(name = SignedInUser.HEADER, required = false) String user, Audit audit, Rollup rollup,
            ObjectResponse<Claim> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        long id = Ids.parse(claimId, ClaimStore.NO_CLAIM);
        String by = SignedInUser.name(user);
        if (!SettingsStore.STEWARD.equals(settings.role(sheet, by))) {
            throw new InvalidSheetRequestException("Only a steward can set a claim's due-by.");
        }
        String raw = request == null || request.dueBy() == null ? "" : request.dueBy().trim();
        if (raw.isEmpty()) {
            throw new InvalidSheetRequestException("Enter the claim's new due-by.");
        }
        LocalDate dueBy;
        try {
            dueBy = LocalDate.parse(raw, ISO);
        } catch (DateTimeParseException e) {
            throw new InvalidSheetRequestException("Enter a date as yyyy-mm-dd.");
        }
        Claim existing = store.find(sheet, id);
        if (existing == null) {
            throw new InvalidSheetRequestException(ClaimStore.NO_CLAIM);
        }
        if (!ClaimStatus.DRAFT.equals(existing.status()) && !ClaimStatus.open(existing.status())) {
            throw new InvalidSheetRequestException("Only a draft, open or pending claim can have its due-by set.");
        }
        periods.refuseIfClosed(sheet, LocalDate.parse(existing.dueBy()));
        periods.refuseIfClosed(sheet, dueBy);
        Rollup.Snapshot before = rollup.snapshot(sheet);
        ClaimStore.Redated set = store.setDueBy(sheet, id, dueBy);
        Claim after = set.after();
        audit.record("CLAIM_DUE_BY_SET sheet=" + sheet + " by=" + by + " person="
                + store.personName(sheet, after.personId()) + " amount=" + after.amount() + " date=" + after.date()
                + (after.number() != null ? " number=" + after.number() : "") + " old=" + set.before().dueBy()
                + " new=" + after.dueBy());
        rollup.report(sheet, by, before);
        response.send(after);
    }
}
