<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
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
        h1 { font-size: 1.25rem; margin: 0 0 1.5rem; }
        label { display: block; font-size: .875rem; margin-bottom: .25rem; }
        input { width: 100%; box-sizing: border-box; padding: .5rem; margin-bottom: 1rem;
                border: 1px solid #ccc; border-radius: 4px; }
        button { width: 100%; padding: .6rem; border: 0; border-radius: 4px;
                 background: #1a73e8; color: #fff; font-size: 1rem; cursor: pointer; }
        p.error { background: #fdecea; color: #b3261e; border-radius: 4px;
                  padding: .5rem .75rem; font-size: .875rem; margin: 0 0 1rem; }
    </style>
</head>
<body>
<main>
    <h1>Quản lý thư viện</h1>
    <c:if test="${not empty error}">
        <p class="error" role="alert"><c:out value="${error}"/></p>
    </c:if>
    <c:url var="loginUrl" value="/login"/>
    <form method="post" action="${loginUrl}">
        <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
        <label for="username">Tên đăng nhập</label>
        <input id="username" name="username" type="text" autocomplete="username"
               value="<c:out value='${username}'/>" required autofocus>
        <label for="password">Mật khẩu</label>
        <input id="password" name="password" type="password" autocomplete="current-password" required>
        <button type="submit">Đăng nhập</button>
    </form>
</main>
</body>
</html>
