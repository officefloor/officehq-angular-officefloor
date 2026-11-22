package net.officefloor.hq.app.user;

import java.util.List;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;

/** The people-list columns the user's screen hides. */
public class GetColumns {
    public void get(@PathVariable("user") String user, ColumnsRepository repository,
            ObjectResponse<ColumnsResponse> response) {
        String who = user == null ? "" : user.trim();
        response.send(new ColumnsResponse(who, who.isEmpty() ? List.of() : repository.hiddenOf(who)));
    }
}
