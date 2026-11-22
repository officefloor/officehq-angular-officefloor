package net.officefloor.hq.app.user;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Choose which people-list columns the user's screen hides. Display only: no audit line. */
public class SetColumns {
    public void put(@PathVariable("user") String user, @RequestBody ColumnsRequest request,
            ColumnsRepository repository, ObjectResponse<ColumnsResponse> response) throws InvalidColumnsException {
        String who = user == null ? "" : user.trim();
        if (who.isEmpty()) {
            throw new InvalidColumnsException("Sign in first");
        }
        if (who.length() > 200) {
            throw new InvalidColumnsException("A user name is at most 200 characters");
        }
        Set<String> hidden = new LinkedHashSet<>();
        if (request != null && request.hidden() != null) {
            for (String key : request.hidden()) {
                String k = key == null ? "" : key.trim();
                if (!ColumnsRepository.KEYS.contains(k)) {
                    throw new InvalidColumnsException("Unknown column: " + k);
                }
                hidden.add(k);
            }
        }
        repository.setHidden(who, hidden);
        response.send(new ColumnsResponse(who, repository.hiddenOf(who)));
    }
}
