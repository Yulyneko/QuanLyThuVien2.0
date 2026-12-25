# Quy tắc cho agent — Do_An_Java

Áp dụng 12 rules Anti-Slop (`.anti-slop/README.md`). Maven là nguồn sự thật duy nhất (dùng `.\mvnw.cmd`).

## Bắt buộc

1. **Code mới** đặt trong `src/main/java/quanlythuvien/`; test trong `src/test/java/`.
2. **Kiểm chứng trước khi báo xong**:
   ```powershell
   .\mvnw.cmd -B validate
   .\mvnw.cmd -B -DskipTests compile
   .\mvnw.cmd -B test
   ```
   Dẫn output thật, không suy đoán.
3. **Không dùng `System.out/err`** — dùng SLF4J. Không `printStackTrace()`,
   không empty catch, không `import *`.
4. **Test trước, code sau** cho logic mới (Rule #6/#10). Test DB (`*IT.java`, profile `it`)
   dùng MariaDB thật qua `DB_IT_URL`/`DB_IT_USER`/`DB_IT_PASSWORD`, không dùng Testcontainers;
   thiếu biến thì IT tự bỏ qua.
5. **Không hạ gate** (Checkstyle/SpotBugs/PMD/JaCoCo) để cho build xanh.
   Nếu rule sai, sửa rule có ghi chú, không tắt im lặng.
6. **Không commit/push**, không đổi config toàn cục nếu chưa được yêu cầu.

## Cấu trúc gate

| Gate | Lệnh | Ngưỡng |
|------|------|--------|
| Compile | `.\mvnw.cmd compile` | Java 17, `-Xlint` |
| Style | `.\mvnw.cmd validate` | Checkstyle error |
| Bugs | `.\mvnw.cmd spotbugs:check` | effort Max |
| Design | `.\mvnw.cmd pmd:check` | ruleset riêng |
| Test | `.\mvnw.cmd test` | JUnit 5 + Mockito |
| Coverage | `.\mvnw.cmd verify` | line ≥ 45%, branch ≥ 35% (bootstrap) |

## Không làm

- Không sửa `pom.xml` để bỏ qua plugin thay vì sửa code.
- Không hard-code credential; dùng biến môi trường `DB_URL`, `DB_USER`, `DB_PASSWORD`.
- Không sửa trực tiếp nguồn/tài liệu ngoài cây repo này.

## Agent skills

### Issue tracker

GitHub Issues of Yulyneko/QuanLyThuVien2.0 when `gh` is available; local markdown under `.scratch/` as fallback. See `docs/agents/issue-tracker.md`.

### Triage labels

Default five-role vocabulary (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.
