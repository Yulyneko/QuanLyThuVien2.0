<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Báo cáo"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<h1>Báo cáo thư viện</h1>
<p class="muted">Số liệu được tính từ dữ liệu mượn trả hiện tại. Mỗi báo cáo có thể tải về dạng CSV.</p>

<div class="cards">
    <div class="card">
        <span class="num"><c:out value="${overdueCount}"/></span>
        <span class="label">Phiếu quá hạn chưa trả</span>
    </div>
</div>

<ul>
    <li>
        <c:url var="topBooksUrl" value="/librarian/reports/top-books"/>
        <a href="<c:out value='${topBooksUrl}'/>">Tài liệu được mượn nhiều nhất</a>
    </li>
    <li>
        <c:url var="overdueUrl" value="/librarian/reports/overdue"/>
        <a href="<c:out value='${overdueUrl}'/>">Phiếu mượn quá hạn</a>
    </li>
    <li>
        <c:url var="readersUrl" value="/librarian/reports/active-readers"/>
        <a href="<c:out value='${readersUrl}'/>">Độc giả tích cực</a>
    </li>
    <li>
        <c:url var="inventoryUrl" value="/librarian/reports/inventory"/>
        <a href="<c:out value='${inventoryUrl}'/>">Tồn kho bản sao</a>
    </li>
</ul>

<h2>Tài liệu mượn nhiều</h2>
<c:choose>
    <c:when test="${empty topBooks}">
        <p class="empty">Chưa có dữ liệu mượn.</p>
    </c:when>
    <c:otherwise>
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
                    <td><c:out value="${row.docType}"/></td>
                    <td><c:out value="${row.loanCount}"/></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>

<h2>Độc giả tích cực</h2>
<c:choose>
    <c:when test="${empty activeReaders}">
        <p class="empty">Chưa có dữ liệu độc giả.</p>
    </c:when>
    <c:otherwise>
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
                    <td><c:out value="${row.loanCount}"/></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
