package quanlythuvien.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * PBKDF2 hashing format, verification and the concurrency limiter.
 */
@DisplayName("PasswordHasher - PBKDF2 format, verification and concurrency cap")
class PasswordHasherTest {

    @Test
    @DisplayName("hash produces a four-part pbkdf2_sha256 string that verifies")
    void hash_ProducesVerifiableHash() {
        String hash = PasswordHasher.hash("secret-password");

        assertThat(hash.split("\\$")).hasSize(4);
        assertThat(hash).startsWith("pbkdf2_sha256$");
        assertThat(PasswordHasher.verify(hash, "secret-password")).isTrue();
        assertThat(PasswordHasher.verify(hash, "wrong-password")).isFalse();
    }

    @Test
    @DisplayName("verify rejects null, malformed and out-of-range hashes")
    void verify_RejectsInvalidHashes() {
        assertThat(PasswordHasher.verify(null, "password")).isFalse();
        assertThat(PasswordHasher.verify("not-a-hash", "password")).isFalse();
        assertThat(PasswordHasher.verify("md5$1$c2FsdA==$aGFzaA==", "password")).isFalse();
        assertThat(PasswordHasher.verify(
                "pbkdf2_sha256$1000$c2FsdA==$aGFzaA==", "password")).isFalse();
        assertThat(PasswordHasher.verify(
                "pbkdf2_sha256$999999999$c2FsdA==$aGFzaA==", "password")).isFalse();
    }

    @Test
    @DisplayName("concurrent hashes finish and return every semaphore permit")
    void hash_ConcurrentCalls_ReleaseAllPermits() throws Exception {
        int initialPermits = PasswordHasher.PBKDF2_LIMITER.availablePermits();
        int callers = initialPermits + 4;
        ExecutorService pool = Executors.newFixedThreadPool(callers);
        CountDownLatch start = new CountDownLatch(1);
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (int i = 0; i < callers; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return PasswordHasher.hash("parallel-secret");
                }));
            }
            start.countDown();
            for (Future<String> future : futures) {
                assertThat(PasswordHasher.verify(future.get(60, TimeUnit.SECONDS),
                        "parallel-secret")).isTrue();
            }
        } finally {
            pool.shutdownNow();
        }
        assertThat(PasswordHasher.PBKDF2_LIMITER.availablePermits()).isEqualTo(initialPermits);
    }
}
