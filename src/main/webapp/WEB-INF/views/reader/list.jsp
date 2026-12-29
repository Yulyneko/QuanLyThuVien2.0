<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Quản lý độc giả"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<header class="page-head">
    <div>
        <h1>Quản lý độc giả</h1>
        <p>Tìm kiếm theo họ tên, mã thẻ hoặc tên đăng nhập; thêm, sửa và khoá thẻ.</p>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>
<c:if test="${not empty errorMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
</c:if>

<c:url var="searchAction" value="/librarian/readers"/>
<c:url var="newUrl" value="/librarian/readers/form"/>

<form class="filters" method="get" action="<c:out value='${searchAction}'/>" role="search">
    <input type="search" name="q" placeholder="Họ tên, mã thẻ hoặc tên đăng nhập..."
           value="<c:out value='${query}'/>" aria-label="Từ khoá tìm kiếm">
    <button type="submit">Tìm kiếm</button>
    <a href="<c:out value='${newUrl}'/>">Thêm độc giả</a>
</form>

<c:choose>
    <c:when test="${empty readers.items}">
        <p class="empty">Không tìm thấy độc giả phù hợp.</p>
    </c:when>
    <c:otherwise>
        <table>
            <thead>
            <tr>
                <th scope="col">Mã thẻ</th>
                <th scope="col">Họ tên</th>
                <th scope="col">Tên đăng nhập</th>
                <th scope="col">Loại</th>
                <th scope="col">Hạn mức</th>
                <th scope="col">Thẻ</th>
                <th scope="col">Thao tác</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="reader" items="${readers.items}">
                <c:url var="editUrl" value="/librarian/readers/form">
                    <c:param name="edit" value="${reader.personId}"/>
                </c:url>
                <c:url var="profileUrl" value="/librarian/readers/profile">
                    <c:param name="id" value="${reader.personId}"/>
                </c:url>
                <c:url var="lockAction" value="/librarian/readers/lock"/>
                <tr>
                    <td><c:out value="${reader.cardNumber}"/></td>
                    <td><c:out value="${reader.fullName}"/></td>
                    <td><c:out value="${reader.username}"/></td>
                    <td><c:out value="${reader.readerTypeLabel}"/></td>
                    <td><c:out value="${reader.maxBooksAllowed}"/></td>
                    <td>
                        <c:choose>
                            <c:when test="${reader.active}">
                                <span class="badge">Hoạt động</span>
                            </c:when>
                            <c:otherwise>
                                <span class="badge out">Đã khoá</span>
                            </c:otherwise>
                        </c:choose>
                    </td>
                    <td>
                        <div class="row-actions">
                            <a class="btn btn-secondary" href="<c:out value='${profileUrl}'/>">Hồ sơ</a>
                            <a class="btn btn-secondary" href="<c:out value='${editUrl}'/>">Sửa</a>
                            <form method="post" action="<c:out value='${lockAction}'/>"
                                  class="inline-form">
                                <input type="hidden" name="csrfToken"
                                       value="<c:out value='${sessionScope.csrfToken}'/>">
                                <input type="hidden" name="id" value="<c:out value='${reader.personId}'/>">
                                <c:choose>
                                    <c:when test="${reader.active}">
                                        <input type="hidden" name="locked" value="true">
                                        <button type="submit" class="btn-danger"
                                                data-confirm="Khoá thẻ độc giả này? Độc giả sẽ không thể mượn sách mới.">Khoá thẻ</button>
                                    </c:when>
                                    <c:otherwise>
                                        <input type="hidden" name="locked" value="false">
                                        <button type="submit">Mở khoá</button>
                                    </c:otherwise>
                                </c:choose>
                            </form>
                        </div>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <p class="muted">Tổng cộng <c:out value="${readers.total}"/> độc giả.</p>

        <c:if test="${totalPages > 1}">
            <c:set var="fromPage" value="${readers.page - 2 < 1 ? 1 : readers.page - 2}"/>
            <c:set var="toPage" value="${readers.page + 2 > totalPages ? totalPages : readers.page + 2}"/>
            <nav class="pager" aria-label="Phân trang">
                <c:if test="${readers.page > 1}">
                    <c:url var="prevUrl" value="/librarian/readers">
                        <c:param name="q" value="${query}"/>
                        <c:param name="page" value="${readers.page - 1}"/>
                    </c:url>
                    <a href="<c:out value='${prevUrl}'/>">&laquo; Trước</a>
                </c:if>
                <c:forEach var="pageNumber" begin="${fromPage}" end="${toPage}">
                    <c:choose>
                        <c:when test="${pageNumber == readers.page}">
                            <span class="current"><c:out value="${pageNumber}"/></span>
                        </c:when>
                        <c:otherwise>
                            <c:url var="pageUrl" value="/librarian/readers">
                                <c:param name="q" value="${query}"/>
                                <c:param name="page" value="${pageNumber}"/>
                            </c:url>
                            <a href="<c:out value='${pageUrl}'/>"><c:out value="${pageNumber}"/></a>
                        </c:otherwise>
                    </c:choose>
                </c:forEach>
                <c:if test="${readers.page < totalPages}">
                    <c:url var="nextUrl" value="/librarian/readers">
                        <c:param name="q" value="${query}"/>
                        <c:param name="page" value="${readers.page + 1}"/>
                    </c:url>
                    <a href="<c:out value='${nextUrl}'/>">Sau &raquo;</a>
                </c:if>
            </nav>
        </c:if>
    </c:otherwise>
</c:choose>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
