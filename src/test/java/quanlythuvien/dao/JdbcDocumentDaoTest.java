package quanlythuvien.dao;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the LIKE escaping contract. No database is involved: the DAO
 * itself is exercised only through {@code CatalogService} and this pure helper,
 * because integration tests need Docker.
 */
@DisplayName("JdbcDocumentDao - LIKE escaping")
class JdbcDocumentDaoTest {

    @Test
    @DisplayName("blank keyword means no filter")
    void likePattern_WithBlankKeyword_ReturnsNull() {
        assertThat(JdbcDocumentDao.likePattern(null)).isNull();
        assertThat(JdbcDocumentDao.likePattern("   ")).isNull();
    }

    @Test
    @DisplayName("plain keyword is wrapped in wildcards")
    void likePattern_WithPlainKeyword_WrapsWithPercent() {
        assertThat(JdbcDocumentDao.likePattern(" java ")).isEqualTo("%java%");
    }

    @Test
    @DisplayName("percent, underscore and backslash are escaped")
    void likePattern_WithWildcards_EscapesThem() {
        assertThat(JdbcDocumentDao.likePattern("a%b_c\\d")).isEqualTo("%a\\%b\\_c\\\\d%");
    }
}
