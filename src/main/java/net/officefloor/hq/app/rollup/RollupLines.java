package net.officefloor.hq.app.rollup;

import java.util.Map;
import net.officefloor.hq.app.Audit;
import net.officefloor.hq.app.sheet.Sheet;

/** The ROLLUP and TOTALS audit lines of a change. */
public final class RollupLines {

    private RollupLines() {
    }

    /** Whether a shown due-total is above {@code threshold} ("" or n/a: no due-total, never above). */
    private static boolean above(String dueTotal, java.math.BigDecimal threshold) {
        if (dueTotal == null) {
            return false;
        }
        try {
            return new java.math.BigDecimal(dueTotal.trim()).compareTo(threshold) > 0;
        } catch (NumberFormatException e) {
            return false;
        }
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
        java.math.BigDecimal threshold = sheet.getAlertThreshold();
        if (threshold != null) {
            for (Map.Entry<Long, RollupSnapshot.Figures> entry : after.people().entrySet()) {
                RollupSnapshot.Figures now = entry.getValue();
                RollupSnapshot.Figures was = before.people().get(entry.getKey());
                if (above(now.dueTotal(), threshold) && (was == null || !above(was.dueTotal(), threshold))) {
                    audit.change("ALERT", sheet.getId(), user, "name=" + now.name(), "due-total=" + now.dueTotal());
                }
            }
        }
    }
}
