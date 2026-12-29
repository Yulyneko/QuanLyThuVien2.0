<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="${adminView ? 'Duyệt đơn mua' : 'Mua sắm'}"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>

<header class="page-head">
    <div>
        <h1>${adminView ? 'Duyệt đơn mua' : 'Mua sắm'}</h1>
        <p>
            <c:choose>
                <c:when test="${adminView}">
                    Đơn đã gửi duyệt kèm tổng chi phí. Chỉ quản trị viên duyệt được.
                </c:when>
                <c:otherwise>
                    Lập đơn mua, gửi duyệt và nhận hàng để sinh bản sao vào ô kệ.
                </c:otherwise>
            </c:choose>
        </p>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>

<c:url var="filterAction" value="${listPath}"/>
<div class="toolbar-row">
    <form class="filters filters--compact" method="get" action="<c:out value='${filterAction}'/>">
        <label for="status">Trạng thái</label>
        <select id="status" name="status">
            <option value="" <c:if test="${empty selectedStatus}">selected</c:if>>Tất cả</option>
            <c:forEach var="state" items="${states}">
                <option value="<c:out value='${state.id}'/>"
                    <c:if test="${state.id == selectedStatus}">selected</c:if>>
                    <c:out value="${state.label}"/>
                </option>
            </c:forEach>
        </select>
        <button type="submit">Lọc</button>
        <c:if test="${not adminView}">
            <c:url var="formUrl" value="/librarian/purchases/form"/>
            <a href="<c:out value='${formUrl}'/>">Lập đơn mua</a>
        </c:if>
    </form>
    <p class="toolbar-meta">Tổng: <strong><c:out value="${orders.total}"/></strong> đơn mua</p>
</div>

<c:choose>
    <c:when test="${empty orders.items}">
        <p class="empty">Không có đơn mua phù hợp.</p>
    </c:when>
    <c:otherwise>
        <table>
            <thead>
            <tr>
                <th scope="col">Đơn mua</th>
                <th scope="col">Nhà cung cấp</th>
                <th scope="col">Ngày đặt</th>
                <th scope="col">Tổng tiền</th>
                <th scope="col">Trạng thái</th>
                <th scope="col">Thao tác</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="order" items="${orders.items}">
                <c:url var="detailUrl" value="/librarian/purchases/detail">
                    <c:param name="id" value="${order.id}"/>
                </c:url>
                <tr>
                    <td><a href="<c:out value='${detailUrl}'/>"><c:out value="${order.id}"/></a></td>
                    <td><c:out value="${order.supplierName}"/></td>
                    <td><c:out value="${order.orderDate}"/></td>
                    <td><c:out value="${order.totalCostLabel}"/> đ</td>
                    <td><c:out value="${order.statusLabel}"/></td>
                    <td>
                        <c:if test="${not adminView and order.statusName == 'DRAFT'}">
                            <c:url var="submitAction" value="/librarian/purchases"/>
                            <form method="post" action="<c:out value='${submitAction}'/>"
                                  class="inline-form">
                                <input type="hidden" name="csrfToken"
                                       value="<c:out value='${sessionScope.csrfToken}'/>">
                                <input type="hidden" name="id"
                                       value="<c:out value='${order.id}'/>">
                                <input type="hidden" name="action" value="submit">
                                <button type="submit">Gửi duyệt</button>
                            </form>
                        </c:if>
                        <c:if test="${not adminView and order.statusName == 'APPROVED'}">
                            <c:url var="receiveAction" value="/librarian/purchases"/>
                            <form method="post" action="<c:out value='${receiveAction}'/>"
                                  class="inline-form">
                                <input type="hidden" name="csrfToken"
                                       value="<c:out value='${sessionScope.csrfToken}'/>">
                                <input type="hidden" name="id"
                                       value="<c:out value='${order.id}'/>">
                                <input type="hidden" name="action" value="receive">
                                <button type="submit"
                                        data-confirm="Nhận hàng cho đơn này? Bản sao sẽ được thêm vào kho và ngân sách năm bị trừ.">Nhận hàng</button>
                            </form>
                        </c:if>
                        <c:if test="${adminView and order.statusName == 'SUBMITTED'}">
                            <c:url var="approveAction" value="/admin/purchases"/>
                            <form method="post" action="<c:out value='${approveAction}'/>"
                                  class="inline-form">
                                <input type="hidden" name="csrfToken"
                                       value="<c:out value='${sessionScope.csrfToken}'/>">
                                <input type="hidden" name="id"
                                       value="<c:out value='${order.id}'/>">
                                <input type="hidden" name="action" value="approve">
                                <button type="submit"
                                        data-confirm="Duyệt đơn này? Ngân sách năm sẽ bị trừ khi nhận hàng.">Duyệt</button>
                            </form>
                        </c:if>
                        <c:if test="${order.statusName != 'DRAFT' and order.statusName != 'SUBMITTED'
                                and order.statusName != 'APPROVED'}">
                            <span class="muted">-</span>
                        </c:if>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>

        <c:if test="${totalPages > 1}">
            <c:set var="fromPage" value="${orders.page - 2 < 1 ? 1 : orders.page - 2}"/>
            <c:set var="toPage"
                   value="${orders.page + 2 > totalPages ? totalPages : orders.page + 2}"/>
            <nav class="pager" aria-label="Phân trang đơn mua">
                <c:if test="${orders.page > 1}">
                    <c:url var="prevUrl" value="${listPath}">
                        <c:param name="status" value="${selectedStatus}"/>
                        <c:param name="page" value="${orders.page - 1}"/>
                    </c:url>
                    <a href="<c:out value='${prevUrl}'/>">&laquo; Trước</a>
                </c:if>
                <c:forEach var="number" begin="${fromPage}" end="${toPage}">
                    <c:choose>
                        <c:when test="${number == orders.page}">
                            <span class="current"><c:out value="${number}"/></span>
                        </c:when>
                        <c:otherwise>
                            <c:url var="pageUrl" value="${listPath}">
                                <c:param name="status" value="${selectedStatus}"/>
                                <c:param name="page" value="${number}"/>
                            </c:url>
                            <a href="<c:out value='${pageUrl}'/>"><c:out value="${number}"/></a>
                        </c:otherwise>
                    </c:choose>
                </c:forEach>
                <c:if test="${orders.page < totalPages}">
                    <c:url var="nextUrl" value="${listPath}">
                        <c:param name="status" value="${selectedStatus}"/>
                        <c:param name="page" value="${orders.page + 1}"/>
                    </c:url>
                    <a href="<c:out value='${nextUrl}'/>">Sau &raquo;</a>
                </c:if>
            </nav>
        </c:if>
    </c:otherwise>
</c:choose>

<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
