package net.officefloor.hq.app.sheet;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The permission matrix: for each of open, settle, void, reassign, close and reopen, the roles that may take it.
 * A blank entry keeps the standing rule: open, settle, void and close by clerk and steward; reassign and reopen
 * by steward; today (change the sheet's today) by anyone but a viewer.
 */
public final class Permissions {

    /** The actions of the matrix, in the order they are shown. */
    public static final List<String> ACTIONS = List.of("open", "settle", "void", "reassign", "close", "reopen", "today");

    private static final Map<String, Set<String>> STANDING = Map.of(
            "open", Set.of("clerk", "steward"),
            "settle", Set.of("clerk", "steward"),
            "void", Set.of("clerk", "steward"),
            "close", Set.of("clerk", "steward"),
            "reassign", Set.of("steward"),
            "reopen", Set.of("steward"),
            "today", Set.of("clerk", "steward", ApplyRole.RESTRICTED));

    private Permissions() {
    }

    /**
     * The roles text normalised (each role trimmed, empties and repeats dropped, joined by commas); blank for
     * none. A role other than clerk or steward is refused.
     */
    static String normalise(String action, String text) throws InvalidSheetException {
        Set<String> roles = new LinkedHashSet<>();
        for (String part : (text == null ? "" : text).split(",")) {
            String role = part.trim();
            if (role.isEmpty()) {
                continue;
            }
            if (!ApplyRole.ROLES.contains(role)) {
                throw new InvalidSheetException("The roles for " + action
                        + " must be a comma separated list of clerk and steward, or blank.");
            }
            roles.add(role);
        }
        return String.join(",", roles);
    }

    /** Each action's roles as set on the sheet (blank = the standing rule). */
    static Map<String, String> of(String id, SheetStore store) {
        Map<String, String> set = store.permissions(id);
        Map<String, String> all = new LinkedHashMap<>();
        for (String action : ACTIONS) {
            all.put(action, set.getOrDefault(action, ""));
        }
        return all;
    }

    /** Whether the user's role on the sheet may take the action. */
    static boolean allows(String id, String action, String user, SheetStore store) {
        String set = store.permissions(id).get(action);
        String role = store.role(id, user == null ? null : user.trim());
        if ((set == null || set.isBlank()) && "today".equals(action)) {
            return !Viewers.VIEWER.equals(role); // the standing rule: anyone but a viewer
        }
        if (ApplyRole.RESTRICTED.equals(role)) {
            role = "clerk"; // a restricted user sees fewer people but may act as a clerk does
        }
        if (set == null || set.isBlank()) {
            return STANDING.getOrDefault(action, Set.of()).contains(role);
        }
        return List.of(set.split(",")).contains(role);
    }

    /** Refuse the action, with its usual error, when the user's role may not take it. */
    static void check(String id, String action, String user, SheetStore store, String error)
            throws InvalidSheetException {
        if (!allows(id, action, user, store)) {
            throw new InvalidSheetException(error);
        }
    }
}
