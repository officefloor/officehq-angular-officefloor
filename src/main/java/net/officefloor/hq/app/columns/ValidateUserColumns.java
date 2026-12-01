package net.officefloor.hq.app.columns;

import java.util.ArrayList;
import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Each column switched off must be one of the people list's columns. */
public class ValidateUserColumns {
    public void validate(@PathVariable("userName") String userName, @RequestBody UserColumnsRequest request,
            Out<UserColumnsResponse> chosen) throws InvalidColumnsException {
        String user = userName == null ? "" : userName.trim();
        if (user.isEmpty()) throw new InvalidColumnsException("");
        List<String> given = request == null || request.hidden() == null ? List.of() : request.hidden();
        for (String c : given) {
            if (c == null || !ColumnsRepository.COLUMNS.contains(c.trim())) throw new InvalidColumnsException(String.valueOf(c));
        }
        List<String> hidden = new ArrayList<>();
        for (String c : ColumnsRepository.COLUMNS) {
            if (given.stream().anyMatch(g -> g.trim().equals(c))) hidden.add(c);
        }
        chosen.set(new UserColumnsResponse(user, hidden));
    }
}
