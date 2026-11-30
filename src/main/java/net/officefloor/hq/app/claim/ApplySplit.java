package net.officefloor.hq.app.claim;

import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/**
 * Splits an amount off an open claim that is not deferred: the claim keeps the rest of its amount and
 * loses any figure a statement bound it to; a new open claim with the amount split off, the same date and
 * note, the sheet's next number, opened by the user and with its due-by fixed now from the terms in force
 * on the date, names the original's number as the claim it was split from and carries the original's tags. Only a user whose role may
 * open a claim may split one (the new claim is theirs to open).
 */
public class ApplySplit {
    public void apply(@Val ValidSplit request, @Val Claim claim, ClaimRepository repository, SettingRepository settings,
            Out<SplitResponse> response) throws InvalidClaimException {
        refuse(request, claim, repository, settings);
        response.set(split(request, claim, repository));
    }

    /** Throws the refusal the split would be given, writing nothing. */
    static void refuse(ValidSplit request, Claim claim, ClaimRepository repository, SettingRepository settings)
            throws InvalidClaimException {
        if (claim.status() != ClaimStatus.OPEN) {
            throw new InvalidClaimException("Only an open claim can be split. This claim is "
                    + claim.status().name().toLowerCase() + ".");
        }
        if (claim.deferredOn(repository.today(claim.sheetId()))) {
            throw new InvalidClaimException("This claim is deferred until " + claim.deferredUntil()
                    + ": it cannot be split before then.");
        }
        if (request.amount().compareTo(claim.amount()) >= 0) {
            throw new InvalidClaimException("Split off less than the claim's amount (" + claim.amount().setScale(2).toPlainString() + ").");
        }
        if (!settings.allows(claim.sheetId(), request.user(), "open")) {
            throw new InvalidClaimException(settings.refusal(claim.sheetId(), "open", "split a claim"));
        }
    }

    /** Splits the amount off the claim (every rule already checked): the claim kept and the new open claim. */
    static SplitResponse split(ValidSplit request, Claim claim, ClaimRepository repository) throws InvalidClaimException {
        Claim kept = claim.withAmountUnbound(claim.amount().subtract(request.amount()));
        if (!repository.split(kept, claim.amount())) {
            throw new InvalidClaimException("This claim was changed by someone else. Load the sheet again.");
        }
        Claim inserted = repository.insertSplit(claim.sheetId(), claim.personId(), request.amount(), claim.date(),
                claim.note(), request.user(), claim.number(), claim.tags());
        Claim created = inserted.withStatus(ClaimStatus.OPEN, repository.nextNumber(claim.sheetId(), inserted.dueBy()))
                .withOpenedBy(request.user());
        repository.updateStatus(created, ClaimStatus.DRAFT);
        repository.updateNumber(created);
        repository.log(created, request.user());
        return new SplitResponse(ClaimResponse.from(kept, repository), ClaimResponse.from(created, repository));
    }
}
