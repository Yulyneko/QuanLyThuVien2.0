<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Chi tiết phiếu mượn"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<header class="page-head">
    <div>
        <h1>Chi tiết phiếu mượn</h1>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>

<c:choose>
    <c:when test="${empty loan}">
        <p class="empty">Không tìm thấy phiếu mượn.</p>
    </c:when>
    <c:otherwise>
        <div class="detail">
            <dl>
                <dt>Mã phiếu</dt>
                <dd><c:out value="${loan.loanId}"/></dd>
                <dt>Độc giả</dt>
                <dd>
                    <c:out value="${loan.readerName}"/>
                    <span class="muted">(<c:out value="${loan.cardNumber}"/>)</span>
                </dd>
                <dt>Tài liệu</dt>
                <dd><c:out value="${loan.documentTitle}"/></dd>
                <dt>Bản sao</dt>
                <dd><c:out value="${loan.barcode}"/></dd>
                <dt>Ngày mượn</dt>
                <dd><c:out value="${loan.borrowDate}"/></dd>
                <dt>Hạn trả</dt>
                <dd><c:out value="${loan.dueDate}"/></dd>
                <dt>Ngày trả</dt>
                <dd><c:out value="${empty loan.returnDate ? 'Chưa trả' : loan.returnDate}"/></dd>
                <dt>Trạng thái</dt>
                <dd><span class="badge"><c:out value="${loan.statusLabel}"/></span></dd>
            </dl>
        </div>

        <h2>Khoản phạt của phiếu</h2>
        <c:choose>
            <c:when test="${empty fines}">
                <p class="empty">Không có khoản phạt nào.</p>
            </c:when>
            <c:otherwise>
                <table>
                    <thead>
                    <tr>
                        <th scope="col">Mã phạt</th>
                        <th scope="col">Loại phạt</th>
                        <th scope="col">Số tiền</th>
                        <th scope="col">Trạng thái</th>
                    </tr>
                    </thead>
                    <tbody>
                    <c:forEach var="fine" items="${fines}">
                        <c:choose>
                            <c:when test="${readerView}">
                                <c:url var="fineDetailUrl" value="/reader/fines/detail">
                                    <c:param name="fineId" value="${fine.fineId}"/>
                                </c:url>
                            </c:when>
                            <c:otherwise>
                                <c:url var="fineDetailUrl" value="/librarian/fines/detail">
                                    <c:param name="fineId" value="${fine.fineId}"/>
                                </c:url>
                            </c:otherwise>
                        </c:choose>
                        <tr>
                            <td>
                                <a href="<c:out value='${fineDetailUrl}'/>">
                                    <c:out value="${fine.fineId}"/>
                                </a>
                            </td>
                            <td>
                                <c:out value="${fine.typeLabel}"/>
                                <c:if test="${not empty fine.damageLabel}">
                                    <span class="muted">(<c:out value="${fine.damageLabel}"/>)</span>
                                </c:if>
                            </td>
                            <td><c:out value="${fine.amountLabel}"/></td>
                            <td><c:out value="${fine.statusLabel}"/></td>
                        </tr>
                    </c:forEach>
                    </tbody>
                </table>
            </c:otherwise>
        </c:choose>
    </c:otherwise>
</c:choose>

<c:choose>
    <c:when test="${readerView}">
        <c:url var="backUrl" value="/reader/loans"/>
    </c:when>
    <c:otherwise>
        <c:url var="backUrl" value="/librarian/loans"/>
    </c:otherwise>
</c:choose>
<p><a href="<c:out value='${backUrl}'/>">Quay lại danh sách phiếu mượn</a></p>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
