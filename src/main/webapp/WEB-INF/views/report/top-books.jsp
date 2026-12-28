<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Tài liệu mượn nhiều"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<header class="page-head">
    <div>
        <h1>Tài liệu được mượn nhiều nhất</h1>
        <p>Xếp theo tổng lượt mượn của mọi bản sao.</p>
    </div>
</header>

<c:url var="csvUrl" value="/librarian/reports/top-books">
    <c:param name="format" value="csv"/>
</c:url>
<p><a href="<c:out value='${csvUrl}'/>">Tải CSV</a></p>

<c:choose>
    <c:when test="${empty result.items}">
        <p class="empty">Chưa có dữ liệu mượn.</p>
    </c:when>
    <c:otherwise>
        <c:set var="maxLoans" value="${1}"/>
        <c:forEach var="row" items="${result.items}">
            <c:if test="${row.loanCount > maxLoans}">
                <c:set var="maxLoans" value="${row.loanCount}"/>
            </c:if>
        </c:forEach>
        <table>
            <thead>
            <tr>
                <th scope="col">Mã tài liệu</th>
                <th scope="col">Tựa đề</th>
                <th scope="col">Loại</th>
                <th scope="col">Lượt mượn</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="row" items="${result.items}">
                <tr>
                    <td><c:out value="${row.documentId}"/></td>
                    <td><c:out value="${row.title}"/></td>
                    <td><c:out value="${row.docTypeLabel}"/></td>
                    <td>
                        <span class="share-cell">
                            <span class="share-value"><c:out value="${row.loanCount}"/></span>
                            <progress class="share-meter"
                                      value="<c:out value='${row.loanCount}'/>"
                                      max="<c:out value='${maxLoans}'/>"
                                      aria-hidden="true"></progress>
                        </span>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <p class="muted">Tổng cộng <c:out value="${result.total}"/> tài liệu.</p>

        <c:if test="${totalPages > 1}">
            <nav class="pager" aria-label="Phân trang tài liệu mượn nhiều">
                <c:if test="${result.page > 1}">
                    <c:url var="prevUrl" value="/librarian/reports/top-books">
                        <c:param name="page" value="${result.page - 1}"/>
                    </c:url>
                    <a href="<c:out value='${prevUrl}'/>">&laquo; Trước</a>
                </c:if>
                <span class="current"><c:out value="${result.page}"/>/<c:out value="${totalPages}"/></span>
                <c:if test="${result.page < totalPages}">
                    <c:url var="nextUrl" value="/librarian/reports/top-books">
                        <c:param name="page" value="${result.page + 1}"/>
                    </c:url>
                    <a href="<c:out value='${nextUrl}'/>">Sau &raquo;</a>
                </c:if>
            </nav>
        </c:if>
    </c:otherwise>
</c:choose>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
