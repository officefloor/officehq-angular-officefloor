package net.officefloor.hq.app.sheet;

import java.util.List;

import net.officefloor.web.ObjectResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Saves the people-list columns the user switched off. It is the user's own choice of what their
 * screen shows, not a change to the sheet's data, so it writes no audit line. An unknown column is
 * refused and changes nothing.
 */
public class SaveUserColumns {
    public void save(@PathVariable("sheetId") String sheetId, @PathVariable("userName") String userName,
            @RequestBody UserColumns request, SheetRepository repository, ObjectResponse<UserColumns> response)
            throws InvalidSheetException {
        String id = sheetId == null ? "" : sheetId.trim();
        String user = userName == null ? "" : userName.trim();
        List<String> asked = request == null || request.hidden() == null ? List.of() : request.hidden();
        if (user.isEmpty() || user.length() > 200) {
            throw new InvalidSheetException("Sign in first");
        }
        if (id.isEmpty() || !repository.exists(id)) {
            throw new InvalidSheetException("Load the sheet first");
        }
        for (String c : asked) {
            if (c == null || !UserColumns.CHOICES.contains(c.trim())) {
                throw new InvalidSheetException("Unknown column: " + c);
            }
        }
        List<String> hidden = UserColumns.CHOICES.stream()
                .filter(c -> asked.stream().anyMatch(a -> a.trim().equals(c))).toList();
        repository.setHiddenColumns(id, user, hidden);
        response.send(new UserColumns(hidden));
    }
}
