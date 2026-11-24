package net.officefloor.hq.app.rate;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Optional;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.setting.SheetRole;
import net.officefloor.hq.app.setting.SheetRoleRepository;
import net.officefloor.hq.app.sheet.Sheet;
import net.officefloor.plugin.variable.Val;

/** Withdraw the newest version of the grade's rate for the from-date (steward only): the version before
 *  it, when there is one, applies again; with none before it the rate is gone. Anyone else, or a rate
 *  the sheet does not have, is refused, changing nothing. */
public class ApplyRateWithdrawal {

    public void apply(@Val RateWithdrawal withdrawal, @Val Sheet sheet, RateRepository repository,
            RateVersionRepository versions, SheetRoleRepository roles, HttpServletRequest http)
            throws InvalidRateException {
        if (!SheetRole.STEWARD.equals(roles.roleOf(sheet.getId(), Audit.user(http)))) {
            throw new InvalidRateException("Only a steward can withdraw a rate.");
        }
        Optional<Rate> found = repository.findRate(sheet.getId(), withdrawal.grade(), withdrawal.from());
        if (found.isEmpty()) {
            throw new InvalidRateException("The sheet has no such rate to withdraw.");
        }
        Rate rate = found.get();
        List<RateVersion> older = versions.findByRateIdOrderByVersionAsc(rate.getId());
        if (older.isEmpty()) {
            repository.delete(rate);
            return;
        }
        RateVersion previous = older.get(older.size() - 1);
        rate.setPct(previous.getPct());
        rate.setTo(previous.getTo());
        rate.setVersion(previous.getVersion());
        versions.delete(previous);
        repository.save(rate);
    }
}
