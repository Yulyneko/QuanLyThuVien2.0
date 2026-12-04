<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Không có quyền truy cập - Quản lý thư viện</title>
    <style>
        body { font-family: system-ui, sans-serif; background: #f4f6f8; margin: 0; }
        main { max-width: 480px; margin: 12vh auto; background: #fff; padding: 2rem;
               border-radius: 8px; box-shadow: 0 2px 12px rgba(0, 0, 0, .08); }
        h1 { font-size: 1.5rem; margin: 0 0 .5rem; color: #b3261e; }
        p { color: #444; }
        a { color: #1a73e8; }
    </style>
</head>
<body>
<main>
    <h1>403 - Không có quyền truy cập</h1>
    <p>Tài khoản của bạn không được phép truy cập trang này.</p>
    <p><a href="${pageContext.request.contextPath}/">Về trang chủ</a></p>
</main>
</body>
</html>
