package net.officefloor.hq.app.rate;

import net.officefloor.plugin.variable.Val;

/** Removes the rate's newest version; the version before it, when there is one, applies again. */
public class WithdrawRate {
    public void withdraw(@Val ValidRateWithdraw request, RateRepository repository) {
        repository.withdraw(request.sheetId(), request.grade(), request.from());
    }
}
