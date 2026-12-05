<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Dashboard"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="catalogUrl" value="/catalog"/>
<h1>Dashboard</h1>
<p class="muted">Tổng quan kho tài liệu.</p>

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

<p class="muted">Thống kê mượn/trả và tiền phạt sẽ được bổ sung ở giai đoạn sau (Task 13).</p>

<p><a href="<c:out value='${catalogUrl}'/>">Đi tới tra cứu tài liệu &raquo;</a></p>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
