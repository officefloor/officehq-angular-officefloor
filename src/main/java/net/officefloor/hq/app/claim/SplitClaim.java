package net.officefloor.hq.app.claim;

import java.time.LocalDate;
import java.util.regex.Pattern;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodStore;
import net.officefloor.hq.app.settings.Role;
import net.officefloor.hq.app.settings.SettingsStore;
import net.officefloor.hq.app.statement.Rollup;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * POST /api/sheets/{sheetId}/claims/{claimId}/split: split an amount (more than 0.00, less than the
 * claim's amount) off an OPEN claim. The claim keeps the rest and loses any figure a statement bound
 * it to; a new OPEN claim with the split-off amount, the same date and note, no number (it is numbered when settled), opened
 * by the user and with a due-by fixed now from the terms in force on its date, is listed under the
 * person, showing the original's number as split-from. A PENDING, deferred, settled or otherwise not
 * OPEN claim, one in a closed period, or a user whose role may not open a claim is refused. Writes
 * CLAIM_SPLIT (the original with its remaining amount, then into= with no number, the new claim being unnumbered until settled), CLAIM_OPENED for
 * the new claim, then the figures that moved. Responds with the original and the new claim.
 */
public class SplitClaim {

    private static final Pattern AMOUNT = Pattern.compile("\\d{1,10}(\\.\\d{1,2})?");

    public void split(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimSplitRequest request, ClaimStore store, PeriodStore periods, SettingsStore settings,
            Audit audit, Rollup rollup, ObjectResponse<ClaimSplit> response) throws InvalidClaimException {
        String sheet = sheetId == null ? "" : sheetId.trim();
        String user = request == null || request.user() == null ? "" : request.user().trim();
        String raw = request == null || request.amount() == null ? "" : request.amount().trim();
        response.send(perform(sheet, user, claimId, raw, store, periods, settings, audit, rollup, null));
    }

    /** A check run on the claim before anything is written (after the split's own checks pass). */
    @FunctionalInterface
    interface PreCheck {
        void check(Claim claim) throws InvalidClaimException;
    }

    /** Split {@code raw} off the claim; every refusal (the split's, then {@code before}'s) is thrown before anything is written. */
    static ClaimSplit perform(String sheet, String user, String claimId, String raw, ClaimStore store,
            PeriodStore periods, SettingsStore settings, Audit audit, Rollup rollup, PreCheck preCheck)
            throws InvalidClaimException {
        if (user.isEmpty()) throw new InvalidClaimException("Sign in first.");
        if (settings.viewer(sheet, user)) throw new InvalidClaimException(Role.VIEWER_REFUSED);
        if (settings.archived(sheet)) throw new InvalidClaimException(Role.ARCHIVED_REFUSED);
        long id;
        try {
            id = Long.parseLong(claimId == null ? "" : claimId.trim());
        } catch (NumberFormatException e) {
            throw new InvalidClaimException("No such claim on this sheet.");
        }
        Claim claim = store.find(sheet, id);
        if (claim == null) throw new InvalidClaimException("No such claim on this sheet.");
        // The new claim is opened by the user, so only a role that may open a claim may split one.
        String refusal = settings.refusal(sheet, user, "open", "split a claim");
        if (refusal != null) throw new InvalidClaimException(refusal);
        if (!"OPEN".equals(claim.status())) throw new InvalidClaimException("Only an open claim can be split.");
        LocalDate today = store.today(sheet);
        if (today == null) throw new InvalidClaimException("Load the sheet first.");
        if (claim.deferredOn(today))
            throw new InvalidClaimException("The claim is deferred until " + claim.deferredUntil() + "; it cannot be split.");
        LocalDate date = LocalDate.parse(claim.date());
        ClaimGuard.notClosed(periods, sheet, claim);
        if (raw.isEmpty()) throw new InvalidClaimException("Enter the amount to split off.");
        if (!AMOUNT.matcher(raw).matches()) throw new InvalidClaimException("Enter an amount with up to two decimals.");
        long cents = cents(raw);
        long total = cents(claim.amount());
        if (cents <= 0 || cents >= total)
            throw new InvalidClaimException("Split off more than 0.00 and less than the claim's amount.");
        if (preCheck != null) preCheck.check(claim);

        Rollup.Snapshot before = rollup.snapshot(sheet);
        if (!store.shrink(sheet, id, total, total - cents))
            throw new InvalidClaimException("The claim was changed by someone else; reload the sheet.");
        Claim added = store.addSplit(sheet, claim, cents, user);
        // The new claim is OPEN: it is numbered when it is settled.
        String number = added.number();
        Claim fresh = store.find(sheet, added.id());
        store.log(sheet, added.id(), "OPEN", user, today, rollup.dueText(sheet, fresh));
        Claim remaining = store.find(sheet, id);
        String person = store.personName(sheet, claim.personId());
        String[] base = remaining.auditFields(person);
        String[] fields = java.util.Arrays.copyOf(base, base.length + 1);
        fields[base.length] = "into=" + (number == null ? "" : number);
        audit.change("CLAIM_SPLIT", sheet, user, fields);
        Claim saved = store.find(sheet, added.id());
        audit.change("CLAIM_OPENED", sheet, user, saved.auditFields(person));
        rollup.audit(sheet, user, before);
        return new ClaimSplit(store.find(sheet, id), saved);
    }

    private static long cents(String amount) {
        boolean negative = amount.startsWith("-");
        String[] parts = (negative ? amount.substring(1) : amount).split("\\.");
        long cents = Long.parseLong(parts[0]) * 100;
        if (parts.length > 1) cents += Long.parseLong(parts[1].length() == 1 ? parts[1] + "0" : parts[1]);
        return negative ? -cents : cents;
    }
}
