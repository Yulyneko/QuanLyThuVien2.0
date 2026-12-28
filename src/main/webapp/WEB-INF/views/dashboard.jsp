<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Tổng quan"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="catalogUrl" value="/catalog"/>
<c:url var="loansUrl" value="/librarian/loans"/>
<c:url var="checkoutUrl" value="/librarian/loans/checkout"/>
<c:url var="inspectUrl" value="/librarian/loans/inspect"/>
<c:url var="finesUrl" value="/librarian/fines"/>
<c:url var="reservationsUrl" value="/librarian/reservations"/>
<c:url var="documentsUrl" value="/librarian/documents"/>
<c:url var="reportsUrl" value="/librarian/reports"/>

<header class="page-head">
    <div>
        <h1>Tổng quan</h1>
        <p>
            <c:choose>
                <c:when test="${empty workQueue}">Tình hình kho tài liệu của thư viện.</c:when>
                <c:otherwise>Tình hình kho tài liệu và những việc cần xử lý hôm nay.</c:otherwise>
            </c:choose>
        </p>
    </div>
</header>

<div class="${empty workQueue ? 'overview overview--single' : 'overview'}">
    <c:if test="${sessionScope.sessionUser.role == 'LIBRARIAN' || sessionScope.sessionUser.role == 'ADMIN'}">
        <section class="workbench" aria-labelledby="workbench-title">
            <div class="panel-head">
                <h2 id="workbench-title">Việc cần làm hôm nay</h2>
                <p>Xử lý lần lượt các mục còn tồn trước khi hết ca.</p>
            </div>
            <ul class="queue">
                <c:set var="done" value="${workQueue.activeLoans == 0}"/>
                <li>
                    <a class="queue-item${done ? ' is-done' : ''}" href="<c:out value='${loansUrl}'/>">
                        <span class="queue-count"><c:out value="${workQueue.activeLoans}"/></span>
                        <span class="queue-copy">
                            <span class="queue-title">Phiếu đang mượn</span>
                            <span class="queue-hint">Theo dõi sách đang ra khỏi kho và hạn trả.</span>
                        </span>
                        <span class="queue-action${done ? ' is-done' : ''}">${done ? 'Đã xong' : 'Xem phiếu mượn'}</span>
                    </a>
                </li>
                <c:set var="done" value="${workQueue.pendingInspection == 0}"/>
                <li>
                    <a class="queue-item${done ? ' is-done' : ''}" href="<c:out value='${inspectUrl}'/>">
                        <span class="queue-count"><c:out value="${workQueue.pendingInspection}"/></span>
                        <span class="queue-copy">
                            <span class="queue-title">Chờ hậu kiểm</span>
                            <span class="queue-hint">Bản sao trả về cần kiểm tra tình trạng trước khi xếp kệ.</span>
                        </span>
                        <span class="queue-action${done ? ' is-done' : ''}">${done ? 'Đã xong' : 'Xem danh sách chờ'}</span>
                    </a>
                </li>
                <c:set var="done" value="${workQueue.unpaidFines == 0}"/>
                <li>
                    <a class="queue-item${done ? ' is-done' : ''}" href="<c:out value='${finesUrl}'/>">
                        <span class="queue-count"><c:out value="${workQueue.unpaidFines}"/></span>
                        <span class="queue-copy">
                            <span class="queue-title">Phạt chưa thu</span>
                            <span class="queue-hint">Khoản phạt còn mở, cần theo dõi và thu tại quầy.</span>
                        </span>
                        <span class="queue-action${done ? ' is-done' : ''}">${done ? 'Đã xong' : 'Mở quản lý phạt'}</span>
                    </a>
                </li>
                <c:set var="done" value="${workQueue.pendingReservations == 0}"/>
                <li>
                    <a class="queue-item${done ? ' is-done' : ''}" href="<c:out value='${reservationsUrl}'/>">
                        <span class="queue-count"><c:out value="${workQueue.pendingReservations}"/></span>
                        <span class="queue-copy">
                            <span class="queue-title">Đặt trước đang chờ</span>
                            <span class="queue-hint">Yêu cầu giữ sách đang chờ xác nhận hoặc gán bản sao.</span>
                        </span>
                        <span class="queue-action${done ? ' is-done' : ''}">${done ? 'Đã xong' : 'Xem đặt trước'}</span>
                    </a>
                </li>
            </ul>
        </section>
    </c:if>

    <section class="shelf-panel" aria-labelledby="shelf-title">
        <h2 class="shelf-label" id="shelf-title">Kho tài liệu</h2>
        <dl class="shelf-stats">
            <div>
                <dt>Đầu sách</dt>
                <dd><c:out value="${stats.documentCount}"/></dd>
            </div>
            <div>
                <dt>Bản sao</dt>
                <dd><c:out value="${stats.copyCount}"/></dd>
            </div>
            <div>
                <dt>Thể loại</dt>
                <dd><c:out value="${stats.categoryCount}"/></dd>
            </div>
        </dl>
        <a class="btn btn-accent" href="<c:out value='${catalogUrl}'/>">Mở tra cứu tài liệu</a>
        <p class="shelf-note">Tìm theo tên, ISBN hoặc mã phân loại; lọc nhanh theo thể loại.</p>
    </section>
</div>

<c:if test="${sessionScope.sessionUser.role == 'LIBRARIAN' || sessionScope.sessionUser.role == 'ADMIN'}">
    <section class="quick-links" aria-label="Lối tắt nghiệp vụ">
        <a class="quick-link" href="<c:out value='${checkoutUrl}'/>">
            <span class="quick-link-title">Quầy giao nhận</span>
            <span class="quick-link-hint">Cho mượn, nhận trả và kiểm tra sách tại quầy.</span>
        </a>
        <a class="quick-link" href="<c:out value='${documentsUrl}'/>">
            <span class="quick-link-title">Thêm tài liệu</span>
            <span class="quick-link-hint">Bổ sung đầu sách và gắn bản sao vào ô kệ.</span>
        </a>
        <a class="quick-link" href="<c:out value='${reportsUrl}'/>">
            <span class="quick-link-title">Báo cáo</span>
            <span class="quick-link-hint">Xem tài liệu mượn nhiều, quá hạn và tồn kho.</span>
        </a>
        <a class="quick-link" href="<c:out value='${finesUrl}'/>">
            <span class="quick-link-title">Phạt</span>
            <span class="quick-link-hint">Theo dõi và thu các khoản phạt còn mở.</span>
        </a>
    </section>
</c:if>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
