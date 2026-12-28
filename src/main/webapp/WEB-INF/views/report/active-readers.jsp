<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Độc giả tích cực"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<header class="page-head">
    <div>
        <h1>Độc giả tích cực</h1>
        <p>Xếp theo tổng số phiếu mượn.</p>
    </div>
</header>

<c:url var="csvUrl" value="/librarian/reports/active-readers">
    <c:param name="format" value="csv"/>
</c:url>
<p><a href="<c:out value='${csvUrl}'/>">Tải CSV</a></p>

<c:choose>
    <c:when test="${empty readers}">
        <p class="empty">Chưa có dữ liệu mượn.</p>
    </c:when>
    <c:otherwise>
        <c:set var="maxLoans" value="${1}"/>
        <c:forEach var="row" items="${readers}">
            <c:if test="${row.loanCount > maxLoans}">
                <c:set var="maxLoans" value="${row.loanCount}"/>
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
            <c:forEach var="row" items="${readers}">
                <tr>
                    <td><c:out value="${row.readerId}"/></td>
                    <td><c:out value="${row.fullName}"/></td>
                    <td><c:out value="${empty row.cardNumber ? '-' : row.cardNumber}"/></td>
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
    </c:otherwise>
</c:choose>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
