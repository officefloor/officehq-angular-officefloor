package net.officefloor.hq.app.claim;

import java.util.Locale;
import net.officefloor.hq.app.person.PersonRepository;
import net.officefloor.hq.app.rate.Rate;
import net.officefloor.hq.app.rate.RateRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;
import jakarta.servlet.http.HttpServletRequest;
import net.officefloor.hq.app.Audit;

/** Change the claim's status, refusing a change its current status does not allow. Opening gives the
 *  claim the sheet's next number; voiding clears it. Settling fixes the claim's due at what its
 *  person's grade's rate in force on the claim's date gives (left unfixed when none is). Opening
 *  records who opened the claim; that user cannot settle it (four eyes). Voiding clears it. */
public class ApplyClaimAction {

    public void apply(@Val ClaimAction action, @Val Claim claim, @Val Sheet sheet, ClaimRepository repository,
            SheetRepository sheets, PersonRepository people, RateRepository rates, Out<ClaimNumber> numberOut, HttpServletRequest http) throws InvalidClaimException {
        ClaimStatus status = claim.getStatus();
        if (!action.allowedFrom(status)) {
            throw new InvalidClaimException("A " + status + " claim cannot be "
                    + action.to().name().toLowerCase(Locale.ROOT) + ".");
        }
        String user = Audit.user(http);
        if (action == ClaimAction.SETTLE && claim.getOpenedBy() != null && claim.getOpenedBy().equals(user)) {
            throw new InvalidClaimException("The user who opened a claim cannot settle it.");
        }
        Long had = claim.getNumber();
        switch (action) {
            case OPEN -> {
                claim.setNumber(sheets.nextClaimNumber(sheet.getId()));
                claim.setOpenedBy(user);
            }
            case VOID -> {
                claim.setNumber(null);
                claim.setOpenedBy(null);
            }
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
