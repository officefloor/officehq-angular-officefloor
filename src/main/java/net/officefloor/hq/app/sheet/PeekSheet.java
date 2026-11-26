package net.officefloor.hq.app.sheet;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Reads the sheet named by the path without creating it: {@code sheet} is null when it does not exist. */
public class PeekSheet {

    /** The sheet as stored, or null when no such sheet exists. */
    public record Peek(Sheet sheet) {
    }

    public void peek(@PathVariable("sheetId") String sheetId, SheetRepository repository,
            ObjectResponse<Peek> response) throws InvalidSheetIdException {
        response.send(new Peek(repository.find(SheetIds.valid(sheetId))));
    }
}
