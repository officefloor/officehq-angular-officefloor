package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.Rollup;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.hq.app.sheet.InvalidSheetException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Move a claim along its status: open (DRAFT to OPEN), settle (OPEN to SETTLED) or void (DRAFT or
 * OPEN to VOID; a voided claim keeps its number). A change that is not allowed is refused and writes nothing.
 */
public class ChangeClaimStatus {
    public void change(@PathVariable("sheetId") String sheetId, @PathVariable("claimId") String claimId,
            @RequestBody ClaimStatusRequest request, ClaimRepository claims, PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup,
            ObjectResponse<ClaimResponse> response) throws InvalidSheetException {
        String id = SheetIds.id(sheetId);
        String by = SheetIds.user(request == null ? null : request.by());
        String action = request == null || request.action() == null ? "" : request.action().trim();
        long cid;
        try {
            cid = Long.parseLong(claimId);
        } catch (NumberFormatException e) {
            throw new InvalidSheetException("No such claim.");
        }
        response.send(apply(id, by, cid, action, claims, periods, settings, audit, rollup));
    }

    /**
     * Apply one status change to one claim of a sheet, returning the changed claim; a change that is
     * not allowed throws before anything is written (to the store or the audit file).
     */
    static ClaimResponse apply(String id, String by, long cid, String action, ClaimRepository claims,
            PeriodRepository periods, SettingRepository settings, Audit audit, Rollup rollup)
            throws InvalidSheetException {
        List<String> from;
        String to;
        String event;
        switch (action) {
            case "open" -> {
                from = List.of("DRAFT");
                to = "OPEN";
                event = "CLAIM_OPENED";
            }
            case "settle" -> {
                from = List.of("OPEN");
                to = "SETTLED";
                event = "CLAIM_SETTLED";
            }
            case "void" -> {
                from = List.of("DRAFT", "OPEN");
                to = "VOID";
                event = "CLAIM_VOIDED";
            }
            default -> throw new InvalidSheetException("Unknown status change.");
        }
        ClaimResponse claim = claims.find(id, cid);
        if (claim == null) throw new InvalidSheetException("No such claim.");
        periods.requireOpen(id, java.time.LocalDate.parse(claim.date()));
        if (!from.contains(claim.status()))
            throw new InvalidSheetException("A " + claim.status() + " claim cannot be " + switch (action) {
                case "open" -> "opened";
                case "settle" -> "settled";
                default -> "voided";
            } + ".");
        // Four eyes: the one who opened a claim cannot settle it.
        if (action.equals("settle") && by.equals(claim.openedBy()))
            throw new InvalidSheetException("You opened this claim, so someone else must settle it.");
        // A clerk settles only a claim whose due is at or below the clerk limit (n/a is within any limit).
        BigDecimal dueNow = action.equals("settle") ? dueNow(id, claim, claims, settings, rollup) : null;
        if (action.equals("settle") && !"steward".equals(settings.role(id, by))) {
            BigDecimal limit = settings.clerkLimit(id);
            if (limit != null && dueNow != null) {
                BigDecimal due = dueNow;
                if (due.compareTo(limit) > 0)
                    throw new InvalidSheetException("This claim's due " + due.toPlainString()
                            + " is above the clerk limit " + limit.toPlainString() + "; a steward must settle it.");
            }
        }
        String personName = claims.personName(id, claim.personId());
        if (personName == null) throw new InvalidSheetException("No such person.");
        Rollup.Snapshot figuresBefore = rollup.snapshot(id);
        if (!claims.changeStatus(id, cid, from, to))
            throw new InvalidSheetException("The claim was changed by someone else; reload the sheet.");
        // Settling fixes the due as it stands: the bound figure (else live at the grade's rate in force on
        // the claim's date, at least the floor) with its late charge frozen in; with no figure it stays
        // live (n/a until a rate is set).
        BigDecimal settledDue = claim.settledDue() == null ? null : new BigDecimal(claim.settledDue());
        if (action.equals("settle")) {
            settledDue = dueNow;
            claims.setSettledDue(id, cid, settledDue);
        }
        // Numbered only once the status change went through, so a refused open uses no number.
        String number = claim.number();
        String auditNumber = number;
        String openedBy = claim.openedBy();
        if (action.equals("open")) {
            openedBy = by;
            claims.setOpenedBy(id, cid, by);
            number = numberFor(id, claim, claims, periods, settings);
            auditNumber = number;
            claims.setNumber(id, cid, number);
        }
        // A voided claim keeps its number (still never reused).
        audit.record(event + " sheet=" + id + " by=" + by + " person=" + personName
                + " amount=" + claim.amount() + " date=" + claim.date()
                + (auditNumber == null ? "" : " number=" + auditNumber)
                + (action.equals("settle") ? " due=" + (settledDue == null ? "n/a" : settledDue.toPlainString()) : ""));
        rollup.report(id, by, figuresBefore);
        return new ClaimResponse(cid, claim.personId(), claim.amount(), claim.date(), claim.note(), to, number,
                settledDue == null ? null : settledDue.toPlainString(), openedBy, claim.stated(), claim.statedDue(),
                claim.corrects());
    }

    /**
     * The number a claim opened now receives: with period numbering on (a from-date set and the sheet's
     * today on or after it) the next in its period's sequence (<period>-<n>, or X-<n> in no period),
     * else the sheet's next number.
     */
    private static String numberFor(String id, ClaimResponse claim, ClaimRepository claims, PeriodRepository periods,
            SettingRepository settings) {
        java.time.LocalDate from = settings.periodNumberingFrom(id);
        java.time.LocalDate today = claims.today(id);
        if (from != null && today != null && !today.isBefore(from))
            return claims.nextPeriodNumber(id, periods.containing(id, java.time.LocalDate.parse(claim.date())));
        return String.valueOf(claims.nextNumber(id));
    }

    /**
     * An OPEN claim's due now: its figure (bound by the last statement, else live at its date's rate,
     * at least the floor) plus its late charge on the sheet's today; null when it has no figure.
     */
    private static BigDecimal dueNow(String id, ClaimResponse claim, ClaimRepository claims,
            SettingRepository settings, Rollup rollup) {
        java.math.RoundingMode mode = rollup.rounding(id, claim);
        BigDecimal figure = claim.stated() && claim.statedDue() != null ? new BigDecimal(claim.statedDue())
                : Rollup.liveDue(claim.amount(),
                        claims.rateOf(id, claim.personId(), java.time.LocalDate.parse(claim.date())),
                        Rollup.floorOf(claim, settings.floor(id)), mode);
        return figure == null ? null : figure.add(Rollup.lateCharge(claim, figure, rollup.late(id), mode));
    }
}
