package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Val;
import net.officefloor.web.ObjectResponse;

/** Adds each checked line's amount to the person's opening balance for the period, recording OPENING_SET; responds with the count. */
public class AddOpenings {
    public void add(@Val ValidOpenings request, PeriodRepository periods, Audit audit,
            ObjectResponse<OpeningsResponse> response) {
        for (var line : request.lines()) {
            periods.addOpening(line.period().id(), line.person().id(), line.amount());
            audit.record("OPENING_SET sheet=" + request.sheetId() + " by=" + request.user() + " name="
                    + line.person().name() + " period=" + line.period().name() + " amount="
                    + line.amount().toPlainString());
        }
        response.send(new OpeningsResponse(request.lines().size()));
    }
}
