package net.officefloor.hq.app.rate;

import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Stores the grade's new rate, replacing any it had from the same from-date. */
public class SaveRate {
    public void save(@Val ValidRate request, RateRepository repository, Out<Rate> rate) {
        rate.set(repository.set(request.sheetId(), request.grade(), request.pct(), request.from(), request.to(), request.user()));
    }
}
