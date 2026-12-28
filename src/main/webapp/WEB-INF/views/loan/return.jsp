<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Gửi yêu cầu trả sách"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<header class="page-head">
    <div>
        <h1>Gửi yêu cầu trả sách</h1>
        <p>Tra cứu phiếu mượn rồi gửi yêu cầu trả. Bản sao chuyển sang trạng thái
            chờ kiểm tra cho đến khi thủ thư xác nhận.</p>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>
<c:if test="${not empty errorMessage}">
    <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${errorMessage}"/></p>
</c:if>

<c:url var="lookupAction" value="/librarian/loans/return"/>
<c:url var="returnAction" value="/librarian/loans/return"/>
<c:url var="listUrl" value="/librarian/loans"/>
<form class="filters" method="get" action="<c:out value='${lookupAction}'/>">
    <label for="loanId">Mã phiếu mượn</label>
    <input id="loanId" type="text" name="loanId" required
           value="<c:out value='${param.loanId}'/>">
    <button type="submit">Tra cứu</button>
    <a href="<c:out value='${listUrl}'/>">Về danh sách phiếu</a>
</form>

<c:if test="${not empty loan}">
    <div class="detail">
        <h2>Phiếu <c:out value="${loan.loanId}"/></h2>
        <dl>
            <dt>Độc giả</dt>
            <dd><c:out value="${loan.readerName}"/> (<c:out value="${loan.cardNumber}"/>)</dd>
            <dt>Tài liệu</dt>
            <dd><c:out value="${loan.documentTitle}"/></dd>
            <dt>Bản sao</dt>
            <dd><c:out value="${loan.barcode}"/></dd>
            <dt>Ngày mượn</dt>
            <dd><c:out value="${loan.borrowDate}"/></dd>
            <dt>Hạn trả</dt>
            <dd><c:out value="${loan.dueDate}"/></dd>
            <dt>Trạng thái</dt>
            <dd><c:out value="${loan.statusLabel}"/></dd>
        </dl>
        <c:if test="${loan.returnable}">
            <form method="post" action="<c:out value='${returnAction}'/>">
                <input type="hidden" name="csrfToken"
                       value="<c:out value='${sessionScope.csrfToken}'/>">
                <input type="hidden" name="loanId" value="<c:out value='${loan.loanId}'/>">
                <button type="submit"
                        data-confirm="Gửi yêu cầu trả sách này? Bản sao sẽ chuyển sang chờ kiểm tra.">Gửi yêu cầu trả</button>
            </form>
        </c:if>
        <c:if test="${loan.pendingInspection}">
            <p class="badge">Phiếu đang chờ kiểm tra.</p>
        </c:if>
    </div>
</c:if>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
