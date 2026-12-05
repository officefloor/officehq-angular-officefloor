package net.officefloor.hq.app.setting;

import net.officefloor.hq.app.sheet.SheetRepository;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads the parent sheet (blank: none); refuses this sheet itself, a sheet never loaded, and a sheet that has
 * this sheet as an ancestor.
 */
public class ValidateParent {
    public void validate(@RequestBody SettingRequest request, @PathVariable("sheetId") String sheetId,
            SheetRepository sheets, Out<Parent> body) throws InvalidSettingException {
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new Parent(null));
            return;
        }
        String self = sheetId.trim();
        if (value.equals(self)) {
            throw new InvalidSettingException("A sheet cannot be its own parent.");
        }
        if (!sheets.exists(value)) {
            throw new InvalidSettingException("The parent must be a sheet that has been loaded.");
        }
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String at = sheets.parent(value); at != null && seen.add(at); at = sheets.parent(at)) {
            if (at.equals(self)) {
                throw new InvalidSettingException("The parent cannot be a sheet that has this sheet as an ancestor.");
            }
        }
        body.set(new Parent(value));
    }
}
