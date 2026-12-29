<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="${readerView ? 'Đặt trước của tôi' : 'Quản lý đặt trước'}"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<c:choose>
    <c:when test="${readerView}">
        <header class="page-head">
            <div>
                <h1>Đặt trước của tôi</h1>
                <p>Khi tài liệu hết bản, bạn có thể xếp hàng đặt trước. Thư viện giữ
                    sách 72 giờ kể từ lúc có bản và gửi thông báo cho bạn.</p>
            </div>
        </header>

        <c:if test="${not empty flashMessage}">
            <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
        </c:if>

        <c:choose>
            <c:when test="${empty reservations}">
                <p class="empty">Bạn chưa có đặt trước nào.</p>
            </c:when>
            <c:otherwise>
                <table>
                    <thead>
                    <tr>
                        <th scope="col">Mã đặt trước</th>
                        <th scope="col">Tài liệu</th>
                        <th scope="col">Ngày đặt</th>
                        <th scope="col">Giữ đến</th>
                        <th scope="col">Trạng thái</th>
                        <th scope="col">Thao tác</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="reservation" items="${reservations}">
                        <c:url var="cancelAction" value="/reader/reservations"/>
                        <tr>
                            <td><c:out value="${reservation.reservationId}"/></td>
                            <td><c:out value="${reservation.documentTitle}"/></td>
                            <td><c:out value="${reservation.reservationDateText}"/></td>
                            <td>
                                <c:choose>
                                    <c:when test="${empty reservation.holdExpiresAt}">
                                        <span class="muted">Chưa có bản</span>
                                    </c:when>
                                    <c:otherwise>
                                        <c:out value="${reservation.holdExpiresAtText}"/>
                                    </c:otherwise>
                                </c:choose>
                            </td>
                            <td><c:out value="${reservation.statusLabel}"/></td>
                            <td>
                                <c:if test="${reservation.cancellable}">
                                    <form method="post" action="<c:out value='${cancelAction}'/>"
                                          class="inline-form">
                                        <input type="hidden" name="csrfToken"
                                               value="<c:out value='${sessionScope.csrfToken}'/>">
                                        <input type="hidden" name="action" value="cancel">
                                        <input type="hidden" name="reservationId"
                                               value="<c:out value='${reservation.reservationId}'/>">
                                        <button type="submit" class="btn-danger"
                                                data-confirm="Huỷ đặt trước này? Bạn đọc sẽ mất chỗ trong hàng chờ đặt trước.">Huỷ đặt trước</button>
                                    </form>
                                </c:if>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </c:otherwise>
        </c:choose>
    </c:when>
    <c:otherwise>
        <header class="page-head">
            <div>
                <h1>Quản lý đặt trước</h1>
                <p>Theo dõi hàng đợi đặt trước, thời hạn giữ sách 72 giờ và huỷ các
                    đặt trước đang chờ khi cần.</p>
            </div>
        </header>

        <c:if test="${not empty flashMessage}">
            <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
        </c:if>

        <c:url var="listAction" value="/librarian/reservations"/>
        <c:url var="expireAction" value="/admin/reservations/expire"/>
        <form class="filters" method="get" action="<c:out value='${listAction}'/>">
            <label for="status">Trạng thái</label>
            <select id="status" name="status">
                <option value="">Tất cả</option>
                <c:forEach var="option" items="${statuses}">
                    <option value="<c:out value='${option.id}'/>"
                        <c:if test="${option.id == selectedStatus}">selected</c:if>>
                        <c:out value="${option.label}"/>
                    </option>
                </c:forEach>
            </select>
            <button type="submit">Lọc</button>
        </form>

        <c:if test="${currentUser.role == 'ADMIN'}">
            <form method="post" action="<c:out value='${expireAction}'/>" class="filters">
                <input type="hidden" name="csrfToken"
                       value="<c:out value='${sessionScope.csrfToken}'/>">
                <button type="submit">Chạy hết hạn giữ chỗ</button>
            </form>
        </c:if>

        <c:choose>
            <c:when test="${empty reservations.items}">
                <p class="empty">Không có đặt trước phù hợp.</p>
            </c:when>
            <c:otherwise>
                <table>
                    <thead>
                    <tr>
                        <th scope="col">Mã</th>
                        <th scope="col">Độc giả</th>
                        <th scope="col">Tài liệu</th>
                        <th scope="col">Ngày đặt</th>
                        <th scope="col">Giữ đến</th>
                        <th scope="col">Trạng thái</th>
                        <th scope="col">Thao tác</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="reservation" items="${reservations.items}">
                        <c:url var="cancelAction" value="/librarian/reservations"/>
                        <tr>
                            <td><c:out value="${reservation.reservationId}"/></td>
                            <td>
                                <c:out value="${reservation.readerName}"/>
                                <span class="muted">(<c:out value="${reservation.cardNumber}"/>)</span>
                            </td>
                            <td><c:out value="${reservation.documentTitle}"/></td>
                            <td><c:out value="${reservation.reservationDateText}"/></td>
                            <td>
                                <c:choose>
                                    <c:when test="${empty reservation.holdExpiresAt}">
                                        <span class="muted">Chưa có bản</span>
                                    </c:when>
                                    <c:otherwise>
                                        <c:out value="${reservation.holdExpiresAtText}"/>
                                    </c:otherwise>
                                </c:choose>
                            </td>
                            <td><c:out value="${reservation.statusLabel}"/></td>
                            <td>
                                <c:if test="${reservation.cancellable}">
                                    <form method="post" action="<c:out value='${cancelAction}'/>"
                                          class="inline-form">
                                        <input type="hidden" name="csrfToken"
                                               value="<c:out value='${sessionScope.csrfToken}'/>">
                                        <input type="hidden" name="action" value="cancel">
                                        <input type="hidden" name="reservationId"
                                               value="<c:out value='${reservation.reservationId}'/>">
                                        <button type="submit" class="btn-danger"
                                                data-confirm="Huỷ đặt trước này? Bạn đọc sẽ mất chỗ trong hàng chờ đặt trước.">Huỷ</button>
                                    </form>
                                </c:if>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
                <p class="muted">Tổng cộng <c:out value="${reservations.total}"/> đặt trước.</p>

                <c:if test="${totalPages > 1}">
                    <c:set var="fromPage" value="${reservations.page - 2 < 1 ? 1 : reservations.page - 2}"/>
                    <c:set var="toPage"
                           value="${reservations.page + 2 > totalPages ? totalPages : reservations.page + 2}"/>
                    <nav class="pager" aria-label="Phân trang đặt trước">
                        <c:if test="${reservations.page > 1}">
                            <c:url var="prevUrl" value="/librarian/reservations">
                                <c:param name="status" value="${selectedStatus}"/>
                                <c:param name="page" value="${reservations.page - 1}"/>
                            </c:url>
                            <a href="<c:out value='${prevUrl}'/>">&laquo; Trước</a>
                        </c:if>
                        <c:forEach var="pageNumber" begin="${fromPage}" end="${toPage}">
                            <c:choose>
                                <c:when test="${pageNumber == reservations.page}">
                                    <span class="current"><c:out value="${pageNumber}"/></span>
                                </c:when>
                                <c:otherwise>
                                    <c:url var="pageUrl" value="/librarian/reservations">
                                        <c:param name="status" value="${selectedStatus}"/>
                                        <c:param name="page" value="${pageNumber}"/>
                                    </c:url>
                                    <a href="<c:out value='${pageUrl}'/>">
                                        <c:out value="${pageNumber}"/>
                                    </a>
                                </c:otherwise>
                            </c:choose>
                        </c:forEach>
                        <c:if test="${reservations.page < totalPages}">
                            <c:url var="nextUrl" value="/librarian/reservations">
                                <c:param name="status" value="${selectedStatus}"/>
                                <c:param name="page" value="${reservations.page + 1}"/>
                            </c:url>
                            <a href="<c:out value='${nextUrl}'/>">Sau &raquo;</a>
                        </c:if>
                    </nav>
                </c:if>
            </c:otherwise>
        </c:choose>
    </c:otherwise>
</c:choose>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
