package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Change the claim's status, refusing a change its current status does not allow. Opening gives the
 *  claim the sheet's next number; voiding clears it. Settling fixes the claim's due at what its
 *  person's grade's rate in force on the claim's date gives (left unfixed when none is). */
public class ApplyClaimAction {

    public void apply(@Val ClaimAction action, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            SheetRepository sheets, PersonRepository people, RateRepository rates, Out<ClaimNumber> numberOut) throws InvalidClaimException {
        ClaimStatus status = claim.getStatus();
        if (!action.allowedFrom(status)) {
            throw new InvalidClaimException("A " + status + " claim cannot be "
                    + action.to().name().toLowerCase(Locale.ROOT) + ".");
        }
        Long had = claim.getNumber();
        switch (action) {
            case OPEN -> claim.setNumber(sheets.nextClaimNumber(sheet.getId()));
            case VOID -> claim.setNumber(null);
            case SETTLE -> claim.setSettledDue(people.findByIdAndSheetId(claim.getPersonId(), sheet.getId())
                    .map(p -> Rate.pctOn(rates.findBySheetIdAndGrade(sheet.getId(), p.getGrade()), p.getGrade(),
                            claim.getDate()))
                    .map(pct -> Rate.due(claim.getAmount(), pct)).orElse(null));
        }
        claim.setStatus(action.to());
        repository.save(claim);
        numberOut.set(new ClaimNumber(action == ClaimAction.VOID ? had : claim.getNumber()));
    }
}
