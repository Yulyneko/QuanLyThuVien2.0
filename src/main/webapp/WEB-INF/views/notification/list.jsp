<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Thông báo của tôi"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<header class="page-head">
    <div>
        <h1>Thông báo của tôi</h1>
        <p>Các thông báo gửi riêng cho tài khoản của bạn, mới nhất ở trên cùng.</p>
    </div>
</header>

<c:url var="readAllAction" value="/notifications"/>
<form method="post" action="<c:out value='${readAllAction}'/>" class="filters">
    <input type="hidden" name="csrfToken"
           value="<c:out value='${sessionScope.csrfToken}'/>">
    <button type="submit">Đánh dấu tất cả đã đọc</button>
</form>

<c:choose>
    <c:when test="${empty notifications}">
        <p class="empty">Bạn chưa có thông báo nào.</p>
    </c:when>
    <c:otherwise>
        <table class="notification-table">
            <thead>
            <tr>
                <th scope="col">Thời gian</th>
                <th scope="col">Tiêu đề</th>
                <th scope="col">Nội dung</th>
                <th scope="col">Trạng thái</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="item" items="${notifications}">
                <tr class="${item.read ? '' : 'unread'}">
                    <td><c:out value="${item.createdAt}"/></td>
                    <td><c:out value="${item.title}"/></td>
                    <td><c:out value="${item.message}"/></td>
                    <td>
                        <c:choose>
                            <c:when test="${item.read}">
                                <span class="badge">Đã đọc</span>
                            </c:when>
                            <c:otherwise>
                                <span class="badge warn">Chưa đọc</span>
                            </c:otherwise>
                        </c:choose>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
