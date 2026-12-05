package net.officefloor.hq.app.columns;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** Responds with the people-list columns the user has switched off (none when never chosen). */
public class RespondWithColumns {
    public void respond(@PathVariable("user") String user, ColumnsRepository repository,
            ObjectResponse<UserColumns> response) {
        String name = user == null ? "" : user.trim();
        response.send(new UserColumns(name, repository.find(name)));
    }
}
