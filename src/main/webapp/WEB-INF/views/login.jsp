<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="color-scheme" content="light">
    <title>Đăng nhập - Quản lý thư viện</title>
    <c:url var="themeCss" value="/assets/css/theme.css">
        <c:param name="v" value="20261228-1"/>
    </c:url>
    <link rel="stylesheet" href="<c:out value='${themeCss}'/>">
    <c:url var="favicon" value="/assets/img/favicon.png"/>
    <link rel="icon" type="image/png" href="<c:out value='${favicon}'/>">
</head>
<body class="auth-page">
<main class="auth">
    <section class="auth-plate">
        <c:url var="catalogHome" value="/catalog"/>
        <a class="auth-brand" href="<c:out value='${catalogHome}'/>">
            <span class="brand-mark" aria-hidden="true">TL</span>
            <span>Quản lý thư viện</span>
        </a>

        <div class="auth-copy">
            <h1>Mọi đầu sách, một bàn làm việc.</h1>
            <p>Tra cứu kho sách, ghi mượn trả tại quầy, theo dõi đặt trước và xử lý phạt trong cùng một hệ thống.</p>
        </div>

        <div class="slip" aria-hidden="true">
            <div class="slip-head">
                <span>Phiếu hẹn trả</span>
                <span>TL-042</span>
            </div>
            <p class="slip-title">Cơ sở dữ liệu</p>
            <p class="slip-author">Nhà xuất bản Giáo dục</p>
            <dl class="slip-rows">
                <dt>Mã phân loại</dt>
                <dd>005.1</dd>
                <dt>Bản sao</dt>
                <dd>CP-018</dd>
                <dt>Hạn trả</dt>
                <dd>27.12.2026</dd>
            </dl>
            <span class="slip-stamp">Đang mượn</span>
            <p class="slip-note">Phiếu minh hoạ giao diện, không phải dữ liệu thật.</p>
        </div>
    </section>

    <section class="auth-form" aria-labelledby="login-title">
        <div class="auth-form-inner">
            <h2 id="login-title">Đăng nhập</h2>
            <p class="muted">Dùng tài khoản độc giả, thủ thư hoặc quản trị viên.</p>
            <c:if test="${not empty error}">
                <p class="error" role="alert" tabindex="-1"><c:out value="${error}"/></p>
            </c:if>
            <c:url var="loginUrl" value="/login"/>
            <form method="post" action="${loginUrl}">
                <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
                <div class="form-field">
                    <label for="username">Tên đăng nhập</label>
                    <input id="username" name="username" type="text" autocomplete="username"
                           value="<c:out value='${username}'/>" required autofocus>
                </div>
                <div class="form-field">
                    <label for="password">Mật khẩu</label>
                    <input id="password" name="password" type="password" autocomplete="current-password" required>
                </div>
                <button type="submit">Đăng nhập</button>
            </form>
            <p class="auth-guest"><a href="<c:out value='${catalogHome}'/>">Tài khoản khách</a> — vào tra cứu không cần đăng nhập</p>
            <p class="auth-foot">Tài khoản demo: <strong>reader1</strong>, <strong>librarian1</strong>, <strong>admin</strong>. Mật khẩu: <strong>123456</strong>.</p>
        </div>
    </section>
</main>
<c:url var="appJs" value="/assets/js/app.js">
    <c:param name="v" value="20261228-1"/>
</c:url>
<script src="<c:out value='${appJs}'/>" defer></script>
</body>
</html>
