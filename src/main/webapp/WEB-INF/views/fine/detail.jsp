<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Chi tiết phiếu phạt"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<header class="page-head">
    <div>
        <h1>Chi tiết phiếu phạt</h1>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>

<c:choose>
    <c:when test="${readerView}">
        <c:url var="backUrl" value="/reader/fines"/>
    </c:when>
    <c:otherwise>
        <c:url var="backUrl" value="/librarian/fines"/>
    </c:otherwise>
</c:choose>

<c:choose>
    <c:when test="${empty fine}">
        <p class="empty">Không tìm thấy phiếu phạt.</p>
    </c:when>
    <c:otherwise>
        <c:choose>
            <c:when test="${readerView}">
                <c:url var="loanDetailUrl" value="/reader/loans/detail">
                    <c:param name="loanId" value="${fine.loanId}"/>
                </c:url>
            </c:when>
            <c:otherwise>
                <c:url var="loanDetailUrl" value="/librarian/loans/detail">
                    <c:param name="loanId" value="${fine.loanId}"/>
                </c:url>
            </c:otherwise>
        </c:choose>

        <div class="detail">
            <dl>
                <dt>Mã phiếu phạt</dt>
                <dd><c:out value="${fine.fineId}"/></dd>
                <dt>Phiếu mượn</dt>
                <dd>
                    <a href="<c:out value='${loanDetailUrl}'/>">
                        <c:out value="${fine.loanId}"/>
                    </a>
                </dd>
                <dt>Độc giả</dt>
                <dd>
                    <c:out value="${fine.readerName}"/>
                    <span class="muted">(<c:out value="${fine.cardNumber}"/>)</span>
                </dd>
                <dt>Loại phạt</dt>
                <dd>
                    <c:out value="${fine.typeLabel}"/>
                    <c:if test="${not empty fine.damageLabel}">
                        <span class="muted">(<c:out value="${fine.damageLabel}"/>)</span>
                    </c:if>
                </dd>
                <dt>Số ngày trễ</dt>
                <dd><c:out value="${fine.daysLate}"/></dd>
                <dt>Số tiền</dt>
                <dd><c:out value="${fine.amountLabel}"/> đ</dd>
                <dt>Trạng thái</dt>
                <dd><span class="badge"><c:out value="${fine.statusLabel}"/></span></dd>
                <c:if test="${not empty fine.paymentDate}">
                    <dt>Ngày thu</dt>
                    <dd><c:out value="${fine.paymentDate}"/></dd>
                </c:if>
                <c:if test="${not empty fine.waivedReason}">
                    <dt>Lý do miễn</dt>
                    <dd><c:out value="${fine.waivedReason}"/></dd>
                </c:if>
                <c:if test="${not empty fine.waivedBy}">
                    <dt>Người miễn</dt>
                    <dd><c:out value="${fine.waivedBy}"/></dd>
                </c:if>
            </dl>
        </div>
    </c:otherwise>
</c:choose>

<p><a href="<c:out value='${backUrl}'/>">Quay lại danh sách phiếu phạt</a></p>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
