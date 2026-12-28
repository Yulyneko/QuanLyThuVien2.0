<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Quản lý tài liệu"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<header class="page-head">
    <div>
        <h1>Quản lý tài liệu</h1>
        <p>Thêm tài liệu, sửa thông tin và gắn bản sao vật lý vào ô kệ.</p>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>
<c:if test="${not empty errorMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
</c:if>

<c:url var="saveAction" value="/librarian/documents"/>
<c:url var="copyAction" value="/librarian/documents/copy"/>
<c:url var="listUrl" value="/librarian/documents"/>

<h2><c:choose><c:when test="${not empty form.documentId}">Sửa tài liệu</c:when>
    <c:otherwise>Thêm tài liệu</c:otherwise></c:choose></h2>
<form class="form-page form-page--grid" method="post" action="<c:out value='${saveAction}'/>">
    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
    <c:if test="${not empty form.documentId}">
        <input type="hidden" name="id" value="<c:out value='${form.documentId}'/>">
    </c:if>

    <div class="form-field">
        <label for="title">Tên tài liệu *</label>
        <input id="title" name="title" type="text" maxlength="255" required
               value="<c:out value='${form.title}'/>">
    </div>
    <div class="form-field">
        <label for="docType">Loại tài liệu *</label>
        <select id="docType" name="docType" required>
            <c:forEach var="type" items="${documentTypes}">
                <option value="<c:out value='${type.code}'/>"
                    <c:if test="${form.docType == type.code}">selected</c:if>>
                    <c:out value="${type.label}"/>
                </option>
            </c:forEach>
        </select>
    </div>
    <div class="form-field">
        <label for="authors">Tác giả</label>
        <input id="authors" name="authors" type="text" maxlength="3000"
               placeholder="Ví dụ: Nguyễn Nhật Ánh, Tô Hoài"
               value="<c:out value='${form.authors}'/>">
        <span class="muted">Nhập tên tác giả; nhiều tác giả cách nhau bằng dấu phẩy.</span>
    </div>
    <div class="form-field">
        <label for="categoryId">Thể loại</label>
        <select id="categoryId" name="categoryId">
            <option value="">-- Chọn thể loại --</option>
            <c:forEach var="category" items="${categories}">
                <option value="<c:out value='${category.id}'/>"
                    <c:if test="${category.id == form.categoryId}">selected</c:if>>
                    <c:out value="${category.name}"/>
                </option>
            </c:forEach>
        </select>
    </div>
    <div class="form-field">
        <label for="publisherId">Nhà xuất bản</label>
        <select id="publisherId" name="publisherId">
            <option value="">-- Chọn nhà xuất bản --</option>
            <c:forEach var="publisher" items="${publishers}">
                <option value="<c:out value='${publisher.id}'/>"
                    <c:if test="${publisher.id == form.publisherId}">selected</c:if>>
                    <c:out value="${publisher.label}"/>
                </option>
            </c:forEach>
        </select>
    </div>
    <div class="form-field">
        <label for="loanPolicyId">Chính sách mượn *</label>
        <select id="loanPolicyId" name="loanPolicyId" required>
            <option value="">-- Chọn chính sách --</option>
            <c:forEach var="policy" items="${loanPolicies}">
                <option value="<c:out value='${policy.id}'/>"
                    <c:if test="${policy.id == form.loanPolicyId}">selected</c:if>>
                    <c:out value="${policy.label}"/>
                </option>
            </c:forEach>
        </select>
    </div>
    <div class="form-field">
        <label for="publishYear">Năm xuất bản</label>
        <input id="publishYear" name="publishYear" type="number" min="1500"
               value="<c:out value='${form.publishYear}'/>">
    </div>
    <div class="form-field">
        <label for="price">Giá (VND) *</label>
        <input id="price" name="price" type="number" min="1" step="1000" required
               value="<c:out value='${form.price}'/>">
    </div>

    <div class="form-field" data-doc-type="BOOK">
        <label for="isbn">ISBN</label>
        <input id="isbn" name="isbn" type="text" maxlength="20"
               value="<c:out value='${form.isbn}'/>">
    </div>
    <div class="form-field" data-doc-type="BOOK">
        <label for="edition">Lần xuất bản</label>
        <input id="edition" name="edition" type="text" maxlength="50"
               value="<c:out value='${form.edition}'/>">
    </div>
    <div class="form-field" data-doc-type="BOOK">
        <label for="pageCount">Số trang</label>
        <input id="pageCount" name="pageCount" type="number" min="1"
               value="<c:out value='${form.pageCount}'/>">
    </div>

    <div class="form-field" data-doc-type="MAGAZINE">
        <label for="issueNumber">Số kỳ</label>
        <input id="issueNumber" name="issueNumber" type="text" maxlength="30"
               value="<c:out value='${form.issueNumber}'/>">
    </div>
    <div class="form-field" data-doc-type="MAGAZINE">
        <label for="frequency">Tần suất xuất bản</label>
        <input id="frequency" name="frequency" type="text" maxlength="30"
               value="<c:out value='${form.frequency}'/>">
    </div>

    <div class="form-field" data-doc-type="EBOOK">
        <label for="fileFormat">Định dạng tệp</label>
        <input id="fileFormat" name="fileFormat" type="text" maxlength="20"
               value="<c:out value='${form.fileFormat}'/>">
    </div>
    <div class="form-field" data-doc-type="EBOOK">
        <label for="fileSizeMb">Dung lượng (MB)</label>
        <input id="fileSizeMb" name="fileSizeMb" type="number" min="0" step="0.01"
               value="<c:out value='${form.fileSizeMb}'/>">
    </div>
    <div class="form-field form-field--wide" data-doc-type="EBOOK">
        <label for="downloadLink">Liên kết tải</label>
        <input id="downloadLink" name="downloadLink" type="text" maxlength="255"
               value="<c:out value='${form.downloadLink}'/>">
    </div>

    <div class="form-field" data-doc-type="RESEARCH_REPORT">
        <label for="institution">Cơ quan báo cáo</label>
        <input id="institution" name="institution" type="text" maxlength="150"
               value="<c:out value='${form.institution}'/>">
    </div>
    <div class="form-field" data-doc-type="RESEARCH_REPORT">
        <label for="researchField">Lĩnh vực</label>
        <input id="researchField" name="researchField" type="text" maxlength="100"
               value="<c:out value='${form.researchField}'/>">
    </div>

    <div class="form-field form-field--wide">
        <label for="description">Mô tả</label>
        <textarea id="description" name="description" rows="3"><c:out value="${form.description}"/></textarea>
    </div>
    <p>
        <button type="submit"><c:choose><c:when test="${not empty form.documentId}">Cập nhật</c:when>
            <c:otherwise>Thêm tài liệu</c:otherwise></c:choose></button>
        <c:if test="${not empty form.documentId}">
            <a href="<c:out value='${listUrl}'/>">Hủy sửa</a>
        </c:if>
    </p>
