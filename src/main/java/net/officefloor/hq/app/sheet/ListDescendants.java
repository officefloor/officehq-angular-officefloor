package net.officefloor.hq.app.sheet;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.officefloor.hq.app.setting.SettingRepository;
import net.officefloor.web.ObjectResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * Responds with the sheet's descendants: its children (the sheets naming it as their parent), their
 * children, and so on, nearest first; each sheet once, the sheet itself never. With an as-of date, the
 * tree as it stood at the end of that day: each sheet's parent as last saved while that sheet's today was
 * on or before the date, and each sheet with that date as its today.
 */
public class ListDescendants {
    public void list(@PathVariable("sheetId") String sheetId,
            @RequestParam(value = "asOf", required = false) String asOf, JdbcTemplate jdbc, SheetRepository sheets,
            ObjectResponse<List<SheetResponse>> response) {
        String id = sheetId == null ? "" : sheetId.trim();
        LocalDate date = null;
        if (asOf != null && !asOf.isBlank()) {
            try {
                date = LocalDate.parse(asOf.trim());
            } catch (java.time.format.DateTimeParseException e) {
                date = null;
            }
        }
        Map<String, List<String>> childrenAsOf = date == null ? null : childrenAsOf(jdbc, date);
        List<SheetResponse> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        seen.add(id);
        Deque<String> queue = new ArrayDeque<>();
        queue.add(id);
        while (!queue.isEmpty()) {
            String at = queue.poll();
            List<String> children = childrenAsOf != null ? childrenAsOf.getOrDefault(at, List.of())
                    : jdbc.queryForList(
                            "SELECT s.sheet_id FROM sheet_setting s JOIN sheet h ON h.id = s.sheet_id"
                                    + " WHERE s.setting_key = ? AND s.setting_value = ? ORDER BY s.sheet_id",
                            String.class, SettingRepository.PARENT, at);
            for (String child : children) {
                if (!seen.add(child)) continue;
                if (date == null) {
                    out.add(SheetResponse.of(child, sheets));
                } else {
                    SheetResponse now = SheetResponse.of(child, sheets);
                    LocalDate on = now.archivedOn() == null ? null : LocalDate.parse(now.archivedOn());
                    boolean archived = now.archived() && on != null && !on.isAfter(date);
                    out.add(new SheetResponse(child, date.toString(), archived, archived ? now.archivedOn() : null,
                            now.lastBatch()));
                }
                queue.add(child);
            }
        }
        response.send(out);
    }

    /** Each sheet's children as the parents stood at the end of the date, by parent, children by id. */
    private static Map<String, List<String>> childrenAsOf(JdbcTemplate jdbc, LocalDate date) {
        Map<String, String> parent = new HashMap<>();
        Set<String> logged = new HashSet<>();
        jdbc.query("SELECT l.sheet_id, l.setting_value, l.made_on FROM sheet_setting_log l JOIN sheet h ON h.id = l.sheet_id"
                + " WHERE l.setting_key = ? ORDER BY l.id", (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    String sheet = rs.getString(1);
                    logged.add(sheet);
                    if (!rs.getDate(3).toLocalDate().isAfter(date)) parent.put(sheet, rs.getString(2));
                }, SettingRepository.PARENT);
        // a parent saved before its history began counts as saved at the beginning of time
        jdbc.query("SELECT s.sheet_id, s.setting_value FROM sheet_setting s JOIN sheet h ON h.id = s.sheet_id"
                + " WHERE s.setting_key = ?", (org.springframework.jdbc.core.RowCallbackHandler) rs -> {
                    if (!logged.contains(rs.getString(1))) parent.put(rs.getString(1), rs.getString(2));
                }, SettingRepository.PARENT);
        Map<String, List<String>> children = new HashMap<>();
        for (var e : new TreeMap<>(parent).entrySet()) {
            String p = e.getValue() == null ? "" : e.getValue().trim();
            if (p.isEmpty()) continue;
            children.computeIfAbsent(p, k -> new ArrayList<>()).add(e.getKey());
        }
        return children;
    }
}
