<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Dashboard"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="catalogUrl" value="/catalog"/>
<span class="eyebrow">Tổng quan</span>
<h1>Dashboard</h1>
<p class="muted">Tình hình kho tài liệu trong thư viện.</p>

<div class="cards">
    <div class="card">
        <span class="num"><c:out value="${stats.documentCount}"/></span>
        <span class="label">Đầu sách</span>
    </div>
    <div class="card">
        <span class="num"><c:out value="${stats.copyCount}"/></span>
        <span class="label">Bản sao</span>
    </div>
    <div class="card">
        <span class="num"><c:out value="${stats.categoryCount}"/></span>
        <span class="label">Thể loại</span>
    </div>
</div>

<p><a class="btn btn-secondary" href="<c:out value='${catalogUrl}'/>">Tra cứu tài liệu</a></p>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
