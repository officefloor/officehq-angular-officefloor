package net.officefloor.hq.app.claim;

import java.math.BigDecimal;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Part-settles an open claim: splits the amount off exactly as a split does, then settles the new claim at
 * once by the user exactly as a settle does (PENDING when a clerk's settle is above the clerk limit). A split
 * or a settle that would be refused refuses the whole action, writing nothing. The four-eyes rules and the
 * proof rule are judged on the original claim (the new claim's opener is the user, who may still settle it).
 */
public class ApplyPartSettle {
    public void apply(@Val ValidSplit request, @Val Claim claim, ClaimRepository repository, SettingRepository settings,
            Out<PartSettled> response) throws InvalidClaimException {
        ApplySplit.refuse(request, claim, repository, settings);
        ApplyStatusChange.refuse(new ValidStatusChange(request.sheetId(), request.user(), ClaimStatus.Action.SETTLE, null),
                claim, repository, settings);
        SplitResponse split = ApplySplit.split(request, claim, repository);
        Claim created = repository.find(request.sheetId(), split.created().id())
                .orElseThrow(() -> new InvalidClaimException("This claim was changed by someone else. Load the sheet again."));
        boolean steward = SettingRepository.STEWARD.equals(settings.roleOf(created.sheetId(), request.user()));
        ClaimStatus to = ClaimStatus.SETTLED;
        if (!steward) {
            BigDecimal limit = settings.clerkLimit(created.sheetId());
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
        repository.log(changed, request.user());
        response.set(new PartSettled(split, ClaimResponse.from(changed, repository)));
    }
}
