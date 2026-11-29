package net.officefloor.hq.app.sheet;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the people-list columns the user switched off on the sheet (none unless chosen). */
public class GetUserColumns {
    public void get(@PathVariable("sheetId") String sheetId, @PathVariable("userName") String userName,
            SheetRepository repository, ObjectResponse<UserColumns> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        String user = userName == null ? "" : userName.trim();
        response.send(new UserColumns(repository.hiddenColumns(id, user)));
    }
}
