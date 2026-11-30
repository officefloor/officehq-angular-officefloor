package net.officefloor.hq.app.period;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** A rollover as stored: who made it, on which sheet-today, the periods it generated and the openings it set. */
public record RolloverRecord(long id, String sheetId, String fy, String madeBy, LocalDate madeOn,
        List<Long> periodIds, List<Opening> openings, boolean undone) {

    /** An amount the rollover added to a person's opening balance for a period. */
    public record Opening(long periodId, long personId, BigDecimal amount) {
    }
}
