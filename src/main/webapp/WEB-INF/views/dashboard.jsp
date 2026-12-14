<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="pageTitle" value="Dashboard"/>
<%@ include file="/WEB-INF/views/layout/header.jsp" %>
<c:url var="catalogUrl" value="/catalog"/>
<section class="page-hero" data-photo="strahov">
    <span class="eyebrow">Tổng quan</span>
    <h1>Dashboard</h1>
    <p>Tình hình kho tài liệu trong thư viện.</p>
</section>

<div class="cards">
    <div class="card">
        <span class="num"><c:out value="${stats.documentCount}"/></span>
        <span class="label">Đầu sách</span>
    </div>
    <div class="card">
        <span class="num"><c:out value="${stats.copyCount}"/></span>
        <span class="label">Bản sao</span>
    </div>
    <div class="card">
        <span class="num"><c:out value="${stats.categoryCount}"/></span>
        <span class="label">Thể loại</span>
    </div>
</div>

<p><a class="btn btn-secondary" href="<c:out value='${catalogUrl}'/>">Tra cứu tài liệu</a></p>

<c:url var="readingRoomImg" value="/assets/img/reading-room-graz.jpg"/>
<figure class="photo-figure photo-figure--band">
    <img src="<c:out value='${readingRoomImg}'/>" width="1600" height="1200" loading="lazy"
         alt="Phòng đọc thư viện với dãy bàn gỗ và đèn đọc sách dưới giếng trời">
    <figcaption>Phòng đọc Đại học Graz — bàn đọc đặt dưới giếng trời, sách tra tại kệ.</figcaption>
</figure>
<%@ include file="/WEB-INF/views/layout/footer.jsp" %>
