<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Phiếu mượn quá hạn"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<header class="page-head">
    <div>
        <h1>Phiếu mượn quá hạn</h1>
        <p>Chỉ gồm phiếu còn đang mượn và đã qua ngày hạn.</p>
    </div>
</header>

<c:url var="csvUrl" value="/librarian/reports/overdue">
    <c:param name="format" value="csv"/>
</c:url>
<p><a href="<c:out value='${csvUrl}'/>">Tải CSV</a></p>

<c:choose>
    <c:when test="${empty result.items}">
        <p class="empty">Không có phiếu quá hạn.</p>
    </c:when>
    <c:otherwise>
        <c:set var="maxDaysLate" value="${1}"/>
        <c:forEach var="row" items="${result.items}">
            <c:if test="${row.daysLate > maxDaysLate}">
                <c:set var="maxDaysLate" value="${row.daysLate}"/>
            </c:if>
        </c:forEach>
        <table>
            <thead>
            <tr>
                <th scope="col">Phiếu mượn</th>
                <th scope="col">Độc giả</th>
                <th scope="col">Tài liệu</th>
                <th scope="col">Barcode</th>
                <th scope="col">Hạn trả</th>
                <th scope="col">Trạng thái</th>
                <th scope="col">Số ngày trễ</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="row" items="${result.items}">
                <tr>
                    <td><c:out value="${row.loanId}"/></td>
                    <td>
                        <c:out value="${row.readerName}"/>
                        <span class="muted">(<c:out value="${row.readerId}"/>)</span>
                    </td>
                    <td><c:out value="${row.title}"/></td>
                    <td><c:out value="${row.barcode}"/></td>
                    <td><c:out value="${row.dueDate}"/></td>
                    <td><c:out value="${row.statusLabel}"/></td>
                    <td>
                        <span class="share-cell">
                            <span class="share-value"><c:out value="${row.daysLate}"/></span>
                            <progress class="share-meter"
                                      value="<c:out value='${row.daysLate}'/>"
                                      max="<c:out value='${maxDaysLate}'/>"
                                      aria-hidden="true"></progress>
                        </span>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <p class="muted">Tổng cộng <c:out value="${result.total}"/> phiếu quá hạn.</p>

        <c:if test="${totalPages > 1}">
            <nav class="pager" aria-label="Phân trang phiếu quá hạn">
                <c:if test="${result.page > 1}">
                    <c:url var="prevUrl" value="/librarian/reports/overdue">
                        <c:param name="page" value="${result.page - 1}"/>
                    </c:url>
                    <a href="<c:out value='${prevUrl}'/>">&laquo; Trước</a>
                </c:if>
                <span class="current"><c:out value="${result.page}"/>/<c:out value="${totalPages}"/></span>
                <c:if test="${result.page < totalPages}">
                    <c:url var="nextUrl" value="/librarian/reports/overdue">
                        <c:param name="page" value="${result.page + 1}"/>
                    </c:url>
                    <a href="<c:out value='${nextUrl}'/>">Sau &raquo;</a>
                </c:if>
            </nav>
        </c:if>
    </c:otherwise>
</c:choose>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
