<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Chi tiết đơn mua"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<header class="page-head">
    <div>
        <h1>Đơn mua <c:out value="${order.id}"/></h1>
        <p>Nhà cung cấp <c:out value="${order.supplierName}"/> &middot;
            ngày đặt <c:out value="${order.orderDate}"/> &middot;
            trạng thái <strong><c:out value="${order.statusLabel}"/></strong></p>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>

<div class="detail">
    <dl>
        <dt>Mã đơn</dt>
        <dd><c:out value="${order.id}"/></dd>
        <dt>Nhà cung cấp</dt>
        <dd><c:out value="${order.supplierName}"/>
            (<c:out value="${order.supplierId}"/>)</dd>
        <dt>Ngày đặt</dt>
        <dd><c:out value="${order.orderDate}"/></dd>
        <dt>Người lập</dt>
        <dd><c:out value="${empty order.createdBy ? '-' : order.createdBy}"/></dd>
        <dt>Trạng thái</dt>
        <dd><c:out value="${order.statusLabel}"/></dd>
        <dt>Người duyệt</dt>
        <dd><c:out value="${empty order.approvedBy ? '-' : order.approvedBy}"/></dd>
        <dt>Duyệt lúc</dt>
        <dd><c:out value="${empty order.approvedAt ? '-' : order.approvedAt}"/></dd>
        <dt>Nhận hàng lúc</dt>
        <dd><c:out value="${empty order.receivedAt ? '-' : order.receivedAt}"/></dd>
        <dt>Lý do huỷ</dt>
        <dd><c:out value="${empty order.cancelReason ? '-' : order.cancelReason}"/></dd>
        <dt>Tổng tiền</dt>
        <dd><strong><c:out value="${order.totalCostLabel}"/> đ</strong></dd>
    </dl>
</div>

<h2>Các dòng hàng</h2>
<c:choose>
    <c:when test="${empty order.items}">
        <p class="empty">Đơn mua chưa có dòng hàng.</p>
    </c:when>
    <c:otherwise>
        <table>
            <thead>
            <tr>
                <th scope="col">Tài liệu</th>
                <th scope="col">Mã tài liệu</th>
                <th scope="col">Số lượng</th>
                <th scope="col">Đơn giá</th>
                <th scope="col">Thành tiền</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="item" items="${order.items}">
                <tr>
                    <td><c:out value="${item.documentTitle}"/></td>
                    <td><c:out value="${item.documentId}"/></td>
                    <td><c:out value="${item.quantity}"/></td>
                    <td><c:out value="${item.unitPriceLabel}"/> đ</td>
                    <td><c:out value="${item.lineTotalLabel}"/> đ</td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>

<h2>Thao tác</h2>
<p class="muted">Đơn đi theo thứ tự Nháp &rarr; Chờ duyệt &rarr; Đã duyệt &rarr; Đã nhận hàng.
    Chỉ đơn đã duyệt mới nhận được hàng; huỷ phải ghi lý do và không huỷ được sau khi nhận.</p>

<c:if test="${order.statusName == 'DRAFT'}">
    <c:url var="submitAction" value="/librarian/purchases"/>
    <form method="post" action="<c:out value='${submitAction}'/>" class="inline-form">
        <input type="hidden" name="csrfToken"
               value="<c:out value='${sessionScope.csrfToken}'/>">
        <input type="hidden" name="id" value="<c:out value='${order.id}'/>">
        <input type="hidden" name="action" value="submit">
        <button type="submit">Gửi duyệt</button>
    </form>
</c:if>

<c:if test="${adminView and order.statusName == 'SUBMITTED'}">
    <c:url var="approveAction" value="/admin/purchases"/>
    <form method="post" action="<c:out value='${approveAction}'/>" class="inline-form">
        <input type="hidden" name="csrfToken"
               value="<c:out value='${sessionScope.csrfToken}'/>">
        <input type="hidden" name="id" value="<c:out value='${order.id}'/>">
        <input type="hidden" name="action" value="approve">
        <button type="submit"
                data-confirm="Duyệt đơn này? Ngân sách năm sẽ bị trừ khi nhận hàng.">Duyệt đơn</button>
    </form>
</c:if>

<c:if test="${order.statusName == 'APPROVED'}">
    <c:url var="receiveAction" value="/librarian/purchases"/>
    <form method="post" action="<c:out value='${receiveAction}'/>" class="inline-form">
        <input type="hidden" name="csrfToken"
               value="<c:out value='${sessionScope.csrfToken}'/>">
        <input type="hidden" name="id" value="<c:out value='${order.id}'/>">
        <input type="hidden" name="action" value="receive">
        <button type="submit"
                data-confirm="Nhận hàng cho đơn này? Bản sao sẽ được thêm vào kho và ngân sách năm bị trừ.">Nhận hàng</button>
    </form>
</c:if>

<c:if test="${order.statusName == 'DRAFT' or order.statusName == 'SUBMITTED'
        or order.statusName == 'APPROVED'}">
    <c:url var="cancelAction" value="/librarian/purchases"/>
    <form method="post" action="<c:out value='${cancelAction}'/>" class="inline-form">
        <input type="hidden" name="csrfToken"
               value="<c:out value='${sessionScope.csrfToken}'/>">
        <input type="hidden" name="id" value="<c:out value='${order.id}'/>">
        <input type="hidden" name="action" value="cancel">
        <label class="muted" for="reason">Lý do huỷ</label>
        <input id="reason" type="text" name="reason" required maxlength="255">
        <button type="submit" class="btn-danger"
                data-confirm="Huỷ đơn mua này? Đơn đã huỷ không thể khôi phục.">Huỷ đơn</button>
    </form>
</c:if>

<p>
    <c:url var="listUrl" value="/librarian/purchases"/>
    <a href="<c:out value='${listUrl}'/>">Quay lại danh sách</a>
    <c:if test="${adminView}">
        <c:url var="adminListUrl" value="/admin/purchases"/>
        <a href="<c:out value='${adminListUrl}'/>">Danh sách duyệt</a>
    </c:if>
</p>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
