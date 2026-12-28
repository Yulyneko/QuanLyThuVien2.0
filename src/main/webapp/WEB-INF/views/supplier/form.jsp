<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Thông tin nhà cung cấp"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="saveAction" value="/librarian/suppliers"/>
<c:url var="listUrl" value="/librarian/suppliers"/>

<header class="page-head">
    <div>
        <h1><c:choose><c:when test="${not empty form.id}">Sửa nhà cung cấp</c:when>
            <c:otherwise>Thêm nhà cung cấp</c:otherwise></c:choose></h1>
        <p>Thông tin liên hệ dùng trên đơn mua; chỉ tên nhà cung cấp là bắt buộc.</p>
    </div>
</header>

<c:if test="${not empty errorMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
</c:if>

<form class="form-page form-page--grid" method="post" action="<c:out value='${saveAction}'/>">
    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
    <c:if test="${not empty form.id}">
        <input type="hidden" name="id" value="<c:out value='${form.id}'/>">
    </c:if>

    <div class="form-field">
        <label for="name">Tên nhà cung cấp *</label>
        <input id="name" name="name" type="text" maxlength="150" required
               value="<c:out value='${form.name}'/>">
    </div>
    <div class="form-field">
        <label for="contact">Người liên hệ / điện thoại</label>
        <input id="contact" name="contact" type="text" maxlength="100"
               value="<c:out value='${form.contact}'/>">
    </div>
    <div class="form-field">
        <label for="address">Địa chỉ</label>
        <input id="address" name="address" type="text" maxlength="255"
               value="<c:out value='${form.address}'/>">
    </div>
    <div class="form-field">
        <label for="email">Email</label>
        <input id="email" name="email" type="email" maxlength="100"
               value="<c:out value='${form.email}'/>">
    </div>
    <p>
        <button type="submit"><c:choose><c:when test="${not empty form.id}">Cập nhật</c:when>
            <c:otherwise>Thêm nhà cung cấp</c:otherwise></c:choose></button>
        <a href="<c:out value='${listUrl}'/>">Huỷ</a>
    </p>
</form>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
