<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="${readerView ? 'Phiếu mượn của tôi' : 'Quản lý mượn trả'}"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<c:choose>
    <c:when test="${readerView}">
        <h1>Phiếu mượn của tôi</h1>
        <p class="muted">Các phiếu đang mượn hoặc đang chờ kiểm tra. Gửi yêu cầu trả khi
            mang sách đến quầy.</p>
        <c:url var="myFinesUrl" value="/reader/fines"/>
        <p><a href="<c:out value='${myFinesUrl}'/>">Xem phạt của tôi</a></p>

        <c:if test="${not empty flashMessage}">
            <p class="badge"><c:out value="${flashMessage}"/></p>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <p class="badge out"><c:out value="${errorMessage}"/></p>
        </c:if>

        <c:choose>
            <c:when test="${empty loans}">
                <p class="empty">Bạn không có phiếu mượn nào đang mở.</p>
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
                        <th scope="col">Thao tác</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="loan" items="${loans}">
                        <c:url var="returnAction" value="/reader/loans/return"/>
                        <c:url var="renewAction" value="/reader/loans"/>
                        <c:url var="detailUrl" value="/reader/loans/detail">
                            <c:param name="loanId" value="${loan.loanId}"/>
                        </c:url>
                        <tr>
                            <td><a href="<c:out value='${detailUrl}'/>"><c:out value="${loan.loanId}"/></a></td>
                            <td><c:out value="${loan.documentTitle}"/></td>
                            <td><c:out value="${loan.barcode}"/></td>
                            <td><c:out value="${loan.borrowDate}"/></td>
                            <td><c:out value="${loan.dueDate}"/></td>
                            <td><c:out value="${loan.statusLabel}"/></td>
                            <td>
                                <c:choose>
                                    <c:when test="${loan.status == 'BORROWED' or loan.status == 'OVERDUE'}">
                                        <form method="post" action="<c:out value='${returnAction}'/>"
                                              class="inline-form">
                                            <input type="hidden" name="csrfToken"
                                                   value="<c:out value='${sessionScope.csrfToken}'/>">
                                            <input type="hidden" name="loanId"
                                                   value="<c:out value='${loan.loanId}'/>">
                                            <button type="submit">Gửi yêu cầu trả</button>
                                        </form>
                                    </c:when>
                                    <c:otherwise>
                                        <span class="muted">Đang chờ thủ thư kiểm tra</span>
                                    </c:otherwise>
                                </c:choose>
                                <c:if test="${loan.status == 'BORROWED'}">
                                    <form method="post" action="<c:out value='${renewAction}'/>"
                                          class="inline-form">
                                        <input type="hidden" name="csrfToken"
                                               value="<c:out value='${sessionScope.csrfToken}'/>">
                                        <input type="hidden" name="loanId"
                                               value="<c:out value='${loan.loanId}'/>">
                                        <input type="hidden" name="action" value="renew">
                                        <button type="submit">Gia hạn</button>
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
        <h1>Quản lý mượn trả</h1>
        <p class="muted">Tra cứu phiếu mượn theo trạng thái, gửi yêu cầu trả và kiểm tra
            sách sau khi nhận lại.</p>

        <c:if test="${not empty flashMessage}">
            <p class="badge"><c:out value="${flashMessage}"/></p>
        </c:if>
        <c:if test="${not empty errorMessage}">
            <p class="badge out"><c:out value="${errorMessage}"/></p>
        </c:if>

        <c:url var="listAction" value="/librarian/loans"/>
        <c:url var="checkoutUrl" value="/librarian/loans/checkout"/>
        <c:url var="inspectQueueUrl" value="/librarian/loans/inspect"/>
        <c:url var="finesUrl" value="/librarian/fines"/>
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
            <a href="<c:out value='${checkoutUrl}'/>">Quầy giao nhận sách</a>
            <a href="<c:out value='${inspectQueueUrl}'/>">Hàng chờ kiểm tra</a>
            <a href="<c:out value='${finesUrl}'/>">Quản lý phạt</a>
        </form>

        <c:choose>
            <c:when test="${empty loans.items}">
                <p class="empty">Không có phiếu mượn phù hợp.</p>
            </c:when>
            <c:otherwise>
                <table>
                    <thead>
                    <tr>
                        <th scope="col">Phiếu</th>
                        <th scope="col">Độc giả</th>
                        <th scope="col">Bản sao</th>
                        <th scope="col">Tài liệu</th>
                        <th scope="col">Mượn</th>
                        <th scope="col">Hạn</th>
                        <th scope="col">Trạng thái</th>
                        <th scope="col">Thao tác</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="loan" items="${loans.items}">
                        <c:url var="returnAction" value="/librarian/loans/return"/>
                        <c:url var="inspectAction" value="/librarian/loans/inspect"/>
                        <c:url var="renewAction" value="/librarian/loans"/>
                        <c:url var="detailUrl" value="/librarian/loans/detail">
                            <c:param name="loanId" value="${loan.loanId}"/>
                        </c:url>
                        <tr>
                            <td><a href="<c:out value='${detailUrl}'/>"><c:out value="${loan.loanId}"/></a></td>
                            <td>
                                <c:out value="${loan.readerName}"/>
                                <span class="muted">(<c:out value="${loan.cardNumber}"/>)</span>
                            </td>
                            <td><c:out value="${loan.barcode}"/></td>
                            <td><c:out value="${loan.documentTitle}"/></td>
                            <td><c:out value="${loan.borrowDate}"/></td>
                            <td><c:out value="${loan.dueDate}"/></td>
                            <td><c:out value="${loan.statusLabel}"/></td>
                            <td>
                                <c:if test="${loan.status == 'BORROWED' or loan.status == 'OVERDUE'}">
                                    <form method="post" action="<c:out value='${returnAction}'/>"
                                          class="inline-form">
                                        <input type="hidden" name="csrfToken"
                                               value="<c:out value='${sessionScope.csrfToken}'/>">
                                        <input type="hidden" name="loanId"
                                               value="<c:out value='${loan.loanId}'/>">
                                        <button type="submit">Gửi trả</button>
                                    </form>
                                </c:if>
                                <c:if test="${loan.pendingInspection}">
                                    <form method="post" action="<c:out value='${inspectAction}'/>"
                                          class="inline-form">
                                        <input type="hidden" name="csrfToken"
                                               value="<c:out value='${sessionScope.csrfToken}'/>">
                                        <input type="hidden" name="loanId"
                                               value="<c:out value='${loan.loanId}'/>">
                                        <label class="muted"
                                               for="<c:out value='damage-${loan.loanId}'/>">Mức độ</label>
                                        <select id="<c:out value='damage-${loan.loanId}'/>"
                                                name="damageLevel">
                                            <option value="NONE">Không hỏng</option>
                                            <option value="LIGHT">Hỏng nhẹ (20%)</option>
                                            <option value="HEAVY">Hỏng nặng (50%)</option>
                                            <option value="UNUSABLE">Không dùng được</option>
                                            <option value="LOST">Mất sách (đền 110%)</option>
                                        </select>
                                        <button type="submit">Kiểm tra</button>
                                    </form>
                                </c:if>
                                <c:if test="${loan.status == 'BORROWED'}">
                                    <form method="post" action="<c:out value='${renewAction}'/>"
                                          class="inline-form">
                                        <input type="hidden" name="csrfToken"
                                               value="<c:out value='${sessionScope.csrfToken}'/>">
                                        <input type="hidden" name="loanId"
                                               value="<c:out value='${loan.loanId}'/>">
                                        <input type="hidden" name="action" value="renew">
                                        <button type="submit">Gia hạn</button>
                                    </form>
                                </c:if>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
                <p class="muted">Tổng cộng <c:out value="${loans.total}"/> phiếu mượn.</p>

                <c:if test="${totalPages > 1}">
                    <c:set var="fromPage" value="${loans.page - 2 < 1 ? 1 : loans.page - 2}"/>
                    <c:set var="toPage"
                           value="${loans.page + 2 > totalPages ? totalPages : loans.page + 2}"/>
                    <nav class="pager" aria-label="Phân trang phiếu mượn">
                        <c:if test="${loans.page > 1}">
                            <c:url var="prevUrl" value="/librarian/loans">
                                <c:param name="status" value="${selectedStatus}"/>
                                <c:param name="page" value="${loans.page - 1}"/>
                            </c:url>
                            <a href="<c:out value='${prevUrl}'/>">&laquo; Trước</a>
                        </c:if>
                        <c:forEach var="pageNumber" begin="${fromPage}" end="${toPage}">
                            <c:choose>
                                <c:when test="${pageNumber == loans.page}">
                                    <span class="current"><c:out value="${pageNumber}"/></span>
                                </c:when>
                                <c:otherwise>
                                    <c:url var="pageUrl" value="/librarian/loans">
                                        <c:param name="status" value="${selectedStatus}"/>
                                        <c:param name="page" value="${pageNumber}"/>
                                    </c:url>
                                    <a href="<c:out value='${pageUrl}'/>">
                                        <c:out value="${pageNumber}"/>
                                    </a>
                                </c:otherwise>
                            </c:choose>
                        </c:forEach>
                        <c:if test="${loans.page < totalPages}">
                            <c:url var="nextUrl" value="/librarian/loans">
                                <c:param name="status" value="${selectedStatus}"/>
                                <c:param name="page" value="${loans.page + 1}"/>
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
