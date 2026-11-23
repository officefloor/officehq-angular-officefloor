package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A rollover as logged: the fiscal year rolled over (FY<yyyy>), who made it, the sheet's today then, the periods it
 * generated and the opening balances it added; {@code undone} once undone.
 */
public record RolloverRecord(long id, String sheetId, String fy, String madeBy, LocalDate madeOn, boolean undone,
        List<String> periods, List<Opening> openings) {

    /** An amount a rollover added to a person's opening for a period. */
    public record Opening(String periodName, long personId, BigDecimal amount) {
    }
}
