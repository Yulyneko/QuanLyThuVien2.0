<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Tra cứu tài liệu"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="searchAction" value="/catalog"/>
<section class="page-hero" data-photo="yale">
    <span class="eyebrow">Kho tài liệu</span>
    <h1>Tra cứu tài liệu</h1>
    <p>Tìm theo tên tài liệu, mã phân loại (Dewey/LoC) hoặc ISBN, lọc theo thể loại. Trang công khai, không cần đăng nhập.</p>
</section>

<form class="filters" method="get" action="<c:out value='${searchAction}'/>" role="search">
    <input type="search" name="q" placeholder="Nhập tên tài liệu..."
           value="<c:out value='${query}'/>" aria-label="Từ khoá tìm kiếm">
    <select name="category" aria-label="Thể loại">
        <option value="">Tất cả thể loại</option>
        <c:forEach var="category" items="${categories}">
            <option value="<c:out value='${category.id}'/>"
                <c:if test="${category.id == selectedCategory}">selected</c:if>>
                <c:out value="${category.name}"/>
            </option>
        </c:forEach>
    </select>
    <button type="submit">Tìm kiếm</button>
</form>

<c:choose>
    <c:when test="${empty result.items}">
        <p class="empty">Không tìm thấy tài liệu phù hợp.</p>
    </c:when>
    <c:otherwise>
        <table class="table-books">
            <thead>
            <tr>
                <th scope="col">Tên tài liệu</th>
                <th scope="col">Tác giả</th>
                <th scope="col">Mô tả</th>
                <th scope="col">Thể loại</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="document" items="${result.items}">
                <c:url var="detailUrl" value="/catalog/detail">
                    <c:param name="id" value="${document.id}"/>
                </c:url>
                <tr>
                    <td>
                        <a class="book-link" href="<c:out value='${detailUrl}'/>">
                            <c:url var="coverUrl" value="/assets/img/covers/${document.id}.jpg"/>
                            <img class="book-cover book-cover--md"
                                 src="<c:out value='${coverUrl}'/>" alt=""
                                 width="88" height="132" loading="lazy">
                            <span class="book-title"><c:out value="${document.title}"/></span>
                        </a>
                    </td>
                    <td><c:out value="${empty document.authors ? 'Chưa cập nhật' : document.authors}"/></td>
                    <td class="book-desc"><c:out value="${empty document.description ? 'Chưa cập nhật' : document.description}"/></td>
                    <td><c:out value="${document.categoryName}"/></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <p class="muted">Tổng cộng <c:out value="${result.total}"/> tài liệu.</p>

        <c:if test="${totalPages > 1}">
            <c:set var="fromPage" value="${result.page - 2 < 1 ? 1 : result.page - 2}"/>
            <c:set var="toPage" value="${result.page + 2 > totalPages ? totalPages : result.page + 2}"/>
            <nav class="pager" aria-label="Phân trang">
                <c:if test="${result.page > 1}">
                    <c:url var="prevUrl" value="/catalog">
                        <c:param name="q" value="${query}"/>
                        <c:param name="category" value="${selectedCategory}"/>
                        <c:param name="page" value="${result.page - 1}"/>
                    </c:url>
                    <a href="<c:out value='${prevUrl}'/>">&laquo; Trước</a>
                </c:if>
                <c:forEach var="pageNumber" begin="${fromPage}" end="${toPage}">
                    <c:choose>
                        <c:when test="${pageNumber == result.page}">
                            <span class="current"><c:out value="${pageNumber}"/></span>
                        </c:when>
                        <c:otherwise>
                            <c:url var="pageUrl" value="/catalog">
                                <c:param name="q" value="${query}"/>
                                <c:param name="category" value="${selectedCategory}"/>
                                <c:param name="page" value="${pageNumber}"/>
                            </c:url>
                            <a href="<c:out value='${pageUrl}'/>"><c:out value="${pageNumber}"/></a>
                        </c:otherwise>
                    </c:choose>
                </c:forEach>
                <c:if test="${result.page < totalPages}">
                    <c:url var="nextUrl" value="/catalog">
                        <c:param name="q" value="${query}"/>
                        <c:param name="category" value="${selectedCategory}"/>
                        <c:param name="page" value="${result.page + 1}"/>
                    </c:url>
                    <a href="<c:out value='${nextUrl}'/>">Sau &raquo;</a>
                </c:if>
            </nav>
        </c:if>
    </c:otherwise>
</c:choose>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
