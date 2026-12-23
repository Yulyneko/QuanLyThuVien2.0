<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Thông báo của tôi"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<h1>Thông báo của tôi</h1>
<p class="muted">Các thông báo gửi riêng cho tài khoản của bạn, mới nhất ở trên cùng.</p>

<c:choose>
    <c:when test="${empty notifications}">
        <p class="empty">Bạn chưa có thông báo nào.</p>
    </c:when>
    <c:otherwise>
        <table>
            <thead>
            <tr>
                <th scope="col">Thời gian</th>
                <th scope="col">Tiêu đề</th>
                <th scope="col">Nội dung</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="item" items="${notifications}">
                <tr>
                    <td><c:out value="${item.createdAt}"/></td>
                    <td><c:out value="${item.title}"/></td>
                    <td><c:out value="${item.message}"/></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
