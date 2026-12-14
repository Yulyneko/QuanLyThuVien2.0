<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Không có quyền truy cập - Quản lý thư viện</title>
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link rel="stylesheet"
          href="https://fonts.googleapis.com/css2?family=Cormorant+Garamond:wght@500;600;700&amp;family=Crimson+Pro:ital,wght@0,300;0,400;0,600;1,400&amp;display=swap">
    <c:url var="themeCss" value="/assets/css/theme.css"/>
    <link rel="stylesheet" href="<c:out value='${themeCss}'/>">
    <style>
        .denied {
            max-width: 520px;
            margin: 12vh auto;
            padding: 40px;
            background: var(--surface);
            border: 1px solid var(--line);
            border-top: 3px solid var(--mahogany);
            border-radius: 10px;
            box-shadow: var(--shadow);
            text-align: center;
        }
        .denied .code {
            font-family: var(--font-display);
            font-size: 3.4rem;
            line-height: 1;
            color: var(--mahogany);
            margin: 0 0 8px;
        }
        .denied h1 { font-size: 1.5rem; margin-bottom: 12px; }
        .denied p { color: var(--ink-muted); }
        .denied a.btn { margin-top: 12px; text-decoration: none; }
    </style>
</head>
<body>
<main class="denied">
    <p class="code">403</p>
    <h1>Không có quyền truy cập</h1>
    <p>Tài khoản của bạn không được phép truy cập trang này.</p>
    <c:url var="homeUrl" value="/catalog"/>
    <a class="btn" href="<c:out value='${homeUrl}'/>">Về mục tra cứu tài liệu</a>
</main>
</body>
</html>
