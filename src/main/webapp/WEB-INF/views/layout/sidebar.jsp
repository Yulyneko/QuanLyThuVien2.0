<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<nav class="sidebar" aria-label="Điều hướng chính">
    <c:url var="catalogUrl" value="/catalog"/>
    <a href="<c:out value='${catalogUrl}'/>">Tra cứu tài liệu</a>
    <c:if test="${currentUser.role == 'ADMIN'}">
        <c:url var="adminDashboard" value="/admin/dashboard"/>
        <a href="<c:out value='${adminDashboard}'/>">Dashboard</a>
        <c:url var="librarianDashboard" value="/librarian/dashboard"/>
        <a href="<c:out value='${librarianDashboard}'/>">Nghiệp vụ thư viện</a>
    </c:if>
    <c:if test="${currentUser.role == 'LIBRARIAN'}">
        <c:url var="librarianDashboard" value="/librarian/dashboard"/>
        <a href="<c:out value='${librarianDashboard}'/>">Dashboard</a>
    </c:if>
    <c:if test="${currentUser.role == 'ADMIN' or currentUser.role == 'LIBRARIAN'}">
        <c:url var="readersUrl" value="/librarian/readers"/>
        <a href="<c:out value='${readersUrl}'/>">Quản lý độc giả</a>
        <c:url var="loansUrl" value="/librarian/loans"/>
        <a href="<c:out value='${loansUrl}'/>">Mượn / trả sách</a>
        <c:url var="reservationsUrl" value="/librarian/reservations"/>
        <a href="<c:out value='${reservationsUrl}'/>">Đặt trước</a>
        <c:url var="finesUrl" value="/librarian/fines"/>
        <a href="<c:out value='${finesUrl}'/>">Quản lý phạt</a>
        <c:url var="purchasesUrl" value="/librarian/purchases"/>
        <a href="<c:out value='${purchasesUrl}'/>">Mua sắm</a>
        <c:url var="reportsUrl" value="/librarian/reports"/>
        <a href="<c:out value='${reportsUrl}'/>">Báo cáo</a>
    </c:if>
    <c:if test="${currentUser.role == 'ADMIN'}">
        <c:url var="adminPurchasesUrl" value="/admin/purchases"/>
        <a href="<c:out value='${adminPurchasesUrl}'/>">Duyệt đơn mua</a>
    </c:if>
    <c:if test="${currentUser.role == 'READER'}">
        <c:url var="readerDashboard" value="/reader/dashboard"/>
        <a href="<c:out value='${readerDashboard}'/>">Dashboard</a>
        <c:url var="profileUrl" value="/reader/profile"/>
        <a href="<c:out value='${profileUrl}'/>">Hồ sơ của tôi</a>
        <c:url var="myLoansUrl" value="/reader/loans"/>
        <a href="<c:out value='${myLoansUrl}'/>">Phiếu mượn của tôi</a>
        <c:url var="myReservationsUrl" value="/reader/reservations"/>
        <a href="<c:out value='${myReservationsUrl}'/>">Đặt trước của tôi</a>
        <c:url var="myFinesUrl" value="/reader/fines"/>
        <a href="<c:out value='${myFinesUrl}'/>">Phạt của tôi</a>
    </c:if>
    <c:if test="${empty currentUser}">
        <c:url var="loginUrl" value="/login"/>
        <a href="<c:out value='${loginUrl}'/>">Đăng nhập</a>
    </c:if>
</nav>
