<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Hàng chờ kiểm tra"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<header class="page-head">
    <div>
        <h1>Hàng chờ kiểm tra</h1>
        <p>Các phiếu đã gửi trả. Chọn mức độ hư hỏng rồi xác nhận: bản sao nguyên vẹn
            về kệ, bản sao hỏng bị ghi nhận và phạt theo mức đã chọn. Phạt trễ hạn được tính
            tự động theo hạn trả.</p>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>
<c:if test="${not empty errorMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
</c:if>

<c:url var="inspectAction" value="/librarian/loans/inspect"/>
<c:url var="listUrl" value="/librarian/loans"/>
<p><a href="<c:out value='${listUrl}'/>">Về danh sách phiếu</a></p>

<c:choose>
    <c:when test="${empty loans.items}">
        <p class="empty">Không có phiếu nào chờ kiểm tra.</p>
    </c:when>
    <c:otherwise>
        <table>
            <thead>
            <tr>
                <th scope="col">Phiếu</th>
                <th scope="col">Độc giả</th>
                <th scope="col">Bản sao</th>
                <th scope="col">Tài liệu</th>
                <th scope="col">Hạn trả</th>
                <th scope="col">Thao tác</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="loan" items="${loans.items}">
                <tr>
                    <td><c:out value="${loan.loanId}"/></td>
                    <td>
                        <c:out value="${loan.readerName}"/>
                        <span class="muted">(<c:out value="${loan.cardNumber}"/>)</span>
                    </td>
                    <td><c:out value="${loan.barcode}"/></td>
                    <td><c:out value="${loan.documentTitle}"/></td>
                    <td><c:out value="${loan.dueDate}"/></td>
                    <td>
                        <form method="post" action="<c:out value='${inspectAction}'/>"
                              class="inline-form">
                            <input type="hidden" name="csrfToken"
                                   value="<c:out value='${sessionScope.csrfToken}'/>">
                            <input type="hidden" name="loanId"
                                   value="<c:out value='${loan.loanId}'/>">
                            <label class="muted"
                                   for="<c:out value='damage-${loan.loanId}'/>">Mức độ hỏng</label>
                            <select id="<c:out value='damage-${loan.loanId}'/>" name="damageLevel">
                                <option value="NONE">Không hỏng</option>
                                <option value="LIGHT">Hỏng nhẹ (20%)</option>
                                <option value="HEAVY">Hỏng nặng (50%)</option>
                                <option value="UNUSABLE">Không dùng được (100%)</option>
                        <option value="LOST">Mất sách (đền 200%)</option>
                            </select>
                            <button type="submit">Xác nhận</button>
                        </form>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <p class="muted">Tổng cộng <c:out value="${loans.total}"/> phiếu chờ kiểm tra.</p>

        <c:if test="${totalPages > 1}">
            <c:set var="fromPage" value="${loans.page - 2 < 1 ? 1 : loans.page - 2}"/>
            <c:set var="toPage" value="${loans.page + 2 > totalPages ? totalPages : loans.page + 2}"/>
            <nav class="pager" aria-label="Phân trang hàng chờ kiểm tra">
                <c:if test="${loans.page > 1}">
                    <c:url var="prevUrl" value="/librarian/loans/inspect">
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
                            <c:url var="pageUrl" value="/librarian/loans/inspect">
                                <c:param name="page" value="${pageNumber}"/>
                            </c:url>
                            <a href="<c:out value='${pageUrl}'/>"><c:out value="${pageNumber}"/></a>
                        </c:otherwise>
                    </c:choose>
                </c:forEach>
                <c:if test="${loans.page < totalPages}">
                    <c:url var="nextUrl" value="/librarian/loans/inspect">
                        <c:param name="page" value="${loans.page + 1}"/>
                    </c:url>
                    <a href="<c:out value='${nextUrl}'/>">Sau &raquo;</a>
                </c:if>
            </nav>
        </c:if>
    </c:otherwise>
</c:choose>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
