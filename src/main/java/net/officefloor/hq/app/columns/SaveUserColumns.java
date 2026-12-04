package net.officefloor.hq.app.columns;

import java.util.List;
import net.officefloor.hq.app.SignedInUser;
import net.officefloor.hq.app.sheet.InvalidSheetRequestException;
import net.officefloor.hq.app.sheet.SheetIds;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

/**
 * PUT /api/user-columns/{sheetId}: save the people-list columns the signed-in user switches off on the sheet.
 * It is the user's own display choice: it changes nothing on the sheet and is not audited (so it is outside
 * /api/sheets/, which an archived sheet, a viewer role or an as-of date would refuse). Refused for an unknown column.
 */
public class SaveUserColumns {
    public void save(@PathVariable("sheetId") String sheetId, @RequestBody ColumnsRequest request,
            ColumnStore columns, @RequestHeader(name = SignedInUser.HEADER, required = false) String user,
            ObjectResponse<UserColumns> response) throws InvalidSheetRequestException {
        String sheet = SheetIds.check(sheetId);
        List<String> asked = request == null || request.hidden() == null ? List.of() : request.hidden();
        for (String c : asked) {
            if (c == null || !ColumnStore.COLUMNS.contains(c.trim())) {
                throw new InvalidSheetRequestException("Choose only columns of the people list.");
            }
        }
        // Kept in the order the columns are offered, each once.
        List<String> hidden = ColumnStore.COLUMNS.stream().filter(c -> asked.stream().anyMatch(a -> a.trim().equals(c)))
                .toList();
        columns.save(sheet, SignedInUser.name(user), hidden);
        response.send(new UserColumns(hidden));
    }
}
