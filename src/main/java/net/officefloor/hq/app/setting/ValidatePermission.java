package net.officefloor.hq.app.setting;

import java.util.LinkedHashSet;
import java.util.Set;
import net.officefloor.plugin.variable.Out;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * Reads an entry of the permission matrix: the action (open, settle, void, reassign, close, reopen or today) and the
 * roles that may take it, a comma separated list of clerk and steward (blank: the standing rule). Refuses any
 * other action or role.
 */
public class ValidatePermission {
    public void validate(@PathVariable("action") String action, @RequestBody SettingRequest request,
            Out<Permission> body) throws InvalidSettingException {
        String a = action == null ? "" : action.trim();
        if (!SettingsRepository.PERMISSION_ACTIONS.contains(a)) {
            throw new InvalidSettingException("No such action: " + a + ".");
        }
        String value = request == null || request.value() == null ? "" : request.value().trim();
        if (value.isEmpty()) {
            body.set(new Permission(a, ""));
            return;
        }
        Set<String> roles = new LinkedHashSet<>();
        for (String part : value.split(",", -1)) {
            String r = part.trim();
            if (!"clerk".equals(r) && !"steward".equals(r)) {
                throw new InvalidSettingException(
                        "The roles for " + a + " must be a comma separated list of clerk and steward, or blank.");
            }
            roles.add(r);
        }
        body.set(new Permission(a, String.join(",", roles)));
    }
}
