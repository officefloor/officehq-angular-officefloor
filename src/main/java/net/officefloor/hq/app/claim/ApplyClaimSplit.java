package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import java.util.List;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.period.PeriodRepository;
import net.officefloor.hq.app.person.Person;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.rollup.Rollup;
import net.officefloor.hq.app.setting.SettingsRepository;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Split an amount (more than 0.00, less than the claim's amount) off an OPEN claim not deferred and not in a closed
 * period, by a user whose role may open a claim. The claim keeps the rest of its amount and is released from any
 * statement binding; a new OPEN claim with the split-off amount, the same date, note and tags, the next number, opened by
 * the user, its due-by fixed now from the terms in force on the date, and split from the original's number, is listed
 * as the person's newest claim. Writes CLAIM_SPLIT (the original, ending into=&lt;new number&gt;), then CLAIM_OPENED
 * for the new claim, then the rollup lines. Anything else is refused, changing nothing.
 */
public class ApplyClaimSplit {
    public void apply(@PathVariable("claimId") String claimId, @Val ClaimSplitChange change,
            ClaimRepository claims, PersonRepository people, RateRepository rates, PeriodRepository periods,
            SettingsRepository settings, SheetRepository sheets, Audit audit, Rollup rollup, Out<ClaimSplit> out)
            throws ClaimNotFoundException, InvalidClaimException {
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
        Rollup.Snapshot figures = rollup.snapshot(sheetId);
        BigDecimal remaining = before.amount().subtract(change.amount()).setScale(2);
        if (!claims.splitOff(sheetId, id, remaining)) {
            throw new InvalidClaimException("Only an OPEN claim can be split");
        }
        Person person = people.find(sheetId, before.personId()).orElseThrow();
        Claim created = claims.insert(sheetId, before.personId(), change.amount(), before.date(), before.note(),
                settings.dueBy(sheetId, person.gradeOn(before.date()), person.termsOn(before.date()), before.date()));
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
        rollup.record(sheetId, change.user(), figures);
        out.set(new ClaimSplit(original, created));
    }
}
