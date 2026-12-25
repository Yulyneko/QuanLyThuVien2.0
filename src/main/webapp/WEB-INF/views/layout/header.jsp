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
    <c:url var="themeCss" value="/assets/css/theme.css">
        <c:param name="v" value="20261225"/>
    </c:url>
    <link rel="stylesheet" href="<c:out value='${themeCss}'/>">
    <c:url var="favicon" value="/assets/img/favicon.png"/>
    <link rel="icon" type="image/png" href="<c:out value='${favicon}'/>">
</head>
<body>
<a class="skip-link" href="#main-content">Bỏ qua điều hướng</a>
<header class="topbar">
    <c:url var="catalogHome" value="/catalog"/>
    <c:url var="logoUrl" value="/assets/img/logo.png"/>
    <a class="brand" href="<c:out value='${catalogHome}'/>">
        <img class="brand-logo" src="<c:out value='${logoUrl}'/>" alt="" width="33" height="36">
        <span>Quản lý thư viện</span>
    </a>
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
