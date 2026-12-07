package quanlythuvien.dao;

import quanlythuvien.model.ReaderProfile;

import java.util.List;
import java.util.Optional;

/**
 * Read access to {@code person} rows joined with {@code reader_detail}.
 */
public interface PersonDao {

    /**
     * Loads one reader profile.
     *
     * @param personId person primary key
     * @return the profile, or empty when no reader has that id
     */
    Optional<ReaderProfile> find(String personId);

    /**
     * Searches readers by name, card code or username.
     *
     * @param keyword name/code fragment, may be {@code null}
     * @param page    1-based page number
     * @param size    maximum rows on the page
     * @return matching profiles ordered by full name
     */
    List<ReaderProfile> search(String keyword, int page, int size);

    /**
     * Counts readers matching {@link #search}.
     *
     * @param keyword name/code fragment, may be {@code null}
     * @return total number of matching readers
     */
    long count(String keyword);
}
