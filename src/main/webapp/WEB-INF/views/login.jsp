<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="vi">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="color-scheme" content="light">
    <title>Đăng nhập - Quản lý thư viện</title>
    <link rel="preconnect" href="https://fonts.googleapis.com">
    <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
    <link rel="stylesheet"
          href="https://fonts.googleapis.com/css2?family=Cormorant+Garamond:wght@500;600;700&amp;family=Crimson+Pro:ital,wght@0,300;0,400;0,600;1,400&amp;display=swap">
    <c:url var="themeCss" value="/assets/css/theme.css"/>
    <link rel="stylesheet" href="<c:out value='${themeCss}'/>">
    <style>
        body {
            min-height: 100vh;
            display: grid;
            place-items: center;
            padding: var(--space-5) var(--space-4);
        }
        .auth {
            display: grid;
            grid-template-columns: minmax(0, 1.05fr) minmax(0, .95fr);
            width: 100%;
            max-width: 940px;
            margin: 0 auto;
            background: var(--surface);
            border: 1px solid var(--line);
            border-radius: 12px;
            overflow: hidden;
            box-shadow: var(--shadow-lg);
        }
        .auth-plate {
            position: relative;
            padding: 48px 40px;
            color: #FFF7E6;
            background:
                radial-gradient(120% 80% at 10% 0%, #8A3413 0%, rgba(138, 52, 19, 0) 60%),
                linear-gradient(165deg, #7C2D12 0%, #4C1C08 100%);
        }
        .auth-plate::after {
            content: "";
            position: absolute;
            left: 40px;
            right: 40px;
            bottom: 40px;
            height: 3px;
            background: linear-gradient(90deg, var(--brass-light), rgba(201, 162, 39, 0));
        }
        .auth-plate .stamp {
            display: inline-block;
            font-size: .68rem;
            font-weight: 700;
            letter-spacing: .22em;
            text-transform: uppercase;
            color: #F1D9A8;
            border: 1px solid rgba(241, 217, 168, .45);
            border-radius: 999px;
            padding: 4px 12px;
            margin-bottom: 28px;
        }
        .auth-plate h1 {
            color: #FFF7E6;
            font-size: clamp(1.9rem, 1.4rem + 1.4vw, 2.5rem);
            line-height: 1.15;
            margin-bottom: 12px;
        }
        .auth-plate p {
            color: #F6E7C8;
            font-size: 1rem;
            max-width: 34ch;
        }
        .auth-plate .shelves {
            display: flex;
            align-items: flex-end;
            gap: 6px;
            margin-top: 28px;
            height: 74px;
        }
        .auth-plate .shelves span {
            display: block;
            width: 13px;
            border-radius: 2px 2px 0 0;
            background: linear-gradient(180deg, #C9A227, #8A6A1F);
            opacity: .85;
        }
        .auth-plate .shelves span:nth-child(3n) { background: linear-gradient(180deg, #D9C9A3, #A8905F); }
        .auth-plate .shelves span:nth-child(4n) { background: linear-gradient(180deg, #B9603A, #7C2D12); }
        .auth-form { padding: 44px 40px; }
        .auth-form h2 {
            font-size: 1.45rem;
            margin-bottom: 4px;
        }
        .auth-form .muted { margin-bottom: 24px; }
        .auth-form button { width: 100%; }
        .auth-foot {
            margin: 28px 0 0;
            font-size: .82rem;
            color: var(--ink-muted);
            border-top: 1px solid var(--line);
            padding-top: 16px;
        }
        @media (max-width: 820px) {
            .auth { grid-template-columns: 1fr; margin: 0; }
            .auth-plate { padding: 32px 24px; }
            .auth-plate::after { display: none; }
            .auth-plate .shelves { height: 48px; margin-top: 16px; }
            .auth-form { padding: 32px 24px; }
        }
    </style>
</head>
<body>
<main class="auth">
    <section class="auth-plate">
        <span class="stamp">Phòng đọc số</span>
        <h1>Quản lý thư viện</h1>
        <p>Tra cứu kho sách, mượn trả tại kệ bằng mã QR, theo dõi đặt trước và xử lý phạt trong một hệ thống.</p>
        <div class="shelves" aria-hidden="true">
            <span style="height: 58px"></span><span style="height: 46px"></span><span style="height: 68px"></span>
            <span style="height: 38px"></span><span style="height: 60px"></span><span style="height: 50px"></span>
            <span style="height: 70px"></span><span style="height: 42px"></span><span style="height: 56px"></span>
            <span style="height: 64px"></span><span style="height: 36px"></span><span style="height: 52px"></span>
        </div>
    </section>
    <section class="auth-form">
        <h2>Đăng nhập</h2>
        <p class="muted">Dùng tài khoản độc giả, thủ thư hoặc quản trị viên.</p>
        <c:if test="${not empty error}">
            <p class="error" role="alert"><c:out value="${error}"/></p>
        </c:if>
        <c:url var="loginUrl" value="/login"/>
        <form method="post" action="${loginUrl}">
            <input type="hidden" name="csrfToken" value="<c:out value='${csrfToken}'/>">
            <div class="form-field">
                <label for="username">Tên đăng nhập</label>
                <input id="username" name="username" type="text" autocomplete="username"
                       value="<c:out value='${username}'/>" required autofocus>
            </div>
            <div class="form-field">
                <label for="password">Mật khẩu</label>
                <input id="password" name="password" type="password" autocomplete="current-password" required>
            </div>
            <button type="submit">Đăng nhập</button>
        </form>
        <p class="auth-foot">Tài khoản demo: <strong>reader1</strong>, <strong>librarian1</strong>, <strong>admin</strong> — mật khẩu <strong>123456</strong>.</p>
    </section>
</main>
</body>
</html>
