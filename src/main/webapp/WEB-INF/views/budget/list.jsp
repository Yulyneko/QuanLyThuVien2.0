<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Quản lý ngân sách"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="newUrl" value="/admin/budgets/form"/>

<header class="page-head">
    <div>
        <h1>Quản lý ngân sách theo năm</h1>
        <p>Mỗi năm một hạn mức mua sắm. Số đã chi chỉ tăng khi nhận hàng; khi sửa hạn mức
            phải bảo đảm còn đủ cho các đơn đã duyệt chưa nhận.</p>
    </div>
    <a class="btn" href="<c:out value='${newUrl}'/>">Thêm ngân sách</a>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>
<c:if test="${not empty errorMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
</c:if>

<c:choose>
    <c:when test="${empty budgets}">
        <p class="empty">Chưa có ngân sách năm nào.</p>
    </c:when>
    <c:otherwise>
        <table>
            <thead>
            <tr>
                <th scope="col">Năm</th>
                <th scope="col">Tổng ngân sách (đ)</th>
                <th scope="col">Đã chi (đ)</th>
                <th scope="col">Còn lại (đ)</th>
                <th scope="col">Mức sử dụng</th>
                <th scope="col">Thao tác</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="budget" items="${budgets}">
                <tr>
                    <td><c:out value="${budget.fiscalYear}"/></td>
                    <td><c:out value="${budget.totalAmountLabel}"/></td>
                    <td><c:out value="${budget.spentAmountLabel}"/></td>
                    <td><c:out value="${budget.remainingAmountLabel}"/></td>
                    <td>
                        <div class="budget-meter${budget.spentPercent >= 100 ? ' is-full' : (budget.spentPercent >= 80 ? ' is-warn' : '')}">
                            <progress value="<c:out value='${budget.spentPercent}'/>" max="100"
                                      aria-label="Tỷ lệ đã chi năm <c:out value='${budget.fiscalYear}'/>"></progress>
                            <span class="budget-percent"><c:out value="${budget.spentPercent}"/>%</span>
                        </div>
                    </td>
                    <td>
                        <c:url var="editUrl" value="/admin/budgets/form">
                            <c:param name="id" value="${budget.id}"/>
                        </c:url>
                        <a href="<c:out value='${editUrl}'/>">Sửa hạn mức</a>
                    </td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
