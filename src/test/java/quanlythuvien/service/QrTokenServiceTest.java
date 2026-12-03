package quanlythuvien.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("QrTokenService - pure token logic")
class QrTokenServiceTest {

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final QrTokenService service = new QrTokenService();

    @Nested
    @DisplayName("generateToken")
    class GenerateToken {

        @Test
        @DisplayName("returns an 8-character token from the safe alphabet")
        void tokenShape() {
            String token = service.generateToken();

            assertThat(token).hasSize(8);
            assertThat(token).matches("^[" + ALPHABET + "]{8}$");
        }

        @Test
        @DisplayName("produces different tokens on each call")
        void tokensAreRandom() {
            Set<String> tokens = new HashSet<>();
            for (int i = 0; i < 20; i++) {
                tokens.add(service.generateToken());
            }
            assertThat(tokens).hasSizeGreaterThan(1);
        }
    }

    @Nested
    @DisplayName("hash")
    class Hash {

        @Test
        @DisplayName("matches the known SHA-256 digest")
        void knownDigest() {
            assertThat(service.hash("abc"))
                    .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        }

        @Test
        @DisplayName("is deterministic and returns lowercase hex")
        void deterministicHex() {
            String first = service.hash("token-123");
            String second = service.hash("token-123");

            assertThat(first).isEqualTo(second).matches("^[0-9a-f]{64}$");
        }
    }

    @Test
    @DisplayName("TTL is two minutes")
    void ttlIsTwoMinutes() {
        assertThat(service.getTtlSeconds()).isEqualTo(120);
    }

    @Nested
    @DisplayName("issue - request validation")
    class IssueValidation {

        @Test
        @DisplayName("rejects a null person id")
        void rejectsNullPerson() {
            assertThatThrownBy(() -> service.issue(null, "LOGIN", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("personId");
        }

        @Test
        @DisplayName("rejects a blank purpose")
        void rejectsBlankPurpose() {
            assertThatThrownBy(() -> service.issue("p1", "  ", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("purpose");
        }

        @Test
        @DisplayName("rejects an unknown purpose")
        void rejectsUnknownPurpose() {
            assertThatThrownBy(() -> service.issue("p1", "RETURN", null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Invalid purpose");
        }
    }
}