</form>

<h2>Thêm bản sao</h2>
<form class="form-page form-page--grid" method="post" action="<c:out value='${copyAction}'/>">
    <input type="hidden" name="csrfToken" value="<c:out value='${sessionScope.csrfToken}'/>">
    <div class="form-field">
        <label for="documentId">Tài liệu *</label>
        <select id="documentId" name="documentId" required>
            <option value="">-- Chọn tài liệu --</option>
            <c:forEach var="document" items="${documents.items}">
                <option value="<c:out value='${document.id}'/>"
                    <c:if test="${document.id == copyDocumentId}">selected</c:if>>
                    <c:out value="${document.title}"/>
                </option>
            </c:forEach>
        </select>
    </div>
    <div class="form-field">
        <label for="barcode">Mã vạch *</label>
        <input id="barcode" name="barcode" type="text" maxlength="50" required
               value="<c:out value='${copyBarcode}'/>">
    </div>
    <div class="form-field">
        <label for="slotId">Ô kệ *</label>
        <select id="slotId" name="slotId" required>
            <option value="">-- Chọn ô kệ --</option>
            <c:forEach var="slot" items="${slots}">
                <option value="<c:out value='${slot.id}'/>"
                    <c:if test="${slot.id == copySlotId}">selected</c:if>>
                    <c:out value="${slot.label}"/>
                </option>
            </c:forEach>
        </select>
    </div>
    <p><button type="submit">Thêm bản sao</button></p>
</form>

<h2>Danh sách tài liệu</h2>
<c:choose>
    <c:when test="${empty documents.items}">
        <p class="empty">Chưa có tài liệu nào.</p>
    </c:when>
    <c:otherwise>
        <table>
            <thead>
            <tr>
                <th scope="col">Tên tài liệu</th>
                <th scope="col">Thể loại</th>
                <th scope="col">Năm</th>
                <th scope="col">Bản sao</th>
                <th scope="col">Thao tác</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="document" items="${documents.items}">
                <tr>
                    <td><c:out value="${document.title}"/></td>
                    <td><c:out value="${document.categoryName}"/></td>
                    <td><c:out value="${document.publishYear}"/></td>
                    <td><c:out value="${document.availableCopies}"/> /
                        <c:out value="${document.totalCopies}"/></td>
                    <td>
                        <c:url var="editUrl" value="/librarian/documents">
                            <c:param name="edit" value="${document.id}"/>
                        </c:url>
                        <a href="<c:out value='${editUrl}'/>">Sửa</a>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <p class="muted">Tổng cộng <c:out value="${documents.total}"/> tài liệu.</p>
    </c:otherwise>
</c:choose>

<c:if test="${totalPages > 1}">
    <nav class="pager" aria-label="Phân trang">
        <c:if test="${pageNumber > 1}">
            <c:url var="prevUrl" value="/librarian/documents">
                <c:param name="page" value="${pageNumber - 1}"/>
            </c:url>
            <a href="<c:out value='${prevUrl}'/>">&laquo; Trước</a>
        </c:if>
        <span class="current"><c:out value="${pageNumber}"/> / <c:out value="${totalPages}"/></span>
        <c:if test="${pageNumber < totalPages}">
            <c:url var="nextUrl" value="/librarian/documents">
                <c:param name="page" value="${pageNumber + 1}"/>
            </c:url>
            <a href="<c:out value='${nextUrl}'/>">Sau &raquo;</a>
        </c:if>
    </nav>
</c:if>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
