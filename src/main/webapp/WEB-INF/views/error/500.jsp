<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="color-scheme" content="light">
    <title>Lỗi hệ thống - Quản lý thư viện</title>
    <c:url var="themeCss" value="/assets/css/theme.css">
        <c:param name="v" value="20261228-1"/>
    </c:url>
    <link rel="stylesheet" href="<c:out value='${themeCss}'/>">
    <c:url var="favicon" value="/assets/img/favicon.png"/>
    <link rel="icon" type="image/png" href="<c:out value='${favicon}'/>">
</head>
<body class="error-page">
<main class="denied">
    <p class="code">500</p>
    <h1>Đã xảy ra lỗi</h1>
    <p>Hệ thống gặp sự cố khi xử lý yêu cầu. Vui lòng thử lại, nếu vẫn lỗi hãy báo thủ thư.</p>
    <c:url var="homeUrl" value="/catalog"/>
    <a class="btn" href="<c:out value='${homeUrl}'/>">Về mục tra cứu tài liệu</a>
</main>
</body>
</html>
