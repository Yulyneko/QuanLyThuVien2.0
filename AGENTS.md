# Quy tắc cho agent — Do_An_Java

Áp dụng 12 rules Anti-Slop (`.anti-slop/README.md`). Maven là nguồn sự thật duy nhất.

## Bắt buộc

1. **Code mới** đặt trong `src/main/java/quanlythuvien/`; test trong `src/test/java/`.
   Không thêm file vào `QuanLyThuVien/src` (cây NetBeans cũ, chỉ tham khảo).
2. **Kiểm chứng trước khi báo xong**:
   ```powershell
   mvn -B validate
   mvn -B -DskipTests compile
   mvn -B test
   ```
   Dẫn output thật, không suy đoán.
3. **Không dùng `System.out/err`** — dùng SLF4J. Không `printStackTrace()`,
   không empty catch, không `import *`.
4. **Test trước, code sau** cho logic mới (Rule #6/#10). Test DB dùng Testcontainers,
   không phụ thuộc MySQL local.
5. **Không hạ gate** (Checkstyle/SpotBugs/PMD/JaCoCo) để cho build xanh.
   Nếu rule sai, sửa rule có ghi chú, không tắt im lặng.
6. **Không commit/push**, không đổi config toàn cục nếu chưa được yêu cầu.

## Cấu trúc gate

| Gate | Lệnh | Ngưỡng |
|------|------|--------|
| Compile | `mvn compile` | Java 17, `-Xlint` |
| Style | `mvn validate` | Checkstyle error |
| Bugs | `mvn spotbugs:check` | effort Max |
| Design | `mvn pmd:check` | ruleset riêng |
| Test | `mvn test` | JUnit 5 + Mockito |
| Coverage | `mvn verify` | line ≥ 45%, branch ≥ 35% (bootstrap) |

## Không làm

- Không sửa `pom.xml` để bỏ qua plugin thay vì sửa code.
- Không hard-code credential; dùng biến môi trường `DB_URL`, `DB_USER`, `DB_PASSWORD`.
- Không copy nguyên code từ cây `QuanLyThuVien/src` mà không refactor và test.

## Agent skills

### Issue tracker

GitHub Issues of Yulyneko/QuanLyThuVien2.0 when `gh` is available; local markdown under `.scratch/` as fallback. See `docs/agents/issue-tracker.md`.

### Triage labels

Default five-role vocabulary (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: root `GLOSSARY.md` + `docs/adr/`. See `docs/agents/domain.md`.
