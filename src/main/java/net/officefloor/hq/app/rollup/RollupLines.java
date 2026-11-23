package net.officefloor.hq.app.rollup;

import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;

/** The ROLLUP and TOTALS audit lines of a change. */
public final class RollupLines {

    private RollupLines() {
    }

    /** Write the ROLLUP and TOTALS lines for the figures that moved from {@code before} to {@code after}. */
    public static void record(RollupSnapshot before, RollupSnapshot after, Sheet sheet, Audit audit, String user) {
        for (Map.Entry<Long, RollupSnapshot.Figures> entry : after.people().entrySet()) {
            RollupSnapshot.Figures now = entry.getValue();
            if (!now.sameFiguresAs(before.people().get(entry.getKey()))) {
                audit.change("ROLLUP", sheet.getId(), user, "person=" + now.name(), "claimed=" + now.claimed(),
                        "due-total=" + now.dueTotal(), "overdue-total=" + now.overdueTotal());
            }
        }
        if (!after.claimedTotal().equals(before.claimedTotal()) || !after.dueTotal().equals(before.dueTotal())
                || !after.overdueTotal().equals(before.overdueTotal())) {
            audit.change("TOTALS", sheet.getId(), user, "claimed-total=" + after.claimedTotal(),
                    "due-total=" + after.dueTotal(), "overdue-total=" + after.overdueTotal());
        }
    }
}
