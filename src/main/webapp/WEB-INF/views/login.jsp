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
    <c:url var="themeCss" value="/assets/css/theme.css"/>
    <link rel="stylesheet" href="<c:out value='${themeCss}'/>">
    <c:url var="favicon" value="/assets/img/favicon.png"/>
    <link rel="icon" type="image/png" href="<c:out value='${favicon}'/>">
</head>
<body class="auth-page">
<main class="auth">
    <section class="auth-plate">
        <span class="stamp">Phòng đọc số</span>
        <c:url var="logoUrl" value="/assets/img/logo.png"/>
        <img class="auth-logo" src="<c:out value='${logoUrl}'/>" alt="" width="84" height="93">
        <h1>Quản lý thư viện</h1>
        <p>Tra cứu kho sách, mượn trả tại quầy bằng mã độc giả, theo dõi đặt trước và xử lý phạt trong một hệ thống.</p>
        <div class="rule" aria-hidden="true"></div>
    </section>
    <section class="auth-form">
        <h2>Đăng nhập</h2>
        <p class="muted">Dùng tài khoản độc giả, thủ thư hoặc quản trị viên.</p>
        <c:if test="${not empty error}">
            <p class="error" role="alert"><c:out value="${error}"/></p>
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
        <p class="auth-foot">Tài khoản demo: <strong>reader1</strong>, <strong>librarian1</strong>, <strong>admin</strong> — mật khẩu <strong>123456</strong>.</p>
    </section>
</main>
<p class="auth-credit">Ảnh: Phòng đọc chính Thư viện Quốc hội Hoa Kỳ (Carol M. Highsmith, public domain)
    và Sảnh Triết học, Tu viện Strahov (CC BY 3.0).</p>
</body>
</html>
