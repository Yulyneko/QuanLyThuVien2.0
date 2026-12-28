<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Ngân sách năm"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="saveAction" value="/admin/budgets"/>
<c:url var="listUrl" value="/admin/budgets"/>

<header class="page-head">
    <div>
        <h1><c:choose><c:when test="${not empty editId}">Sửa hạn mức ngân sách</c:when>
            <c:otherwise>Thêm ngân sách năm</c:otherwise></c:choose></h1>
        <p>Mỗi năm một hạn mức mua sắm; số đã chi được tính từ các đơn đã nhận hàng.</p>
    </div>
</header>

<c:if test="${not empty errorMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
</c:if>

<form class="form-page form-page--grid" method="post" action="<c:out value='${saveAction}'/>">
    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
    <c:if test="${not empty editId}">
        <input type="hidden" name="id" value="<c:out value='${editId}'/>">
    </c:if>

    <div class="form-field">
        <label for="fiscalYear">Năm ngân sách *</label>
        <c:choose>
            <c:when test="${not empty editId}">
                <input id="fiscalYear" type="number" value="<c:out value='${fiscalYear}'/>" readonly>
            </c:when>
            <c:otherwise>
                <input id="fiscalYear" name="fiscalYear" type="number" min="2000" max="2100"
                       step="1" required value="<c:out value='${fiscalYear}'/>">
                <span class="muted">Mỗi năm chỉ có một ngân sách.</span>
            </c:otherwise>
        </c:choose>
    </div>
    <div class="form-field">
        <label for="totalAmount">Tổng ngân sách (đ) *</label>
        <input id="totalAmount" name="totalAmount" type="number" min="0.01" step="any" required
               value="<c:out value='${totalAmount}'/>">
        <c:if test="${not empty editId}">
            <span class="muted">Không được nhỏ hơn số tiền đã chi và các đơn đã duyệt
                chưa nhận của năm này.</span>
        </c:if>
    </div>
    <p>
        <button type="submit"><c:choose><c:when test="${not empty editId}">Cập nhật</c:when>
            <c:otherwise>Thêm ngân sách</c:otherwise></c:choose></button>
        <a href="<c:out value='${listUrl}'/>">Huỷ</a>
    </p>
</form>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
