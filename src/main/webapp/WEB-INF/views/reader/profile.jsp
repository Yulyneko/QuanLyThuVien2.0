<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Hồ sơ độc giả"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<header class="page-head">
    <div>
        <h1>Hồ sơ độc giả</h1>
        <p>Thông tin thẻ, hạn mức mượn và các thao tác tài khoản của một độc giả.</p>
    </div>
</header>

<c:if test="${not empty flashMessage}">
    <p class="flash flash--success" role="status"><c:out value="${flashMessage}"/></p>
</c:if>

<c:choose>
    <c:when test="${empty profile}">
        <p class="empty">Không tìm thấy hồ sơ độc giả.</p>
    </c:when>
    <c:otherwise>
        <div class="stat-strip">
            <div class="stat">
                <span class="stat-num"><c:out value="${currentLoans}"/></span>
                <span class="stat-label">Phiếu đang mượn</span>
            </div>
            <div class="stat">
                <span class="stat-num"><c:out value="${remainingQuota}"/></span>
                <span class="stat-label">Còn được mượn</span>
            </div>
            <div class="stat">
                <span class="stat-num"><c:out value="${profile.maxBooksAllowed}"/></span>
                <span class="stat-label">Hạn mức thẻ</span>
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
            <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${passwordError}"/></p>
        </c:if>
        <c:url var="passwordAction" value="/reader/profile"/>
        <form method="post" action="<c:out value='${passwordAction}'/>" class="form-page form-page--grid">
            <input type="hidden" name="csrfToken"
                   value="<c:out value='${sessionScope.csrfToken}'/>">
            <input type="hidden" name="action" value="changePassword">
            <div class="form-field">
                <label for="currentPassword">Mật khẩu hiện tại</label>
                <input id="currentPassword" type="password" name="currentPassword" required>
            </div>
            <div class="form-field">
                <label for="newPassword">Mật khẩu mới (ít nhất 8 ký tự)</label>
                <input id="newPassword" type="password" name="newPassword" required minlength="8">
            </div>
            <div class="form-field">
                <label for="confirmPassword">Nhập lại mật khẩu mới</label>
                <input id="confirmPassword" type="password" name="confirmPassword" required minlength="8">
            </div>
            <p><button type="submit">Đổi mật khẩu</button></p>
        </form>

        <h2>Mã độc giả tại quầy</h2>
        <p class="muted">Đưa mã 8 ký tự này cho thủ thư khi giao nhận sách. Mã gắn với tài khoản,
            dùng được nhiều lần. Mỗi ngày bạn được đổi mã một lần; mã cũ mất hiệu lực ngay
            sau khi đổi.</p>
        <c:if test="${not empty readerCode}">
            <p class="reader-code"><span class="reader-code-label">Mã tại quầy</span><strong><c:out value="${readerCode}"/></strong></p>
        </c:if>
        <c:if test="${not empty codeError}">
            <p class="flash flash--error" role="alert" tabindex="-1"><c:out value="${codeError}"/></p>
        </c:if>
        <c:url var="codeAction" value="/reader/profile"/>
        <form method="post" action="<c:out value='${codeAction}'/>" class="inline-form">
            <input type="hidden" name="csrfToken"
                   value="<c:out value='${sessionScope.csrfToken}'/>">
            <input type="hidden" name="action" value="changeCode">
            <button type="submit">Đổi mã</button>
        </form>

        <c:if test="${showLock}">
            <c:url var="lockAction" value="/librarian/readers/lock"/>
            <form method="post" action="<c:out value='${lockAction}'/>" class="inline-form">
                <input type="hidden" name="csrfToken"
                       value="<c:out value='${sessionScope.csrfToken}'/>">
                <input type="hidden" name="id" value="<c:out value='${profile.personId}'/>">
                <c:choose>
                    <c:when test="${profile.active}">
                        <input type="hidden" name="locked" value="true">
                        <button type="submit" class="btn-danger"
                                data-confirm="Khoá thẻ độc giả này? Độc giả sẽ không thể mượn sách mới.">Khoá thẻ</button>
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
