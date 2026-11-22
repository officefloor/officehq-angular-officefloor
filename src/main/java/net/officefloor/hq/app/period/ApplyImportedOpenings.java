package net.officefloor.hq.app.period;

import net.officefloor.hq.app.Audit;
import net.officefloor.plugin.variable.Out;
import net.officefloor.plugin.variable.Val;

/** Add every pasted opening balance, in order, to its person's carried figure for its period. */
public class ApplyImportedOpenings {
    public void apply(@Val ImportOpeningsChange change, PeriodRepository periods, Audit audit,
            Out<ImportOpeningsResponse> out) {
        for (ImportOpeningsChange.Line line : change.lines()) {
            periods.addOpening(change.sheetId(), line.period(), line.person().id(), line.amount());
            audit.record("OPENING_SET sheet=" + change.sheetId() + " by=" + change.user() + " name=" + line.person().name()
                    + " period=" + line.period() + " amount=" + line.amount().setScale(2).toPlainString());
        }
        out.set(new ImportOpeningsResponse(change.lines().size()));
    }
}
