<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Lập đơn mua"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<header class="page-head">
    <div>
        <h1>Lập đơn mua</h1>
        <p>Chọn nhà cung cấp và các tài liệu cần mua. Đơn được lưu ở trạng thái
            nháp, sau đó gửi duyệt. Chỉ dòng có chọn tài liệu mới được lưu.</p>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${flashMessage}"/></p>
</c:if>

<c:url var="formAction" value="/librarian/purchases/form"/>
<c:url var="newDocumentUrl" value="/librarian/documents"/>
<p class="muted">
    Chưa có tài liệu cần mua?
    <a href="<c:out value='${newDocumentUrl}'/>" target="_blank" rel="noopener"
       data-purchase-new-doc>Tạo tài liệu mới</a>
    (mở tab mới) rồi tải lại trang này để chọn tài liệu vừa thêm; các dòng đang nhập sẽ được giữ lại.
</p>
<form class="form-page form-page--grid" method="post" action="<c:out value='${formAction}'/>"
      data-purchase-draft>
    <input type="hidden" name="csrfToken"
           value="<c:out value='${sessionScope.csrfToken}'/>">

    <div class="form-field">
        <label for="supplierId">Nhà cung cấp *</label>
        <select id="supplierId" name="supplierId" required>
            <option value="">-- Chọn nhà cung cấp --</option>
            <c:forEach var="supplier" items="${suppliers}">
                <option value="<c:out value='${supplier.id}'/>">
                    <c:out value="${supplier.label}"/>
                </option>
            </c:forEach>
        </select>
    </div>

    <div class="form-field form-field--wide">
        <table>
            <thead>
            <tr>
                <th scope="col">Tài liệu</th>
                <th scope="col">Số lượng</th>
                <th scope="col">Đơn giá (đ)</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="row" begin="1" end="${rowCount}">
                <tr>
                    <td>
                        <label class="muted" for="documentId-<c:out value='${row}'/>">
                            Dòng <c:out value="${row}"/>
                        </label>
                        <select id="documentId-<c:out value='${row}'/>" name="documentId">
                            <option value="">-- Không chọn --</option>
                            <c:forEach var="document" items="${documents}">
                                <option value="<c:out value='${document.id}'/>">
                                    <c:out value="${document.title}"/> (<c:out value="${document.id}"/>)
                                </option>
                            </c:forEach>
                        </select>
                    </td>
                    <td>
                        <input type="number" name="quantity" min="1" step="1"
                               aria-label="Số lượng dòng <c:out value='${row}'/>">
                    </td>
                    <td>
                        <input type="number" name="unitPrice" min="0.01" step="any"
                               aria-label="Đơn giá dòng <c:out value='${row}'/>">
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </div>

    <p>
        <button type="submit">Lưu nháp</button>
        <c:url var="listUrl" value="/librarian/purchases"/>
        <a href="<c:out value='${listUrl}'/>">Quay lại danh sách</a>
    </p>
</form>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
