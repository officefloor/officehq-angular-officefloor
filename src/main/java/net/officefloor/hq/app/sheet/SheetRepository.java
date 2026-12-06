package net.officefloor.hq.app.sheet;

import java.sql.Date;
import java.time.LocalDate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Stores the sheets. */
@Repository
public class SheetRepository {

    private final JdbcTemplate jdbc;

    public SheetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** The sheet with this id, created empty (today = the real date) when never loaded before. */
    public Sheet loadOrCreate(String id, String user) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, id);
        if (n == null || n == 0) {
            jdbc.update("MERGE INTO sheet (id, created_by, today) KEY (id) VALUES (?, ?, ?)", id, user,
                    Date.valueOf(LocalDate.now()));
        }
        return jdbc.queryForObject("SELECT today, archived FROM sheet WHERE id = ?",
                (rs, i) -> new Sheet(id, rs.getDate(1).toLocalDate(), rs.getBoolean(2)), id);
    }

    /** The sheet's today: the date every decision and default date on the sheet uses. */
    public LocalDate today(String id) {
        // a read made at the screen's preview date reads the sheet's today as that date
        return net.officefloor.hq.app.history.PreviewView.orToday(jdbc.queryForObject("SELECT today FROM sheet WHERE id = ?",
                (rs, i) -> rs.getDate(1).toLocalDate(), id));
    }

    /** Changes the sheet's today. */
    public void setToday(String id, LocalDate today) {
        jdbc.update("UPDATE sheet SET today = ? WHERE id = ?", Date.valueOf(today), id);
    }

    /** Whether the sheet is archived: false for a sheet never loaded. */
    public boolean isArchived(String id) {
        return Boolean.TRUE.equals(jdbc.query("SELECT archived FROM sheet WHERE id = ?",
                rs -> rs.next() ? rs.getBoolean(1) : Boolean.FALSE, id));
    }

    /** Archives the sheet: from now on every change to it is refused. */
    public void archive(String id) {
        jdbc.update("UPDATE sheet SET archived = TRUE WHERE id = ?", id);
    }

    /** Whether a sheet with this id has been loaded. */
    public boolean exists(String id) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM sheet WHERE id = ?", Integer.class, id);
        return n != null && n > 0;
    }

    /** The sheet's parent sheet id; null when it has none (or was never loaded). */
    public String parent(String id) {
        return jdbc.query("SELECT parent_id FROM sheet WHERE id = ?", rs -> rs.next() ? rs.getString(1) : null, id);
    }

    /** Sets the sheet's parent sheet (null: none). */
    public void setParent(String id, String parentId) {
        jdbc.update("UPDATE sheet SET parent_id = ? WHERE id = ?", parentId, id);
    }

    /**
     * The sheet's descendants: the sheets naming it as their parent, then theirs and so on, breadth first, each
     * once (never the sheet itself).
     */
    public java.util.List<String> descendants(String id) {
        java.util.List<String> out = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        seen.add(id);
        java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<>();
        queue.add(id);
        while (!queue.isEmpty()) {
            String at = queue.poll();
            for (String child : jdbc.queryForList("SELECT id FROM sheet WHERE parent_id = ? ORDER BY id", String.class, at)) {
                if (seen.add(child)) {
                    out.add(child);
                    queue.add(child);
                }
            }
        }
        return out;
    }

    /**
     * The sheet's tree, without the sheet itself: its ancestors (its parent, the parent's parent and so on, among the
     * sheets that exist) and its descendants and theirs, each once.
     */
    public java.util.List<String> tree(String id) {
        java.util.LinkedHashSet<String> out = new java.util.LinkedHashSet<>();
        String at = parent(id);
        while (at != null && !at.equals(id) && exists(at) && out.add(at)) {
            at = parent(at);
        }
        out.addAll(descendants(id));
        out.remove(id);
        return new java.util.ArrayList<>(out);
    }

    /**
     * Every sheet of the sheet's tree, the sheet itself included: its topmost ancestor (among the sheets that exist)
     * and all that ancestor's descendants, sorted by id.
     */
    public java.util.List<String> wholeTree(String id) {
        java.util.Set<String> up = new java.util.HashSet<>();
        up.add(id);
        String root = id;
        String at = parent(id);
        while (at != null && exists(at) && up.add(at)) {
            root = at;
            at = parent(at);
        }
        java.util.TreeSet<String> out = new java.util.TreeSet<>(descendants(root));
        out.add(root);
        out.add(id);
        return new java.util.ArrayList<>(out);
    }
}
