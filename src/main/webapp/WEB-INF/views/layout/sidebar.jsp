<%@ page pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="self" value="${requestScope['javax.servlet.forward.request_uri']}"/>
<c:if test="${empty self}"><c:set var="self" value="${pageContext.request.requestURI}"/></c:if>
<c:url var="catalogUrl" value="/catalog"/>
<c:url var="adminDashboard" value="/admin/dashboard"/>
<c:url var="librarianDashboard" value="/librarian/dashboard"/>
<c:url var="documentsUrl" value="/librarian/documents"/>
<c:url var="readersUrl" value="/librarian/readers"/>
<c:url var="loansUrl" value="/librarian/loans"/>
<c:url var="reservationsUrl" value="/librarian/reservations"/>
<c:url var="finesUrl" value="/librarian/fines"/>
<c:url var="purchasesUrl" value="/librarian/purchases"/>
<c:url var="suppliersUrl" value="/librarian/suppliers"/>
<c:url var="reportsUrl" value="/librarian/reports"/>
<c:url var="adminPurchasesUrl" value="/admin/purchases"/>
<c:url var="budgetsUrl" value="/admin/budgets"/>
<c:url var="readerDashboard" value="/reader/dashboard"/>
<c:url var="profileUrl" value="/reader/profile"/>
<c:url var="myLoansUrl" value="/reader/loans"/>
<c:url var="myReservationsUrl" value="/reader/reservations"/>
<c:url var="myFinesUrl" value="/reader/fines"/>
<c:url var="notificationsUrl" value="/notifications"/>
<c:url var="loginUrl" value="/login"/>
<nav class="sidebar" aria-label="Điều hướng chính">
    <p class="nav-group">Tra cứu</p>
    <a href="<c:out value='${catalogUrl}'/>"<c:if test="${self eq catalogUrl}"> class="is-active" aria-current="page"</c:if>>
        <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/></svg>
        <span>Tra cứu tài liệu</span>
    </a>

    <c:if test="${currentUser.role == 'ADMIN'}">
        <p class="nav-group">Quản trị</p>
        <a href="<c:out value='${adminDashboard}'/>"<c:if test="${self eq adminDashboard}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/></svg>
            <span>Tổng quan</span>
        </a>
    </c:if>

    <c:if test="${currentUser.role == 'LIBRARIAN'}">
        <p class="nav-group">Nghiệp vụ</p>
        <a href="<c:out value='${librarianDashboard}'/>"<c:if test="${self eq librarianDashboard}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/></svg>
            <span>Tổng quan</span>
        </a>
    </c:if>

    <c:if test="${currentUser.role == 'ADMIN' or currentUser.role == 'LIBRARIAN'}">
        <a href="<c:out value='${documentsUrl}'/>"<c:if test="${self eq documentsUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M6 3h9l4 4v14H6z"/><path d="M15 3v4h4"/><path d="M9 12h6"/><path d="M9 16h6"/></svg>
            <span>Quản lý tài liệu</span>
        </a>
        <a href="<c:out value='${readersUrl}'/>"<c:if test="${self eq readersUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><circle cx="9" cy="8" r="3.2"/><path d="M3.5 20a5.5 5.5 0 0 1 11 0"/><path d="M17 5.2a3 3 0 0 1 0 5.6"/><path d="M18.5 20a5.5 5.5 0 0 0-2.2-4.4"/></svg>
            <span>Quản lý độc giả</span>
        </a>
        <a href="<c:out value='${loansUrl}'/>"<c:if test="${self eq loansUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M12 6.5C10.5 5.2 8.6 4.6 6 4.6H4v14h2c2.6 0 4.5.6 6 1.9 1.5-1.3 3.4-1.9 6-1.9h2v-14h-2c-2.6 0-4.5.6-6 1.9z"/><path d="M12 6.5v13.9"/></svg>
            <span>Mượn / trả sách</span>
        </a>
        <a href="<c:out value='${reservationsUrl}'/>"<c:if test="${self eq reservationsUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M7 4h10a1 1 0 0 1 1 1v15l-6-4-6 4V5a1 1 0 0 1 1-1z"/></svg>
            <span>Đặt trước</span>
        </a>
        <a href="<c:out value='${finesUrl}'/>"<c:if test="${self eq finesUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><circle cx="12" cy="12" r="8.5"/><path d="M14.5 9.2a2.6 2.6 0 0 0-2.3-1.2c-1.5 0-2.4.8-2.4 1.9 0 2.6 5 1.3 5 3.9 0 1.2-1 2-2.6 2a2.8 2.8 0 0 1-2.5-1.3"/><path d="M12 6.6v10.8"/></svg>
            <span>Quản lý phạt</span>
        </a>
        <a href="<c:out value='${purchasesUrl}'/>"<c:if test="${self eq purchasesUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M3 4h2l2.2 10.2a1.5 1.5 0 0 0 1.5 1.2h8.4a1.5 1.5 0 0 0 1.5-1.2L20 7H6"/><circle cx="9.5" cy="19" r="1.4"/><circle cx="17.5" cy="19" r="1.4"/></svg>
            <span>Mua sắm</span>
        </a>
        <a href="<c:out value='${suppliersUrl}'/>"<c:if test="${self eq suppliersUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M3 7h11v10H3z"/><path d="M14 10h4l3 3v4h-7z"/><circle cx="7" cy="18" r="1.6"/><circle cx="17" cy="18" r="1.6"/></svg>
            <span>Nhà cung cấp</span>
        </a>
        <a href="<c:out value='${reportsUrl}'/>"<c:if test="${self eq reportsUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M4 20h16"/><rect x="6" y="12" width="3" height="6" rx=".5"/><rect x="11" y="8" width="3" height="10" rx=".5"/><rect x="16" y="4" width="3" height="14" rx=".5"/></svg>
            <span>Báo cáo</span>
        </a>
    </c:if>

    <c:if test="${currentUser.role == 'ADMIN'}">
        <a href="<c:out value='${adminPurchasesUrl}'/>"<c:if test="${self eq adminPurchasesUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M9 4h9a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1V8"/><path d="M4 4h5v4H4z"/><path d="M8.5 14.5l2 2 4-4.5"/></svg>
            <span>Duyệt đơn mua</span>
        </a>
        <a href="<c:out value='${budgetsUrl}'/>"<c:if test="${self eq budgetsUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><rect x="3" y="6" width="18" height="13" rx="2"/><path d="M3 10h18"/><circle cx="17" cy="14.5" r="1.2"/></svg>
            <span>Quản lý ngân sách</span>
        </a>
    </c:if>

    <c:if test="${currentUser.role == 'READER'}">
        <p class="nav-group">Cá nhân</p>
        <a href="<c:out value='${readerDashboard}'/>"<c:if test="${self eq readerDashboard}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/></svg>
            <span>Tổng quan</span>
        </a>
        <a href="<c:out value='${profileUrl}'/>"<c:if test="${self eq profileUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><circle cx="12" cy="8" r="3.4"/><path d="M5 20a7 7 0 0 1 14 0"/></svg>
            <span>Hồ sơ của tôi</span>
        </a>
        <a href="<c:out value='${myLoansUrl}'/>"<c:if test="${self eq myLoansUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><circle cx="12" cy="12" r="8.5"/><path d="M12 7.5V12l3 1.8"/></svg>
            <span>Phiếu mượn của tôi</span>
        </a>
        <a href="<c:out value='${myReservationsUrl}'/>"<c:if test="${self eq myReservationsUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M7 4h10a1 1 0 0 1 1 1v15l-6-4-6 4V5a1 1 0 0 1 1-1z"/></svg>
            <span>Đặt trước của tôi</span>
        </a>
        <a href="<c:out value='${myFinesUrl}'/>"<c:if test="${self eq myFinesUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><circle cx="12" cy="12" r="8.5"/><path d="M14.5 9.2a2.6 2.6 0 0 0-2.3-1.2c-1.5 0-2.4.8-2.4 1.9 0 2.6 5 1.3 5 3.9 0 1.2-1 2-2.6 2a2.8 2.8 0 0 1-2.5-1.3"/><path d="M12 6.6v10.8"/></svg>
            <span>Phạt của tôi</span>
        </a>
    </c:if>

    <c:if test="${not empty currentUser}">
        <p class="nav-group">Thông báo</p>
        <a href="<c:out value='${notificationsUrl}'/>"<c:if test="${self eq notificationsUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M6 9a6 6 0 0 1 12 0c0 4 1.5 5.5 2 6H4c.5-.5 2-2 2-6z"/><path d="M10 19a2 2 0 0 0 4 0"/></svg>
            <span>Thông báo của tôi</span>
            <c:if test="${notificationUnreadCount > 0}">
                <span class="nav-badge" title="Số thông báo chưa đọc"><c:out value="${notificationUnreadCount}"/></span>
            </c:if>
        </a>
    </c:if>

    <c:if test="${empty currentUser}">
        <p class="nav-group">Tài khoản</p>
        <a href="<c:out value='${loginUrl}'/>"<c:if test="${self eq loginUrl}"> class="is-active" aria-current="page"</c:if>>
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M14 4h4a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-4"/><path d="M10 8l4 4-4 4"/><path d="M14 12H4"/></svg>
            <span>Đăng nhập</span>
        </a>
    </c:if>
</nav>
