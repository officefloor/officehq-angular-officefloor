package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Part-settles an open claim: splits the amount off exactly as a split does, then settles the new claim at
 * once by the user exactly as a settle does (PENDING when a clerk's settle is above the clerk limit). A split
 * or a settle that would be refused refuses the whole action, writing nothing. The four-eyes rules and the
 * proof rule are judged on the original claim (the new claim's opener is the user, who may still settle it). The
 * split's lines (CLAIM_SPLIT, CLAIM_OPENED and the figures it moved) are recorded here, before the settle.
 */
public class ApplyPartSettle {
    public void apply(@Val ValidSplit request, @Val Claim claim, ClaimRepository repository, SettingRepository settings,
            net.officefloor.hq.app.Audit audit, net.officefloor.hq.app.Rollup rollup, Out<PartSettled> response)
            throws InvalidClaimException {
        ApplySplit.refuse(request, claim, repository, settings);
        ApplyStatusChange.refuse(new ValidStatusChange(request.sheetId(), request.user(), ClaimStatus.Action.SETTLE, null),
                claim, repository, settings);
        // The split's lines and the figures it moved come before the settle; held back until the settle goes through.
        audit.hold();
        try {
            PartSettled done = settle(request, claim, repository, settings, audit, rollup);
            audit.release();
            response.set(done);
        } catch (InvalidClaimException | RuntimeException e) {
            audit.discard();
            throw e;
        }
    }

    private static PartSettled settle(ValidSplit request, Claim claim, ClaimRepository repository, SettingRepository settings,
            net.officefloor.hq.app.Audit audit, net.officefloor.hq.app.Rollup rollup) throws InvalidClaimException {
        SplitResponse split = ApplySplit.split(request, claim, repository);
        audit.record(ClaimAudit.line("CLAIM_SPLIT", request.sheetId(), request.user(), split.original(),
                split.original().number(), repository) + " into=" + (split.created().number() == null ? "" : split.created().number()));
        audit.record(ClaimAudit.line("CLAIM_OPENED", request.sheetId(), request.user(), split.created(),
                split.created().number(), repository));
        rollup.record(request.sheetId(), request.user());
        Claim created = repository.find(request.sheetId(), split.created().id())
                .orElseThrow(() -> new InvalidClaimException("This claim was changed by someone else. Load the sheet again."));
        boolean steward = SettingRepository.STEWARD.equals(settings.roleOf(created.sheetId(), request.user()));
        ClaimStatus to = ClaimStatus.SETTLED;
        if (!steward) {
            // the clerk limit in force on the claim's own date
            BigDecimal limit = settings.clerkLimitOn(created.sheetId(),
                    repository.gradeAt(created, repository.today(created.sheetId())), created.date());
            BigDecimal due = repository.due(created);
            if (limit != null && due != null && due.compareTo(limit) > 0) {
                to = ClaimStatus.PENDING;
            }
        }
        Claim changed = created.withStatus(to, created.number());
        if (to == ClaimStatus.SETTLED) {
            changed = changed.withSettledDue(repository.due(created));
        }
        if (!repository.updateStatus(changed, created.status())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        if (to == ClaimStatus.SETTLED && changed.number() == null) {
            // Numbered at settlement.
            changed = changed.withStatus(to, repository.nextNumber(created.sheetId(), created.dueBy()));
            repository.updateNumber(changed);
        }
        repository.log(changed, request.user());
        return new PartSettled(split, ClaimResponse.from(changed, repository));
    }
}
