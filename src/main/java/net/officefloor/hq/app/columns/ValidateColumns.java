package net.officefloor.hq.app.columns;

import java.util.List;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/** Reads the columns switched off; refuses a blank user name or a column that is not one of the choices. */
public class ValidateColumns {
    public void validate(@PathVariable("user") String user, @RequestBody ColumnsRequest request,
            Out<UserColumns> body) throws InvalidColumnsException {
        String name = user == null ? "" : user.trim();
        if (name.isEmpty()) throw new InvalidColumnsException("Sign in to choose columns.");
        List<String> asked = request == null || request.hidden() == null ? List.of() : request.hidden();
        for (String c : asked) {
            if (c == null || !UserColumns.CHOICES.contains(c.trim())) {
                throw new InvalidColumnsException("The columns must be among " + String.join(", ", UserColumns.CHOICES) + ".");
            }
        }
        // kept in the order of the choices, each once
        List<String> hidden = UserColumns.CHOICES.stream()
                .filter(c -> asked.stream().anyMatch(a -> c.equals(a.trim())))
                .toList();
        body.set(new UserColumns(name, hidden));
    }
}
