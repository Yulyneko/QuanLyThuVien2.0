<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Báo cáo"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<header class="page-head">
    <div>
        <h1>Báo cáo thư viện</h1>
        <p>Số liệu được tính từ dữ liệu mượn trả hiện tại. Mỗi báo cáo có thể tải về dạng CSV.</p>
    </div>
</header>

<c:url var="topBooksUrl" value="/librarian/reports/top-books"/>
<c:url var="overdueUrl" value="/librarian/reports/overdue"/>
<c:url var="readersUrl" value="/librarian/reports/active-readers"/>
<c:url var="inventoryUrl" value="/librarian/reports/inventory"/>
<div class="report-top">
    <div class="stat-strip">
        <div class="stat">
            <span class="stat-num"><c:out value="${overdueCount}"/></span>
            <span class="stat-label">Phiếu quá hạn chưa trả</span>
        </div>
    </div>
    <div class="report-nav-grid">
        <a class="report-card" href="<c:out value='${topBooksUrl}'/>">
            Tài liệu mượn nhiều
            <span class="report-open">Xem báo cáo</span>
        </a>
        <a class="report-card" href="<c:out value='${overdueUrl}'/>">
            Phiếu mượn quá hạn
            <span class="report-open">Xem báo cáo</span>
        </a>
        <a class="report-card" href="<c:out value='${readersUrl}'/>">
            Độc giả tích cực
            <span class="report-open">Xem báo cáo</span>
        </a>
        <a class="report-card" href="<c:out value='${inventoryUrl}'/>">
            Tồn kho bản sao
            <span class="report-open">Xem báo cáo</span>
        </a>
    </div>
</div>

<div class="report-tables">
    <section aria-labelledby="top-books-title">
        <h2 id="top-books-title">Tài liệu mượn nhiều</h2>
        <c:choose>
            <c:when test="${empty topBooks}">
                <p class="empty">Chưa có dữ liệu mượn.</p>
            </c:when>
            <c:otherwise>
                <c:set var="maxTopLoans" value="${1}"/>
                <c:forEach var="row" items="${topBooks}">
                    <c:if test="${row.loanCount > maxTopLoans}">
                        <c:set var="maxTopLoans" value="${row.loanCount}"/>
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
                    <c:forEach var="row" items="${topBooks}">
                        <tr>
                            <td><c:out value="${row.documentId}"/></td>
                            <td><c:out value="${row.title}"/></td>
                            <td><c:out value="${row.docTypeLabel}"/></td>
                            <td>
                                <span class="share-cell">
                                    <span class="share-value"><c:out value="${row.loanCount}"/></span>
                                    <progress class="share-meter"
                                              value="<c:out value='${row.loanCount}'/>"
                                              max="<c:out value='${maxTopLoans}'/>"
                                              aria-hidden="true"></progress>
                                </span>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </c:otherwise>
        </c:choose>
    </section>

    <section aria-labelledby="active-readers-title">
        <h2 id="active-readers-title">Độc giả tích cực</h2>
        <c:choose>
            <c:when test="${empty activeReaders}">
                <p class="empty">Chưa có dữ liệu độc giả.</p>
            </c:when>
            <c:otherwise>
                <c:set var="maxReaderLoans" value="${1}"/>
                <c:forEach var="row" items="${activeReaders}">
                    <c:if test="${row.loanCount > maxReaderLoans}">
                        <c:set var="maxReaderLoans" value="${row.loanCount}"/>
                    </c:if>
                </c:forEach>
                <table>
                    <thead>
                    <tr>
                        <th scope="col">Mã độc giả</th>
                        <th scope="col">Họ tên</th>
                        <th scope="col">Số thẻ</th>
                        <th scope="col">Lượt mượn</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="row" items="${activeReaders}">
                        <tr>
                            <td><c:out value="${row.readerId}"/></td>
                            <td><c:out value="${row.fullName}"/></td>
                            <td><c:out value="${empty row.cardNumber ? '-' : row.cardNumber}"/></td>
                            <td>
                                <span class="share-cell">
                                    <span class="share-value"><c:out value="${row.loanCount}"/></span>
                                    <progress class="share-meter"
                                              value="<c:out value='${row.loanCount}'/>"
                                              max="<c:out value='${maxReaderLoans}'/>"
                                              aria-hidden="true"></progress>
                                </span>
                            </td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </c:otherwise>
        </c:choose>
    </section>
</div>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
