<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="currentUser" value="${sessionScope.sessionUser}"/>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="color-scheme" content="light">
    <title><c:out value="${empty pageTitle ? 'Thư viện' : pageTitle}"/> - Quản lý thư viện</title>
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link rel="stylesheet"
          href="https://fonts.googleapis.com/css2?family=Cormorant+Garamond:wght@500;600;700&amp;family=Crimson+Pro:ital,wght@0,300;0,400;0,600;1,400&amp;display=swap">
    <c:url var="themeCss" value="/assets/css/theme.css"/>
    <link rel="stylesheet" href="<c:out value='${themeCss}'/>">
</head>
<body>
<a class="skip-link" href="#main-content">Bỏ qua điều hướng</a>
<header class="topbar">
    <c:url var="catalogHome" value="/catalog"/>
    <a class="brand" href="<c:out value='${catalogHome}'/>">Quản lý thư viện</a>
    <div class="user">
        <c:choose>
            <c:when test="${not empty currentUser}">
                <span><c:out value="${currentUser.fullName}"/></span>
                <c:url var="logoutUrl" value="/logout"/>
                <form method="post" action="<c:out value='${logoutUrl}'/>" class="inline-form">
                    <input type="hidden" name="csrfToken"
                           value="<c:out value='${sessionScope.csrfToken}'/>">
                    <button type="submit" class="link-button">Đăng xuất</button>
                </form>
            </c:when>
            <c:otherwise>
                <c:url var="loginUrl" value="/login"/>
                <a href="<c:out value='${loginUrl}'/>">Đăng nhập</a>
            </c:otherwise>
        </c:choose>
    </div>
</header>
<div class="shell">
<%@ include file="sidebar.jsp" %>
<main class="content" id="main-content">
