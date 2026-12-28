<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Chi tiết tài liệu"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="catalogUrl" value="/catalog"/>

<header class="page-head">
    <div>
        <h1>Chi tiết tài liệu</h1>
        <p>Thông tin thư mục, phân loại và mức độ khả dụng của bản sao.</p>
    </div>
</header>

<article class="book-sheet">
    <div class="book-hero">
        <c:url var="coverUrl" value="/assets/img/covers/${document.id}.jpg"/>
        <figure class="book-cover-figure">
            <img class="book-cover book-cover--lg"
                 src="<c:out value='${coverUrl}'/>"
                 alt="Bìa tài liệu <c:out value='${document.title}'/>"
                 width="190" height="285">
        </figure>
        <div class="book-intro">
            <span class="tag"><c:out value="${document.categoryName}"/></span>
            <h2 class="book-detail-title"><c:out value="${document.title}"/></h2>
            <p class="book-detail-author">
                Tác giả: <c:out value="${empty document.authors ? 'Chưa cập nhật' : document.authors}"/>
            </p>
            <p class="book-detail-desc">
                <c:out value="${empty document.description ? 'Chưa cập nhật mô tả cho tài liệu này.' : document.description}"/>
            </p>
            <p class="book-status">
                <c:choose>
                    <c:when test="${document.availableCopies > 0}">
                        <span class="badge"><c:out value="${document.availableCopies}"/> / <c:out value="${document.totalCopies}"/> bản sẵn sàng</span>
                    </c:when>
                    <c:otherwise>
                        <span class="badge out">Hết bản</span>
                    </c:otherwise>
                </c:choose>
            </p>
        </div>
    </div>

    <dl class="book-facts">
        <div>
            <dt>Loại tài liệu</dt>
            <dd><c:out value="${documentType.label}"/></dd>
        </div>
        <div>
            <dt>Đặc điểm loại</dt>
            <dd><c:out value="${typeDescription}"/></dd>
        </div>
        <div>
            <dt>Mã phân loại (Dewey/LoC)</dt>
            <dd><c:out value="${empty document.classificationCode ? 'Chưa cập nhật' : document.classificationCode}"/></dd>
        </div>
        <c:if test="${not empty document.isbn}">
            <div>
                <dt>ISBN</dt>
                <dd><c:out value="${document.isbn}"/></dd>
            </div>
        </c:if>
        <div>
            <dt>Nhà xuất bản</dt>
            <dd><c:out value="${empty document.publisherName ? 'Chưa cập nhật' : document.publisherName}"/></dd>
        </div>
        <div>
            <dt>Năm xuất bản</dt>
            <dd><c:out value="${empty document.publishYear ? 'Chưa cập nhật' : document.publishYear}"/></dd>
        </div>
        <div class="fact--wide">
            <dt>Vị trí kệ</dt>
            <dd>
                <c:choose>
                    <c:when test="${empty locations}">
                        <span class="muted">Chưa xếp kệ.</span>
                    </c:when>
                    <c:otherwise>
                        <ul class="plain">
                            <c:forEach var="copy" items="${locations}">
                                <li><c:out value="${copy.barcode}"/> — <c:out value="${copy.locationLabel}"/> (<c:out value="${copy.statusLabel}"/>)</li>
                            </c:forEach>
                        </ul>
                    </c:otherwise>
                </c:choose>
            </dd>
        </div>
        <div class="fact--wide">
            <dt>Ebook</dt>
            <dd>
                <c:choose>
                    <c:when test="${not empty ebookLink}">
                        <a href="<c:out value='${ebookLink}'/>" target="_blank"
                           rel="noopener noreferrer">Truy cập ebook</a>
                    </c:when>
                    <c:otherwise>
                        <span class="muted">Chưa có bản ebook.</span>
                    </c:otherwise>
                </c:choose>
            </dd>
        </div>
    </dl>

    <c:if test="${currentUser.role == 'READER' and document.availableCopies == 0
            and reservable}">
        <c:url var="reserveAction" value="/reader/reservations"/>
        <form method="post" action="<c:out value='${reserveAction}'/>" class="reserve-form">
            <input type="hidden" name="csrfToken"
                   value="<c:out value='${sessionScope.csrfToken}'/>">
            <input type="hidden" name="action" value="place">
            <input type="hidden" name="documentId" value="<c:out value='${document.id}'/>">
            <button type="submit">Đặt trước tài liệu</button>
        </form>
    </c:if>
</article>

<p class="back-link"><a href="<c:out value='${catalogUrl}'/>">&laquo; Quay lại tra cứu</a></p>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
