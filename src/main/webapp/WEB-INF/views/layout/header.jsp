<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="currentUser" value="${sessionScope.sessionUser}"/>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title><c:out value="${empty pageTitle ? 'Thư viện' : pageTitle}"/> - Quản lý thư viện</title>
    <style>
        * { box-sizing: border-box; }
        body { margin: 0; font-family: system-ui, sans-serif; background: #f4f6f8; color: #1f2933; }
        a { color: #1a73e8; text-decoration: none; }
        a:hover { text-decoration: underline; }
        .topbar { display: flex; align-items: center; justify-content: space-between;
                  background: #1a73e8; color: #fff; padding: .75rem 1.25rem; }
        .topbar a { color: #fff; }
        .brand { font-weight: 600; font-size: 1.05rem; }
        .topbar .user { display: flex; gap: 1rem; align-items: center; font-size: .9rem; }
        .shell { display: flex; min-height: calc(100vh - 3rem); }
        .sidebar { width: 210px; flex: 0 0 210px; background: #fff; border-right: 1px solid #e1e7ec;
                   padding: 1rem .75rem; }
        .sidebar a { display: block; padding: .5rem .65rem; border-radius: 4px; color: #1f2933; }
        .sidebar a:hover { background: #eef4fe; text-decoration: none; }
        .content { flex: 1; padding: 1.5rem 2rem; max-width: 1100px; }
        h1 { font-size: 1.4rem; margin: 0 0 .35rem; }
        .muted { color: #5f6b76; font-size: .9rem; }
        .filters { display: flex; gap: .5rem; flex-wrap: wrap; margin: 1rem 0; }
        .filters input[type="search"], .filters select { padding: .5rem .6rem; border: 1px solid #c6ced6;
                                                          border-radius: 4px; font-size: .95rem; }
        .filters input[type="search"] { min-width: 260px; }
        button { padding: .5rem .9rem; border: 0; border-radius: 4px; background: #1a73e8; color: #fff;
                 font-size: .95rem; cursor: pointer; }
        table { width: 100%; border-collapse: collapse; background: #fff; border-radius: 6px;
                overflow: hidden; box-shadow: 0 1px 3px rgba(0, 0, 0, .08); }
        th, td { text-align: left; padding: .65rem .75rem; border-bottom: 1px solid #eef1f4;
                 font-size: .93rem; vertical-align: top; }
        th { background: #f7f9fb; font-size: .8rem; text-transform: uppercase; letter-spacing: .03em;
             color: #5f6b76; }
        tr:last-child td { border-bottom: 0; }
        .badge { display: inline-block; padding: .1rem .45rem; border-radius: 999px;
                 background: #e6f4ea; color: #1e7b34; font-size: .8rem; }
        .badge.out { background: #fdecea; color: #b3261e; }
        .pager { display: flex; gap: .35rem; align-items: center; margin-top: 1rem; flex-wrap: wrap; }
        .pager a, .pager .current { padding: .3rem .6rem; border-radius: 4px; border: 1px solid #c6ced6;
                                     background: #fff; font-size: .9rem; }
        .pager .current { background: #1a73e8; border-color: #1a73e8; color: #fff; }
        .cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
                 gap: 1rem; margin-top: 1.25rem; }
        .card { background: #fff; border-radius: 8px; padding: 1.1rem 1.25rem;
                box-shadow: 0 1px 3px rgba(0, 0, 0, .08); }
        .card .num { display: block; font-size: 1.8rem; font-weight: 600; }
        .card .label { color: #5f6b76; font-size: .9rem; }
        .empty { background: #fff; border-radius: 6px; padding: 1.5rem; text-align: center;
                 color: #5f6b76; }
        .detail { background: #fff; border-radius: 8px; padding: 1.5rem; box-shadow: 0 1px 3px rgba(0, 0, 0, .08); }
        .detail dl { display: grid; grid-template-columns: 200px 1fr; gap: .55rem 1rem; margin: 0; }
        .detail dt { color: #5f6b76; font-size: .9rem; }
        .detail dd { margin: 0; }
        .footer { padding: 1rem 1.25rem; color: #5f6b76; font-size: .82rem; text-align: center; }
    </style>
</head>
<body>
<header class="topbar">
    <c:url var="catalogHome" value="/catalog"/>
    <a class="brand" href="<c:out value='${catalogHome}'/>">Quản lý thư viện</a>
    <div class="user">
        <c:choose>
            <c:when test="${not empty currentUser}">
                <span><c:out value="${currentUser.fullName}"/></span>
                <c:url var="logoutUrl" value="/logout"/>
                <a href="<c:out value='${logoutUrl}'/>">Đăng xuất</a>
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
<main class="content">
