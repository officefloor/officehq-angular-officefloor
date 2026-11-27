package net.officefloor.hq.app.sheet;

import java.util.Set;
import net.officefloor.hq.app.AuditAttribution;
import org.springframework.stereotype.Component;

/**
 * Ends the audit line of a change made by a user acting as a steward by a delegation (the sheet's today inside
 * its range) with for=&lt;the steward who delegated&gt;. Lines that only report figures (ROLLUP, TOTALS, ALERT) are
 * left as they are.
 */
@Component
public class AuditDelegation implements AuditAttribution {

    /** The events that only report figures: never attributed. */
    private static final Set<String> FIGURES = Set.of("ROLLUP", "TOTALS", "ALERT");

    private final SheetStore store;

    public AuditDelegation(SheetStore store) {
        this.store = store;
    }

    @Override
    public String suffix(String event, String sheetId, String user) {
        if (FIGURES.contains(event) || user == null || user.isEmpty()) {
            return null;
        }
        String steward = store.delegator(sheetId, user);
        return steward == null ? null : "for=" + steward;
    }
}
