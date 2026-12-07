<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Thông tin độc giả"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<h1><c:choose><c:when test="${not empty form.personId}">Sửa độc giả</c:when>
    <c:otherwise>Thêm độc giả</c:otherwise></c:choose></h1>

<c:if test="${not empty errorMessage}">
    <p class="badge out"><c:out value="${errorMessage}"/></p>
</c:if>

<c:url var="saveAction" value="/librarian/readers"/>
<c:url var="listUrl" value="/librarian/readers"/>

<form method="post" action="<c:out value='${saveAction}'/>">
    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
    <input type="hidden" name="activePresent" value="1">
    <c:if test="${not empty form.personId}">
        <input type="hidden" name="id" value="<c:out value='${form.personId}'/>">
    </c:if>

    <p>
        <label for="username">Tên đăng nhập *<c:if test="${not empty form.personId}">
            (không đổi được)</c:if></label><br>
        <input id="username" name="username" type="text" maxlength="50"
               <c:if test="${empty form.personId}">required</c:if>
               <c:if test="${not empty form.personId}">readonly</c:if>
               value="<c:out value='${form.username}'/>">
    </p>
    <p>
        <label for="password">Mật khẩu <c:choose>
            <c:when test="${empty form.personId}">* (tối thiểu 8 ký tự)</c:when>
            <c:otherwise>(để trống nếu không đổi)</c:otherwise>
        </c:choose></label><br>
        <input id="password" name="password" type="password" maxlength="128"
               autocomplete="new-password"
               <c:if test="${empty form.personId}">required minlength="8"</c:if>>
    </p>
    <p>
        <label for="fullName">Họ tên *</label><br>
        <input id="fullName" name="fullName" type="text" size="70" maxlength="100" required
               value="<c:out value='${form.fullName}'/>">
    </p>
    <p>
        <label for="cardNumber">Mã thẻ *</label><br>
        <input id="cardNumber" name="cardNumber" type="text" maxlength="20" required
               value="<c:out value='${form.cardNumber}'/>">
    </p>
    <p>
        <label for="readerType">Loại độc giả *</label><br>
        <select id="readerType" name="readerType" required>
            <option value="STUDENT" <c:if test="${form.readerType == 'STUDENT'}">selected</c:if>>Sinh viên</option>
            <option value="LECTURER" <c:if test="${form.readerType == 'LECTURER'}">selected</c:if>>Giảng viên</option>
            <option value="STAFF" <c:if test="${form.readerType == 'STAFF'}">selected</c:if>>Cán bộ</option>
        </select>
    </p>
    <p>
        <label for="membershipDate">Ngày cấp thẻ *</label><br>
        <input id="membershipDate" name="membershipDate" type="date" required
               value="<c:out value='${form.membershipDate}'/>">
    </p>
    <p>
        <label for="email">Email</label><br>
        <input id="email" name="email" type="email" maxlength="100"
               value="<c:out value='${form.email}'/>">
    </p>
    <p>
        <label for="phone">Số điện thoại</label><br>
        <input id="phone" name="phone" type="text" maxlength="20"
               value="<c:out value='${form.phone}'/>">
    </p>
    <p>
        <label for="address">Địa chỉ</label><br>
        <input id="address" name="address" type="text" size="70" maxlength="255"
               value="<c:out value='${form.address}'/>">
    </p>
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
