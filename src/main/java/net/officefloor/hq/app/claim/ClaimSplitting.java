package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;

/**
 * Splitting an amount off an OPEN claim, shared by the split and the part-settle: {@link #check} refuses before
 * anything is written, {@link #perform} writes the split and its CLAIM_SPLIT and CLAIM_OPENED lines.
 */
public final class ClaimSplitting {
    private ClaimSplitting() {
    }

    /** The claim to split, once every rule of a split allows it; otherwise refuse, writing nothing. */
    public static Claim check(String claimId, ClaimSplitChange change, ClaimRepository claims, PeriodRepository periods,
            SettingsRepository settings) throws ClaimNotFoundException, InvalidClaimException {
        long id;
        try {
            id = Long.parseLong(claimId.trim());
        } catch (NumberFormatException e) {
            throw new ClaimNotFoundException(claimId);
        }
        String sheetId = change.sheetId();
        Claim before = claims.find(sheetId, id).orElseThrow(() -> new ClaimNotFoundException(claimId));
        if (!settings.permits(sheetId, "open", change.user())) {
            throw new InvalidClaimException("Your role may not open a claim on this sheet, so it may not split one");
        }
        ClosedPeriods.refuse(periods, sheetId, before.periodDate());
        if (before.status() != ClaimStatus.OPEN) {
            throw new InvalidClaimException("A " + before.status() + " claim cannot be split; only an OPEN one can");
        }
        if (before.deferred()) {
            throw new InvalidClaimException("A deferred claim cannot be split until " + before.deferredUntil());
        }
        if (change.amount().compareTo(before.amount()) >= 0) {
            throw new InvalidClaimException("The amount to split off must be less than the claim's amount "
                    + before.amount().setScale(2).toPlainString());
        }
        return before;
    }

    /** Split the amount off the checked claim: the original as it is now and the new OPEN claim. */
    public static ClaimSplit perform(Claim before, ClaimSplitChange change, ClaimRepository claims, PersonRepository people,
            RateRepository rates, PeriodRepository periods, SettingsRepository settings, SheetRepository sheets,
            Audit audit) throws InvalidClaimException {
        String sheetId = change.sheetId();
        long id = before.id();
        BigDecimal remaining = before.amount().subtract(change.amount()).setScale(2);
        if (!claims.splitOff(sheetId, id, remaining)) {
            throw new InvalidClaimException("Only an OPEN claim can be split");
        }
        Person person = people.find(sheetId, before.personId()).orElseThrow();
        Claim created = claims.insert(sheetId, before.personId(), change.amount(), before.date(), before.note(),
                settings.dueBy(sheetId, person, before.date()));
        claims.updateStatus(sheetId, created.id(), List.of(ClaimStatus.DRAFT), ClaimStatus.OPEN);
        ClaimTransition.assignNumber(sheetId, created.id(), created.periodDate(), claims, periods, settings, sheets);
        claims.setOpenedBy(sheetId, created.id(), change.user());
        claims.setSplitFrom(sheetId, created.id(), before.number());
        claims.setTags(sheetId, created.id(), before.tags()); // the split-off claim carries the original's tags
        if (before.lateEntry()) {
            // A split is judged by the original claim alone: the split-off part is a late entry when the original is.
            claims.markLateEntry(sheetId, created.id());
        }
        ClaimLog.write(sheetId, created.id(), change.user(), claims, people, rates, settings, sheets);
        Claim original = claims.find(sheetId, id).orElseThrow();
        created = claims.find(sheetId, created.id()).orElseThrow();
        audit.record(ClaimAudit.line("CLAIM_SPLIT", change.user(), person, original) + " into=" + created.number());
        audit.record(ClaimAudit.line("CLAIM_OPENED", change.user(), person, created));
        return new ClaimSplit(original, created);
    }
}
