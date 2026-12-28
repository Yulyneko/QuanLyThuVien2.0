<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Quản lý nhà cung cấp"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="newUrl" value="/librarian/suppliers/form"/>
<c:url var="listUrl" value="/librarian/suppliers"/>
<c:url var="deleteAction" value="/librarian/suppliers/delete"/>

<header class="page-head">
    <div>
        <h1>Quản lý nhà cung cấp</h1>
        <p>Danh sách nhà cung cấp dùng khi lập đơn mua. Không thể xoá nhà cung cấp
            đang có đơn mua.</p>
    </div>
    <a class="btn" href="<c:out value='${newUrl}'/>">Thêm nhà cung cấp</a>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>
<c:if test="${not empty errorMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
</c:if>

<c:choose>
    <c:when test="${empty suppliers}">
        <p class="empty">Chưa có nhà cung cấp nào.</p>
    </c:when>
    <c:otherwise>
        <table>
            <thead>
            <tr>
                <th scope="col">Mã</th>
                <th scope="col">Tên nhà cung cấp</th>
                <th scope="col">Liên hệ</th>
                <th scope="col">Địa chỉ</th>
                <th scope="col">Email</th>
                <th scope="col">Thao tác</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="supplier" items="${suppliers}">
                <tr>
                    <td><c:out value="${supplier.id}"/></td>
                    <td><c:out value="${supplier.name}"/></td>
                    <td><c:out value="${empty supplier.contact ? '-' : supplier.contact}"/></td>
                    <td><c:out value="${empty supplier.address ? '-' : supplier.address}"/></td>
                    <td><c:out value="${empty supplier.email ? '-' : supplier.email}"/></td>
                    <td>
                        <c:url var="editUrl" value="/librarian/suppliers/form">
                            <c:param name="id" value="${supplier.id}"/>
                        </c:url>
                        <a href="<c:out value='${editUrl}'/>">Sửa</a>
                        <form method="post" action="<c:out value='${deleteAction}'/>"
                              class="inline-form">
                            <input type="hidden" name="csrfToken"
                                   value="<c:out value='${sessionScope.csrfToken}'/>">
                            <input type="hidden" name="id" value="<c:out value='${supplier.id}'/>">
                            <button type="submit" class="btn-danger"
                                    data-confirm="Xoá nhà cung cấp này? Thao tác không thể hoàn tác.">Xoá</button>
                        </form>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
