<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Quầy giao nhận sách"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<header class="page-head">
    <div>
        <h1>Quầy giao nhận sách</h1>
        <p>Nhập mã độc giả 8 ký tự do độc giả cung cấp để xem tài khoản, sách đã
            đặt trước và sách đang mượn. Cho mượn sách có bản sẵn bằng mã bản sao, xác nhận giao
            sách đã tick hoặc nhận trả sách kèm tình trạng.</p>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>
<c:if test="${not empty errorMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
</c:if>

<c:url var="deskAction" value="/librarian/loans/checkout"/>
<form method="post" action="<c:out value='${deskAction}'/>" class="filters">
    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
    <input type="hidden" name="action" value="lookup">
    <label for="code">Mã độc giả</label>
    <input id="code" type="text" name="code" required maxlength="8"
           autocomplete="off" value="<c:out value='${code}'/>">
    <button type="submit">Tra cứu</button>
</form>

<c:if test="${not empty desk}">
    <div class="stat-strip">
        <div class="stat">
            <span class="stat-num"><c:out value="${desk.currentLoans}"/></span>
            <span class="stat-label">Phiếu đang mượn</span>
        </div>
        <div class="stat">
            <span class="stat-num"><c:out value="${desk.remainingQuota}"/></span>
            <span class="stat-label">Còn được mượn</span>
        </div>
        <div class="stat">
            <span class="stat-num"><c:out value="${desk.profile.maxBooksAllowed}"/></span>
            <span class="stat-label">Hạn mức thẻ</span>
        </div>
    </div>

    <div class="detail">
        <dl>
            <dt>Độc giả</dt>
            <dd><c:out value="${desk.profile.fullName}"/></dd>
            <dt>Mã thẻ</dt>
            <dd><c:out value="${desk.profile.cardNumber}"/></dd>
            <dt>Loại độc giả</dt>
            <dd><c:out value="${desk.profile.readerTypeLabel}"/></dd>
            <dt>Trạng thái thẻ</dt>
            <dd>
                <c:choose>
                    <c:when test="${desk.profile.active}">
                        <span class="badge">Hoạt động</span>
                    </c:when>
                    <c:otherwise>
                        <span class="badge out">Đã khoá</span>
                    </c:otherwise>
                </c:choose>
            </dd>
        </dl>
    </div>
    <c:if test="${desk.blocked}">
        <p class="badge out"><c:out value="${desk.blockReason}"/></p>
    </c:if>

    <h2>Cho mượn sách có bản sẵn</h2>
    <form method="post" action="<c:out value='${deskAction}'/>" class="filters">
        <input type="hidden" name="csrfToken"
               value="<c:out value='${sessionScope.csrfToken}'/>">
        <input type="hidden" name="action" value="borrow">
        <label for="copyId">Mã bản sao</label>
        <input id="copyId" type="text" name="copyId" required autocomplete="off"
               placeholder="VD: CP001">
        <button type="submit">Cho mượn</button>
    </form>

    <h2>Sách đã đặt trước</h2>
    <c:choose>
        <c:when test="${empty desk.reservations}">
            <p class="empty">Độc giả không có sách đặt trước nào đang chờ.</p>
        </c:when>
        <c:otherwise>
            <form method="post" action="<c:out value='${deskAction}'/>">
                <input type="hidden" name="csrfToken"
                       value="<c:out value='${sessionScope.csrfToken}'/>">
                <input type="hidden" name="action" value="handover">
                <table>
                    <thead>
                    <tr>
                        <th scope="col">Giao</th>
                        <th scope="col">Tài liệu</th>
                        <th scope="col">Ngày đặt</th>
                        <th scope="col">Hạn giữ</th>
                        <th scope="col">Tình trạng</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="reservation" items="${desk.reservations}">
                        <tr>
                            <td>
                                <input type="checkbox" name="reservationId"
                                       aria-label="Giao <c:out value='${reservation.documentTitle}'/>"
                                       value="<c:out value='${reservation.reservationId}'/>"
                                       <c:if test="${not reservation.ready}">disabled</c:if>>
                            </td>
                            <td><c:out value="${reservation.documentTitle}"/></td>
                            <td><c:out value="${reservation.reservationDateText}"/></td>
                            <td><c:out value="${reservation.holdExpiresAtText}"/></td>
                            <td>
                                <c:choose>
                                    <c:when test="${reservation.ready}">
                                        <span class="badge"><c:out value="${reservation.stateLabel}"/></span>
                                    </c:when>
                                    <c:otherwise>
                                        <span class="badge out"><c:out value="${reservation.stateLabel}"/></span>
                                    </c:otherwise>
                                </c:choose>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
                <c:if test="${desk.hasReadyReservation}">
                    <button type="submit">Xác nhận giao sách</button>
                </c:if>
            </form>
        </c:otherwise>
    </c:choose>

    <h2>Sách đang mượn</h2>
    <c:choose>
        <c:when test="${empty desk.activeLoans}">
            <p class="empty">Độc giả không có sách đang mượn.</p>
        </c:when>
        <c:otherwise>
            <table>
                <thead>
                <tr>
                    <th scope="col">Phiếu</th>
                    <th scope="col">Tài liệu</th>
                    <th scope="col">Bản sao</th>
                    <th scope="col">Ngày mượn</th>
                    <th scope="col">Hạn trả</th>
                    <th scope="col">Trạng thái</th>
                    <th scope="col">Nhận trả</th>
                </tr>
                </thead>
                <tbody>
                <c:forEach var="loan" items="${desk.activeLoans}">
                    <tr>
                        <td><c:out value="${loan.loanId}"/></td>
                        <td><c:out value="${loan.documentTitle}"/></td>
                        <td><c:out value="${loan.barcode}"/></td>
                        <td><c:out value="${loan.borrowDate}"/></td>
                        <td><c:out value="${loan.dueDate}"/></td>
                        <td><c:out value="${loan.statusLabel}"/></td>
                        <td>
                            <form method="post" action="<c:out value='${deskAction}'/>"
                                  class="inline-form">
                                <input type="hidden" name="csrfToken"
                                       value="<c:out value='${sessionScope.csrfToken}'/>">
                                <input type="hidden" name="action" value="return">
                                <input type="hidden" name="loanId"
                                       value="<c:out value='${loan.loanId}'/>">
                                <label class="muted"
                                       for="damage-<c:out value='${loan.loanId}'/>">Tình trạng</label>
                                <select id="damage-<c:out value='${loan.loanId}'/>"
                                        name="damageLevel">
                                    <option value="NONE">Không hỏng</option>
                                    <option value="LIGHT">Hỏng nhẹ (20%)</option>
                                    <option value="HEAVY">Hỏng nặng (50%)</option>
                                    <option value="UNUSABLE">Không dùng được</option>
                                    <option value="LOST">Mất sách (đền 200%)</option>
                                </select>
                                <button type="submit">Xác nhận nhận trả</button>
                            </form>
                        </td>
                    </tr>
                </c:forEach>
                </tbody>
            </table>
        </c:otherwise>
    </c:choose>
</c:if>

<c:url var="listUrl" value="/librarian/loans"/>
<p><a href="<c:out value='${listUrl}'/>">Xem danh sách phiếu mượn</a></p>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
