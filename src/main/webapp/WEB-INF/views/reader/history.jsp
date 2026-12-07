<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<h2>Lịch sử mượn</h2>
<c:choose>
    <c:when test="${empty history.items}">
        <p class="empty">Chưa có phiếu mượn nào.</p>
    </c:when>
    <c:otherwise>
        <table>
            <thead>
            <tr>
                <th scope="col">Tài liệu</th>
                <th scope="col">Ngày mượn</th>
                <th scope="col">Hạn trả</th>
                <th scope="col">Ngày trả</th>
                <th scope="col">Trạng thái</th>
            </tr>
            </thead>
            <tbody>
            <c:forEach var="loan" items="${history.items}">
                <tr>
                    <td><c:out value="${loan.documentTitle}"/></td>
                    <td><c:out value="${loan.borrowDate}"/></td>
                    <td><c:out value="${loan.dueDate}"/></td>
                    <td><c:out value="${empty loan.returnDate ? '—' : loan.returnDate}"/></td>
                    <td><c:out value="${loan.statusLabel}"/></td>
                </tr>
            </c:forEach>
            </tbody>
        </table>
        <p class="muted">Tổng cộng <c:out value="${history.total}"/> phiếu mượn.</p>

        <c:if test="${totalPages > 1}">
            <c:set var="fromPage" value="${history.page - 2 < 1 ? 1 : history.page - 2}"/>
            <c:set var="toPage" value="${history.page + 2 > totalPages ? totalPages : history.page + 2}"/>
            <nav class="pager" aria-label="Phân trang lịch sử mượn">
                <c:if test="${history.page > 1}">
                    <c:url var="prevUrl" value="${profilePath}">
                        <c:if test="${profileIdParam}">
                            <c:param name="id" value="${profile.personId}"/>
                        </c:if>
                        <c:param name="page" value="${history.page - 1}"/>
                    </c:url>
                    <a href="<c:out value='${prevUrl}'/>">&laquo; Trước</a>
                </c:if>
                <c:forEach var="pageNumber" begin="${fromPage}" end="${toPage}">
                    <c:choose>
                        <c:when test="${pageNumber == history.page}">
                            <span class="current"><c:out value="${pageNumber}"/></span>
                        </c:when>
                        <c:otherwise>
                            <c:url var="pageUrl" value="${profilePath}">
                                <c:if test="${profileIdParam}">
                                    <c:param name="id" value="${profile.personId}"/>
                                </c:if>
                                <c:param name="page" value="${pageNumber}"/>
                            </c:url>
                            <a href="<c:out value='${pageUrl}'/>"><c:out value="${pageNumber}"/></a>
                        </c:otherwise>
                    </c:choose>
                </c:forEach>
                <c:if test="${history.page < totalPages}">
                    <c:url var="nextUrl" value="${profilePath}">
                        <c:if test="${profileIdParam}">
                            <c:param name="id" value="${profile.personId}"/>
                        </c:if>
                        <c:param name="page" value="${history.page + 1}"/>
                    </c:url>
                    <a href="<c:out value='${nextUrl}'/>">Sau &raquo;</a>
                </c:if>
            </nav>
        </c:if>
    </c:otherwise>
</c:choose>
