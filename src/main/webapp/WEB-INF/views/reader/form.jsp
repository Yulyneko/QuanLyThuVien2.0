<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Thông tin độc giả"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<header class="page-head">
    <div>
        <h1><c:choose><c:when test="${not empty form.personId}">Sửa độc giả</c:when>
            <c:otherwise>Thêm độc giả</c:otherwise></c:choose></h1>
        <p>Thông tin tài khoản, loại thẻ và hạn mức mượn của độc giả.</p>
    </div>
</header>

<c:if test="${not empty errorMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
</c:if>

<c:url var="saveAction" value="/librarian/readers"/>
<c:url var="listUrl" value="/librarian/readers"/>

<form class="form-page form-page--grid" method="post" action="<c:out value='${saveAction}'/>">
    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
    <input type="hidden" name="activePresent" value="1">
    <c:if test="${not empty form.personId}">
        <input type="hidden" name="id" value="<c:out value='${form.personId}'/>">
    </c:if>

    <div class="form-field">
        <label for="username">Tên đăng nhập *<c:if test="${not empty form.personId}">
            (không đổi được)</c:if></label>
        <input id="username" name="username" type="text" maxlength="50"
               <c:if test="${empty form.personId}">required</c:if>
               <c:if test="${not empty form.personId}">readonly</c:if>
               value="<c:out value='${form.username}'/>">
    </div>
    <div class="form-field">
        <label for="password">Mật khẩu <c:choose>
            <c:when test="${empty form.personId}">* (tối thiểu 8 ký tự)</c:when>
            <c:otherwise>(để trống nếu không đổi)</c:otherwise>
        </c:choose></label>
        <input id="password" name="password" type="password" maxlength="128"
               autocomplete="new-password"
               <c:if test="${empty form.personId}">required minlength="8"</c:if>>
    </div>
    <div class="form-field">
        <label for="fullName">Họ tên *</label>
        <input id="fullName" name="fullName" type="text" maxlength="100" required
               value="<c:out value='${form.fullName}'/>">
    </div>
    <div class="form-field">
        <label for="cardNumber">Mã thẻ *</label>
        <input id="cardNumber" name="cardNumber" type="text" maxlength="20" required
               value="<c:out value='${form.cardNumber}'/>">
    </div>
    <div class="form-field">
        <label for="readerType">Loại độc giả *</label>
        <select id="readerType" name="readerType" required>
            <option value="STUDENT" <c:if test="${form.readerType == 'STUDENT'}">selected</c:if>>Sinh viên</option>
            <option value="LECTURER" <c:if test="${form.readerType == 'LECTURER'}">selected</c:if>>Giảng viên</option>
            <option value="STAFF" <c:if test="${form.readerType == 'STAFF'}">selected</c:if>>Cán bộ</option>
        </select>
    </div>
    <div class="form-field">
        <label for="membershipDate">Ngày cấp thẻ *</label>
        <input id="membershipDate" name="membershipDate" type="date" required
               value="<c:out value='${form.membershipDate}'/>">
    </div>
    <div class="form-field">
        <label for="email">Email</label>
        <input id="email" name="email" type="email" maxlength="100"
               value="<c:out value='${form.email}'/>">
    </div>
    <div class="form-field">
        <label for="phone">Số điện thoại</label>
        <input id="phone" name="phone" type="text" maxlength="20"
               value="<c:out value='${form.phone}'/>">
    </div>
    <div class="form-field">
        <label for="address">Địa chỉ</label>
        <input id="address" name="address" type="text" maxlength="255"
               value="<c:out value='${form.address}'/>">
    </div>
    <p>
        <label>
            <input id="active" name="active" type="checkbox" value="true"
                <c:if test="${form.active}">checked</c:if>>
            Thẻ hoạt động
        </label>
    </p>
    <p>
        <button type="submit"><c:choose><c:when test="${not empty form.personId}">Cập nhật</c:when>
            <c:otherwise>Thêm độc giả</c:otherwise></c:choose></button>
        <a href="<c:out value='${listUrl}'/>">Huỷ</a>
    </p>
</form>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
