package net.officefloor.hq.app.person;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PersonRepository extends JpaRepository<Person, Long> {

    /** A sheet's people in the order they were added. */
    List<Person> findBySheetIdOrderByIdAsc(String sheetId);

    /** The person on the sheet with this name key (see {@link Person#nameKey}), if any. */
    Optional<Person> findBySheetIdAndNameKey(String sheetId, String nameKey);

    /** The people on the sheet with this contact (see {@link Person#contactKey}). */
    List<Person> findBySheetIdAndContact(String sheetId, String contact);

    Optional<Person> findByIdAndSheetId(Long id, String sheetId);

    /** The person on the sheet with this alias key (see {@link Person#nameKey}), if any. */
    @org.springframework.data.jpa.repository.Query(
            "select p from Person p join p.aliases a where p.sheetId = :sheetId and a.aliasKey = :key")
    List<Person> findBySheetIdAndAliasKey(@org.springframework.data.repository.query.Param("sheetId") String sheetId,
            @org.springframework.data.repository.query.Param("key") String key);

    /** The person on the sheet this name names: by their name, else by one of their aliases (both
     *  compared as names are: trimmed, ignoring case). */
    default Optional<Person> findBySheetIdAndNameOrAlias(String sheetId, String name) {
        String key = Person.nameKey(name);
        Optional<Person> found = findBySheetIdAndNameKey(sheetId, key);
        return found.isPresent() ? found : findBySheetIdAndAliasKey(sheetId, key).stream().findFirst();
    }

    /** Whether this name (compared as names are) is a name or an alias of someone on the sheet. */
    default boolean nameOrAliasTaken(String sheetId, String name) {
        return findBySheetIdAndNameOrAlias(sheetId, name).isPresent();
    }
}
