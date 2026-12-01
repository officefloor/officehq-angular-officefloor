package net.officefloor.hq.app.columns;

import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;

/** The user's people-list columns (none switched off when never chosen). */
public class LoadUserColumns {
    public void load(@PathVariable("userName") String userName, ColumnsRepository repository,
            Out<UserColumnsResponse> found) {
        String user = userName == null ? "" : userName.trim();
        found.set(new UserColumnsResponse(user, repository.hidden(user)));
    }
}
