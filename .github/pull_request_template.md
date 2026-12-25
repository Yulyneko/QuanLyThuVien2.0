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

## Checklist chất lượng (bắt buộc)

- [ ] Đã có kế hoạch/thiết kế hoặc mô tả thay đổi trước khi code
- [ ] Có test cho logic mới; `.\mvnw.cmd -B test` pass local
- [ ] `.\mvnw.cmd -B validate checkstyle:check` sạch
- [ ] `.\mvnw.cmd -B spotbugs:check pmd:check` sạch (hoặc có suppression kèm lý do)
- [ ] Coverage không giảm; `.\mvnw.cmd -B verify` pass
- [ ] Không tự merge; đã nhờ người review

## Kiểm chứng (evidence)

<!-- Dán output ngắn hoặc mô tả cách bạn đã chạy thử -->

```
.\mvnw.cmd -B clean verify
# kết quả: BUILD SUCCESS / ...
```

## Rủi ro & Rollback

<!-- Ảnh hưởng DB? Có cần migration? Rollback thế nào? -->

## Ghi chú cho reviewer

<!-- Điểm cần chú ý, phần nào chưa chắc chắn -->
