<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Tồn kho bản sao"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<header class="page-head">
    <div>
        <h1>Tồn kho bản sao</h1>
        <p>Số bản sao vật lý theo từng tài liệu.</p>
    </div>
</header>

<c:url var="csvUrl" value="/librarian/reports/inventory">
    <c:param name="format" value="csv"/>
</c:url>
<p><a href="<c:out value='${csvUrl}'/>">Tải CSV</a></p>

<c:choose>
    <c:when test="${empty inventory}">
        <p class="empty">Chưa có tài liệu.</p>
    </c:when>
    <c:otherwise>
        <table>
            <thead>
            <tr>
                <th scope="col">Mã tài liệu</th>
                <th scope="col">Tựa đề</th>
                <th scope="col">Loại</th>
                <th scope="col">Tổng bản sao</th>
                <th scope="col">Sẵn có</th>
                <th scope="col">Đang mượn</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="row" items="${inventory}">
                <tr>
                    <td><c:out value="${row.documentId}"/></td>
                    <td><c:out value="${row.title}"/></td>
                    <td><c:out value="${row.docTypeLabel}"/></td>
                    <td><c:out value="${row.totalCopies}"/></td>
                    <td>
                        <span class="share-cell">
                            <span class="share-value"><c:out value="${row.availableCopies}"/></span>
                            <progress class="share-meter"
                                      value="<c:out value='${row.availableCopies}'/>"
                                      max="<c:out value='${row.totalCopies > 0 ? row.totalCopies : 1}'/>"
                                      aria-hidden="true"></progress>
                        </span>
                    </td>
                    <td><c:out value="${row.onLoanCopies}"/></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
