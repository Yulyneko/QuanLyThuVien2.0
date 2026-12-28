<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="${readerView ? 'Phạt của tôi' : 'Quản lý phạt'}"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<c:choose>
    <c:when test="${readerView}">
        <header class="page-head">
            <div>
                <h1>Phạt của tôi</h1>
                <p>Các khoản phạt trễ hạn hoặc hư hỏng trên phiếu mượn của bạn.
                    Liên hệ thủ thư để thanh toán.</p>
            </div>
        </header>

        <c:if test="${not empty flashMessage}">
            <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
        </c:if>

        <div class="stat-strip">
            <div class="stat">
                <span class="stat-num"><c:out value="${totals.unpaidCount}"/></span>
                <span class="stat-label">Khoản chưa thanh toán</span>
            </div>
            <div class="stat">
                <span class="stat-num"><c:out value="${totals.unpaidAmountLabel}"/> đ</span>
                <span class="stat-label">Tổng tiền còn nợ</span>
            </div>
            <div class="stat">
                <span class="stat-num"><c:out value="${totals.count}"/></span>
                <span class="stat-label">Tổng số phiếu phạt</span>
            </div>
        </div>

        <c:choose>
            <c:when test="${empty fines}">
                <p class="empty">Bạn không có khoản phạt nào.</p>
            </c:when>
            <c:otherwise>
                <table>
                    <thead>
                    <tr>
                        <th scope="col">Phiếu phạt</th>
                        <th scope="col">Phiếu mượn</th>
                        <th scope="col">Loại</th>
                        <th scope="col">Số ngày trễ</th>
                        <th scope="col">Mức hỏng</th>
                        <th scope="col">Số tiền</th>
                        <th scope="col">Trạng thái</th>
                        <th scope="col">Ghi chú</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="fine" items="${fines}">
                        <c:url var="fineDetailUrl" value="/reader/fines/detail">
                            <c:param name="fineId" value="${fine.fineId}"/>
                        </c:url>
                        <c:url var="loanDetailUrl" value="/reader/loans/detail">
                            <c:param name="loanId" value="${fine.loanId}"/>
                        </c:url>
                        <tr>
                            <td>
                                <a href="<c:out value='${fineDetailUrl}'/>">
                                    <c:out value="${fine.fineId}"/>
                                </a>
                            </td>
                            <td>
                                <a href="<c:out value='${loanDetailUrl}'/>">
                                    <c:out value="${fine.loanId}"/>
                                </a>
                            </td>
                            <td><c:out value="${fine.typeLabel}"/></td>
                            <td><c:out value="${fine.daysLate}"/></td>
                            <td><c:out value="${empty fine.damageLabel ? '-' : fine.damageLabel}"/></td>
                            <td><c:out value="${fine.amountLabel}"/> đ</td>
                            <td><c:out value="${fine.statusLabel}"/></td>
                            <td>
                                <c:choose>
                                    <c:when test="${not empty fine.waivedReason}">
                                        <c:out value="${fine.waivedReason}"/>
                                    </c:when>
                                    <c:when test="${not empty fine.paymentDate}">
                                        Thu ngày <c:out value="${fine.paymentDate}"/>
                                    </c:when>
                                    <c:otherwise>-</c:otherwise>
                                </c:choose>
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
                <h1>Quản lý phạt</h1>
                <p>Theo dõi phạt trễ hạn và hư hỏng, thu tiền tại quầy. Quản trị viên
                    có thể miễn phạt kèm lý do.</p>
            </div>
        </header>

        <c:if test="${not empty flashMessage}">
            <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
        </c:if>

        <c:url var="listAction" value="/librarian/fines"/>
        <c:url var="loansUrl" value="/librarian/loans"/>
        <div class="toolbar-row">
            <form class="filters filters--compact" method="get" action="<c:out value='${listAction}'/>">
                <label for="paid">Trạng thái</label>
                <select id="paid" name="paid">
                    <option value="" <c:if test="${empty selectedPaid}">selected</c:if>>Tất cả</option>
                    <option value="unpaid" <c:if test="${selectedPaid == 'unpaid'}">selected</c:if>>
                        Chưa thu
                    </option>
                    <option value="paid" <c:if test="${selectedPaid == 'paid'}">selected</c:if>>
                        Đã thu
                    </option>
                </select>
                <label for="type">Loại phạt</label>
                <select id="type" name="type">
                    <option value="">Tất cả</option>
                    <c:forEach var="option" items="${types}">
                        <option value="<c:out value='${option.id}'/>"
                            <c:if test="${option.id == selectedType}">selected</c:if>>
                            <c:out value="${option.label}"/>
                        </option>
                    </c:forEach>
                </select>
                <button type="submit">Lọc</button>
                <a href="<c:out value='${loansUrl}'/>">Mượn / trả sách</a>
            </form>
            <p class="toolbar-meta">Tổng: <strong><c:out value="${fines.total}"/></strong> phiếu phạt</p>
        </div>

        <c:choose>
            <c:when test="${empty fines.items}">
                <p class="empty">Không có phiếu phạt phù hợp.</p>
            </c:when>
            <c:otherwise>
                <table>
                    <thead>
                    <tr>
                        <th scope="col">Phiếu phạt</th>
                        <th scope="col">Phiếu mượn</th>
                        <th scope="col">Độc giả</th>
                        <th scope="col">Loại</th>
                        <th scope="col">Số ngày trễ</th>
                        <th scope="col">Số tiền</th>
                        <th scope="col">Trạng thái</th>
                        <th scope="col">Thao tác</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="fine" items="${fines.items}">
                        <c:url var="payAction" value="/librarian/fines"/>
                        <c:url var="waiveAction" value="/admin/fines/waive"/>
                        <c:url var="fineDetailUrl" value="/librarian/fines/detail">
                            <c:param name="fineId" value="${fine.fineId}"/>
                        </c:url>
                        <c:url var="loanDetailUrl" value="/librarian/loans/detail">
                            <c:param name="loanId" value="${fine.loanId}"/>
                        </c:url>
                        <tr>
                            <td>
                                <a href="<c:out value='${fineDetailUrl}'/>">
                                    <c:out value="${fine.fineId}"/>
                                </a>
                            </td>
                            <td>
                                <a href="<c:out value='${loanDetailUrl}'/>">
                                    <c:out value="${fine.loanId}"/>
                                </a>
                            </td>
                            <td>
                                <c:out value="${fine.readerName}"/>
                                <span class="muted">(<c:out value="${fine.cardNumber}"/>)</span>
                            </td>
                            <td>
                                <c:out value="${fine.typeLabel}"/>
                                <c:if test="${not empty fine.damageLabel}">
                                    <span class="muted">
                                        (<c:out value="${fine.damageLabel}"/>)
                                    </span>
                                </c:if>
                            </td>
                            <td><c:out value="${fine.daysLate}"/></td>
                            <td><c:out value="${fine.amountLabel}"/> đ</td>
                            <td><c:out value="${fine.statusLabel}"/></td>
                            <td>
                                <div class="row-actions">
                                <c:if test="${fine.unpaid}">
                                    <form method="post" action="<c:out value='${payAction}'/>">
                                        <input type="hidden" name="csrfToken"
                                               value="<c:out value='${sessionScope.csrfToken}'/>">
                                        <input type="hidden" name="fineId"
                                               value="<c:out value='${fine.fineId}'/>">
                                        <button type="submit">Thu tiền</button>
                                    </form>
                                </c:if>
                                <c:if test="${adminView and fine.unpaid}">
                                    <form method="post" action="<c:out value='${waiveAction}'/>">
                                        <input type="hidden" name="csrfToken"
                                               value="<c:out value='${sessionScope.csrfToken}'/>">
                                        <input type="hidden" name="fineId"
                                               value="<c:out value='${fine.fineId}'/>">
                                        <label class="muted"
                                               for="<c:out value='reason-${fine.fineId}'/>">Lý do</label>
                                        <input id="<c:out value='reason-${fine.fineId}'/>"
                                               type="text" name="reason"
                                               required maxlength="255">
                                        <button type="submit">Miễn phạt</button>
                                    </form>
                                </c:if>
                                <c:if test="${not fine.unpaid}">
                                    <span class="muted"><c:out value="${fine.statusLabel}"/></span>
                                </c:if>
                                </div>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>

                <c:if test="${totalPages > 1}">
                    <c:set var="fromPage" value="${fines.page - 2 < 1 ? 1 : fines.page - 2}"/>
                    <c:set var="toPage"
                           value="${fines.page + 2 > totalPages ? totalPages : fines.page + 2}"/>
                    <nav class="pager" aria-label="Phân trang phiếu phạt">
                        <c:if test="${fines.page > 1}">
                            <c:url var="prevUrl" value="/librarian/fines">
                                <c:param name="paid" value="${selectedPaid}"/>
                                <c:param name="type" value="${selectedType}"/>
                                <c:param name="page" value="${fines.page - 1}"/>
                            </c:url>
                            <a href="<c:out value='${prevUrl}'/>">&laquo; Trước</a>
                        </c:if>
                        <c:forEach var="pageNumber" begin="${fromPage}" end="${toPage}">
                            <c:choose>
                                <c:when test="${pageNumber == fines.page}">
                                    <span class="current"><c:out value="${pageNumber}"/></span>
                                </c:when>
                                <c:otherwise>
                                    <c:url var="pageUrl" value="/librarian/fines">
                                        <c:param name="paid" value="${selectedPaid}"/>
                                        <c:param name="type" value="${selectedType}"/>
                                        <c:param name="page" value="${pageNumber}"/>
                                    </c:url>
                                    <a href="<c:out value='${pageUrl}'/>">
                                        <c:out value="${pageNumber}"/>
                                    </a>
                                </c:otherwise>
                            </c:choose>
                        </c:forEach>
                        <c:if test="${fines.page < totalPages}">
                            <c:url var="nextUrl" value="/librarian/fines">
                                <c:param name="paid" value="${selectedPaid}"/>
                                <c:param name="type" value="${selectedType}"/>
                                <c:param name="page" value="${fines.page + 1}"/>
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
