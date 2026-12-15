<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Hồ sơ độc giả"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<h1>Hồ sơ độc giả</h1>

<c:if test="${not empty flashMessage}">
    <p class="badge"><c:out value="${flashMessage}"/></p>
</c:if>

<c:choose>
    <c:when test="${empty profile}">
        <p class="empty">Không tìm thấy hồ sơ độc giả.</p>
    </c:when>
    <c:otherwise>
        <div class="cards">
            <div class="card">
                <span class="num"><c:out value="${currentLoans}"/></span>
                <span class="label">Phiếu đang mượn</span>
            </div>
            <div class="card">
                <span class="num"><c:out value="${remainingQuota}"/></span>
                <span class="label">Còn được mượn</span>
            </div>
            <div class="card">
                <span class="num"><c:out value="${profile.maxBooksAllowed}"/></span>
                <span class="label">Hạn mức thẻ</span>
            </div>
        </div>

        <div class="detail">
            <dl>
                <dt>Mã thẻ</dt>
                <dd><c:out value="${profile.cardNumber}"/></dd>
                <dt>Họ tên</dt>
                <dd><c:out value="${profile.fullName}"/></dd>
                <dt>Tên đăng nhập</dt>
                <dd><c:out value="${profile.username}"/></dd>
                <dt>Loại độc giả</dt>
                <dd><c:out value="${profile.readerTypeLabel}"/></dd>
                <dt>Ngày cấp thẻ</dt>
                <dd><c:out value="${profile.membershipDate}"/></dd>
                <dt>Email</dt>
                <dd><c:out value="${profile.email}"/></dd>
                <dt>Số điện thoại</dt>
                <dd><c:out value="${profile.phone}"/></dd>
                <dt>Địa chỉ</dt>
                <dd><c:out value="${profile.address}"/></dd>
                <dt>Trạng thái thẻ</dt>
                <dd>
                    <c:choose>
                        <c:when test="${profile.active}">
                            <span class="badge">Hoạt động</span>
                        </c:when>
                        <c:otherwise>
                            <span class="badge out">Đã khoá</span>
                        </c:otherwise>
                    </c:choose>
                </dd>
                <c:if test="${not empty profile.lockedUntil}">
                    <dt>Khoá đăng nhập đến</dt>
                    <dd><c:out value="${profile.lockedUntil}"/></dd>
                </c:if>
            </dl>
        </div>

        <h2>Đổi mật khẩu</h2>
        <c:if test="${not empty passwordError}">
            <p class="badge out"><c:out value="${passwordError}"/></p>
        </c:if>
        <c:url var="passwordAction" value="/reader/profile"/>
        <form method="post" action="<c:out value='${passwordAction}'/>" class="filters">
            <input type="hidden" name="csrfToken"
                   value="<c:out value='${sessionScope.csrfToken}'/>">
            <input type="hidden" name="action" value="changePassword">
            <label for="currentPassword">Mật khẩu hiện tại</label>
            <input id="currentPassword" type="password" name="currentPassword" required>
            <label for="newPassword">Mật khẩu mới (ít nhất 8 ký tự)</label>
            <input id="newPassword" type="password" name="newPassword" required minlength="8">
            <label for="confirmPassword">Nhập lại mật khẩu mới</label>
            <input id="confirmPassword" type="password" name="confirmPassword" required minlength="8">
            <button type="submit">Đổi mật khẩu</button>
        </form>

        <c:if test="${showQr}">
            <h2>Mã mượn sách</h2>
            <p class="muted">Mã dùng một lần, hết hạn sau 120 giây. Đọc mã này cho thủ thư ở quầy
                để tạo phiếu mượn.</p>
            <c:if test="${not empty qrToken}">
                <p class="qr-token"><strong><c:out value="${qrToken}"/></strong>
                    <span class="muted">hết hạn lúc <c:out value="${qrExpiresAt}"/></span></p>
            </c:if>
            <c:if test="${not empty qrError}">
                <p class="badge out"><c:out value="${qrError}"/></p>
            </c:if>
            <c:url var="qrAction" value="/reader/profile"/>
            <form method="post" action="<c:out value='${qrAction}'/>" class="inline-form">
                <input type="hidden" name="csrfToken"
                       value="<c:out value='${sessionScope.csrfToken}'/>">
                <input type="hidden" name="action" value="issueQr">
                <button type="submit">Tạo mã mượn</button>
            </form>
        </c:if>

        <c:if test="${showLock}">
            <c:url var="lockAction" value="/librarian/readers/lock"/>
            <form method="post" action="<c:out value='${lockAction}'/>" class="inline-form">
                <input type="hidden" name="csrfToken"
                       value="<c:out value='${sessionScope.csrfToken}'/>">
                <input type="hidden" name="id" value="<c:out value='${profile.personId}'/>">
                <c:choose>
                    <c:when test="${profile.active}">
                        <input type="hidden" name="locked" value="true">
                        <button type="submit">Khoá thẻ</button>
                    </c:when>
                    <c:otherwise>
                        <input type="hidden" name="locked" value="false">
                        <button type="submit">Mở khoá thẻ</button>
                    </c:otherwise>
                </c:choose>
            </form>
        </c:if>

        <jsp:include page="/WEB-INF/views/reader/history.jsp"/>
    </c:otherwise>
</c:choose>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
