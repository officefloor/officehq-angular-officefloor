package net.officefloor.hq.app.sheet;

import java.util.List;
import java.util.Map;

/** The permission matrix: the actions it covers, the key a setting gives each, and the standing rule an action
 *  without an entry keeps (open, settle, void and close by clerk and steward; reassign and reopen by steward; the sheet's today by
 *  anyone but a viewer). */
public final class Permissions {
    public static final String PREFIX = "perm-";
    public static final List<String> ACTIONS = List.of("open", "settle", "void", "reassign", "close", "reopen", "today");
    private static final Map<String, String> STANDING = Map.of("open", "clerk,steward", "settle", "clerk,steward",
            "void", "clerk,steward", "close", "clerk,steward", "reassign", "steward", "reopen", "steward",
            "today", "clerk,steward");

    private Permissions() {
    }

    /** The action a setting key names, or null when it is not a permission key. */
    public static String actionOf(String key) {
        if (key == null || !key.startsWith(PREFIX)) {
            return null;
        }
        String action = key.substring(PREFIX.length());
        return ACTIONS.contains(action) ? action : null;
    }

    /** Whether a role may take an action, given the roles set for it (null or blank: the standing rule). */
    public static boolean allows(String action, String setRoles, String role) {
        if ("restricted".equals(role)) {
            role = "clerk"; // a restricted user sees fewer people, and acts as a clerk
        }
        String roles = setRoles == null || setRoles.isBlank() ? STANDING.get(action) : setRoles;
        for (String r : roles.split(",")) {
            if (r.trim().equals(role)) {
                return true;
            }
        }
        return false;
    }
}
