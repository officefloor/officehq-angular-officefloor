package net.officefloor.hq.app.sheet;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the user's locale on the sheet (en unless chosen). */
public class GetUserLocale {
    public void get(@PathVariable("sheetId") String sheetId, @PathVariable("userName") String userName,
            SheetRepository repository, ObjectResponse<UserLocale> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        String user = userName == null ? "" : userName.trim();
        response.send(new UserLocale(repository.locale(id, user)));
    }
}
