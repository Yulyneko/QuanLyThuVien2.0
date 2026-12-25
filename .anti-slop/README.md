# Anti-Slop Factory — QuanLyThuVien

Áp dụng 12 quy tắc từ **Dex Horthy – "12 Rules for a Software Factory That Doesn't Ship Slop"** cho repo này.

## Bản đồ quy tắc → công cụ

| # | Quy tắc | Công cụ / nơi thực thi |
|---|---------|------------------------|
| 1 | Forward & Back Pressure | Maven lifecycle + GitHub Actions `ci.yml` |
| 2 | Know Your Enemy | `README.md` – kiến trúc & giới hạn agent |
| 3 | Plan Before Build | `.github/pull_request_template.md` + `docs/` |
| 4 | Don't Over-Plan | ADR ngắn; không bắt buộc spec dài |
| 5 | Align Visually | `docs/diagrams/*.puml` (class, ERD) và `docs/diagrams/*.html` (lifecycle, usecase) |
| 6 | Let Agents Test | JUnit 5 + Mockito (unit) + MariaDB thật qua `DB_IT_URL` (`src/test/`, profile `it`) |
| 7 | Fight Slop with Lint | `checkstyle.xml`, `spotbugs-exclude.xml`, `pmd-ruleset.xml` |
| 8 | Slop as Deliberate Tool | Chỉ prototype ngoài `src/`; không merge vào `main` |
| 9 | Let Models Experiment | Chưa bật feature flag – ghi chú nếu thêm |
| 10 | Accumulate & Evaluate | JaCoCo ≥45% line / ≥35% branch (bootstrap); báo cáo lưu artifact 7 ngày |
| 11 | Unified Forge | 1 pipeline: validate → analysis → test → build → security |
| 12 | Human Review | PR template + required reviewer; không auto-merge |

## Lệnh nhanh

```powershell
.\mvnw.cmd -B validate checkstyle:check      # lint nhanh
.\mvnw.cmd -B spotbugs:check pmd:check       # phân tích tĩnh
.\mvnw.cmd -B verify                         # full gate (test + coverage + package)
.\mvnw.cmd -B org.owasp:dependency-check-maven:check  # bảo mật dependency
```

## Ngưỡng chất lượng

- Checkstyle: 0 lỗi mức `error`
- SpotBugs: effort=Max, threshold=Low
- PMD: `pmd-ruleset.xml`
- Coverage: line ≥ 45%, branch ≥ 35% (bootstrap, tăng dần khi có test DAO)
- Dependency: chặn CVSS ≥ 7

## Quy ước

- Không `System.out/err` trong `src/main` → dùng SLF4J.
- Không `TODO`/`FIXME` không kèm mã ticket.
- Method ≤ 80 dòng, complexity ≤ 12 (warning).
- Mọi thay đổi schema phải cập nhật `src/test/resources/schema.sql` và có migration ghi chú.
