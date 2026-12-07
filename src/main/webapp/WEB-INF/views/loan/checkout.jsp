<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Cho mượn sách bằng QR"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<h1>Cho mượn sách bằng QR</h1>
<p class="muted">Nhập mã độc giả, mã bản sao và mã QR 8 ký tự do độc giả cung cấp.
    Mã QR chỉ dùng một lần và hết hạn sau 120 giây.</p>

<c:if test="${not empty flashMessage}">
    <p class="badge"><c:out value="${flashMessage}"/></p>
</c:if>
<c:if test="${not empty errorMessage}">
    <p class="badge out"><c:out value="${errorMessage}"/></p>
</c:if>

<c:url var="checkoutAction" value="/librarian/loans/checkout"/>
<c:url var="listUrl" value="/librarian/loans"/>
<form method="post" action="<c:out value='${checkoutAction}'/>" class="filters">
    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
    <label for="readerId">Mã độc giả</label>
    <input id="readerId" type="text" name="readerId" required
           value="<c:out value='${readerId}'/>">
    <label for="copyId">Mã bản sao</label>
    <input id="copyId" type="text" name="copyId" required
           value="<c:out value='${copyId}'/>">
    <label for="token">Mã QR</label>
    <input id="token" type="text" name="token" required maxlength="8"
           autocomplete="off" value="">
    <button type="submit">Xác nhận mượn</button>
</form>

<p><a href="<c:out value='${listUrl}'/>">Xem danh sách phiếu mượn</a></p>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
