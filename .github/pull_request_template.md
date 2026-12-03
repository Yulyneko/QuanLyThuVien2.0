## Mô tả

<!-- Tóm tắt thay đổi trong 1-3 câu. Nêu rõ vấn đề và cách giải quyết. -->

## Loại thay đổi

- [ ] Feature mới
- [ ] Bug fix
- [ ] Refactor (không đổi hành vi)
- [ ] Tài liệu / cấu hình
- [ ] Migration DB

## Liên kết

- Issue / Yêu cầu: <!-- #id hoặc mô tả -->
- ADR / Thiết kế: <!-- docs/... -->

## Checklist Anti-Slop (bắt buộc)

- [ ] **Rule #3 – Plan before build**: đã có kế hoạch/ADR hoặc mô tả thiết kế trước khi code
- [ ] **Rule #6 – Let agents test**: có test cho logic mới; `mvn test` pass local
- [ ] **Rule #7 – Fight slop with lint**: `mvn validate checkstyle:check` sạch
- [ ] **Rule #7 – Static analysis**: `mvn spotbugs:check pmd:check` sạch (hoặc có suppression kèm lý do)
- [ ] **Rule #10 – Evaluate everything**: coverage không giảm; `mvn verify` pass
- [ ] **Rule #12 – Human review**: không tự merge; đã nhờ người review

## Kiểm chứng (evidence)

<!-- Dán output ngắn hoặc mô tả cách bạn đã chạy thử -->

```
mvn clean verify
# kết quả: BUILD SUCCESS / ...
```

## Rủi ro & Rollback

<!-- Ảnh hưởng DB? Có cần migration? Rollback thế nào? -->

## Ghi chú cho reviewer

<!-- Điểm cần chú ý, phần nào chưa chắc chắn -->
