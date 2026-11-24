package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.util.List;

/** Each person's open figure at the end of the old fiscal year's last period, in the sheet's person order. */
public record RolloverOpenings(List<Opening> openings) {

    public record Opening(long personId, String name, BigDecimal amount) {
    }
}
