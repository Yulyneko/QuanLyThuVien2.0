<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Đăng nhập - Quản lý thư viện</title>
    <style>
        body { font-family: system-ui, sans-serif; background: #f4f6f8; margin: 0; }
        main { max-width: 360px; margin: 12vh auto; background: #fff; padding: 2rem;
               border-radius: 8px; box-shadow: 0 2px 12px rgba(0, 0, 0, .08); }
        h1 { font-size: 1.25rem; margin: 0 0 .25rem; }
        p.hint { color: #666; font-size: .875rem; margin: 0 0 1.5rem; }
        label { display: block; font-size: .875rem; margin-bottom: .25rem; }
        input { width: 100%; box-sizing: border-box; padding: .5rem; margin-bottom: 1rem;
                border: 1px solid #ccc; border-radius: 4px; }
        button { width: 100%; padding: .6rem; border: 0; border-radius: 4px;
                 background: #1a73e8; color: #fff; font-size: 1rem; cursor: pointer; }
    </style>
</head>
<body>
<main>
    <h1>Quản lý thư viện</h1>
    <p class="hint">Trang đăng nhập tạm - chức năng xác thực sẽ được nối ở bước sau.</p>
    <form method="post" action="${pageContext.request.contextPath}/login">
        <label for="username">Tên đăng nhập</label>
        <input id="username" name="username" type="text" autocomplete="username" required>
        <label for="password">Mật khẩu</label>
        <input id="password" name="password" type="password" autocomplete="current-password" required>
        <button type="submit">Đăng nhập</button>
    </form>
</main>
</body>
</html>
