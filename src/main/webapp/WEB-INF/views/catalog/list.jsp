<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Tra cứu tài liệu"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="searchAction" value="/catalog"/>

<header class="page-head">
    <div>
        <h1>Tra cứu tài liệu</h1>
        <p>Tìm theo tên tài liệu, mã phân loại (Dewey/LoC) hoặc ISBN. Lọc theo thể loại, loại tài liệu và tình trạng còn sách; trang công khai, không cần đăng nhập.</p>
    </div>
</header>

<form class="filters search-desk" method="get" action="<c:out value='${searchAction}'/>" role="search">
    <input type="search" name="q" placeholder="Tên tài liệu, ISBN hoặc mã phân loại"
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
    <select name="docType" aria-label="Loại tài liệu">
        <option value="">Tất cả loại tài liệu</option>
        <c:forEach var="type" items="${documentTypes}">
            <option value="<c:out value='${type.code}'/>"
                <c:if test="${type.code == selectedDocType}">selected</c:if>>
                <c:out value="${type.label}"/>
            </option>
        </c:forEach>
    </select>
    <select name="sort" aria-label="Sắp xếp">
        <option value="title" <c:if test="${selectedSort == 'title'}">selected</c:if>>Tên A &rarr; Z</option>
        <option value="newest" <c:if test="${selectedSort == 'newest'}">selected</c:if>>Năm xuất bản mới nhất</option>
        <option value="available" <c:if test="${selectedSort == 'available'}">selected</c:if>>Sẵn có nhiều nhất</option>
    </select>
    <label class="filter-check">
        <input type="checkbox" name="available" value="1" <c:if test="${availableOnly}">checked</c:if>>
        Chỉ sách có sẵn
    </label>
    <button type="submit">Tìm kiếm</button>
</form>

<c:choose>
    <c:when test="${empty result.items}">
        <p class="empty">Không tìm thấy tài liệu phù hợp. Thử từ khoá ngắn hơn hoặc chọn &ldquo;Tất cả thể loại&rdquo;.</p>
    </c:when>
    <c:otherwise>
        <div class="catalog-panel">
            <ul class="catalog-list">
                <c:forEach var="document" items="${result.items}">
                    <c:url var="detailUrl" value="/catalog/detail">
                        <c:param name="id" value="${document.id}"/>
                    </c:url>
                    <c:url var="coverUrl" value="/assets/img/covers/${document.id}.jpg"/>
                    <li>
                        <article class="catalog-entry">
                            <img class="book-cover" src="<c:out value='${coverUrl}'/>" alt=""
                                 width="68" height="102" loading="lazy">
                            <div class="entry-body">
                                <h2 class="book-title">
                                    <a class="entry-link" href="<c:out value='${detailUrl}'/>"><c:out value="${document.title}"/></a>
                                </h2>
                                <span class="entry-author"><c:out value="${empty document.authors ? 'Chưa cập nhật tác giả' : document.authors}"/></span>
                                <span class="entry-desc"><c:out value="${empty document.description ? 'Chưa có mô tả cho tài liệu này.' : document.description}"/></span>
                            </div>
                            <div class="entry-cat">
                                <span class="tag"><c:out value="${document.categoryName}"/></span>
                                <c:choose>
                                    <c:when test="${document.availableCopies > 0}">
                                        <span class="badge">Còn <c:out value="${document.availableCopies}"/>/<c:out value="${document.totalCopies}"/> bản</span>
                                    </c:when>
                                    <c:otherwise>
                                        <span class="badge out">Hết bản</span>
                                    </c:otherwise>
                                </c:choose>
                            </div>
                        </article>
                    </li>
                </c:forEach>
            </ul>
        </div>
        <p class="result-summary">Tổng cộng <strong><c:out value="${result.total}"/></strong> tài liệu.</p>

        <c:if test="${totalPages > 1}">
            <c:set var="fromPage" value="${result.page - 2 < 1 ? 1 : result.page - 2}"/>
            <c:set var="toPage" value="${result.page + 2 > totalPages ? totalPages : result.page + 2}"/>
            <nav class="pager" aria-label="Phân trang">
                <c:if test="${result.page > 1}">
                    <c:url var="prevUrl" value="/catalog">
                        <c:param name="q" value="${query}"/>
                        <c:param name="category" value="${selectedCategory}"/>
                        <c:param name="docType" value="${selectedDocType}"/>
                        <c:if test="${availableOnly}">
                            <c:param name="available" value="1"/>
                        </c:if>
                        <c:param name="sort" value="${selectedSort}"/>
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
                                <c:param name="docType" value="${selectedDocType}"/>
                                <c:if test="${availableOnly}">
                                    <c:param name="available" value="1"/>
                                </c:if>
                                <c:param name="sort" value="${selectedSort}"/>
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
                        <c:param name="docType" value="${selectedDocType}"/>
                        <c:if test="${availableOnly}">
                            <c:param name="available" value="1"/>
                        </c:if>
                        <c:param name="sort" value="${selectedSort}"/>
                        <c:param name="page" value="${result.page + 1}"/>
                    </c:url>
                    <a href="<c:out value='${nextUrl}'/>">Sau &raquo;</a>
                </c:if>
            </nav>
        </c:if>
    </c:otherwise>
</c:choose>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
