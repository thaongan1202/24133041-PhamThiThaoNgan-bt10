/* Trang 32-34: gọi API bằng jQuery AJAX với Authorization Bearer + Refresh/Revoke Token DB */
$(function () {
    const TOKEN_KEY = 'tuan10.jwt.token';
    const REFRESH_KEY = 'tuan10.jwt.refreshToken';

    function feedback(message, error = false) {
        $('#feedback')
            .text(message)
            .toggleClass('text-danger', error)
            .toggleClass('text-success', !error);
    }

    function clearTokens() {
        localStorage.removeItem(TOKEN_KEY);
        localStorage.removeItem(REFRESH_KEY);
    }

    function saveTokens(data) {
        if (data.token) {
            localStorage.setItem(TOKEN_KEY, data.token);
        }
        if (data.refreshToken) {
            localStorage.setItem(REFRESH_KEY, data.refreshToken);
        }
        renderTokenPreview();
    }

    function truncateToken(value) {
        if (!value) return 'Chưa có';
        return value.length > 44 ? value.slice(0, 24) + '...' + value.slice(-14) : value;
    }

    function renderTokenPreview() {
        if ($('#accessTokenPreview').length) {
            $('#accessTokenPreview').text(truncateToken(localStorage.getItem(TOKEN_KEY)));
            $('#refreshTokenPreview').text(truncateToken(localStorage.getItem(REFRESH_KEY)));
        }
    }

    function failure(xhr, authenticated = false) {
        const msg = xhr.responseJSON?.detail || xhr.responseJSON?.description || 'Không thể kết nối máy chủ.';
        feedback(msg, true);
        if (authenticated && (xhr.status === 401 || xhr.status === 403)) {
            clearTokens();
            window.location.replace('/login?expired=true');
        }
    }

    function api(url, method, data, protectedApi = false) {
        return $.ajax({
            url,
            type: method,
            dataType: 'json',
            contentType: 'application/json; charset=utf-8',
            data: data !== undefined && data !== null ? JSON.stringify(data) : undefined,
            beforeSend: function (xhr) {
                if (protectedApi) {
                    xhr.setRequestHeader('Authorization', 'Bearer ' + (localStorage.getItem(TOKEN_KEY) || ''));
                }
            }
        });
    }

    function loadTokensTable() {
        api('/auth/tokens', 'GET', null, true)
            .done(function (tokens) {
                const body = $('#tokensTable tbody').empty();
                tokens.forEach(function (item) {
                    const row = $('<tr>');
                    row.append($('<td>').text(item.id));
                    row.append($('<td>').append(
                        $('<span>')
                            .addClass('badge ' + (item.tokenType === 'ACCESS' ? 'bg-primary' : 'bg-success'))
                            .text(item.tokenType)
                    ));
                    row.append($('<td>').addClass('font-monospace small').text(item.tokenPreview));

                    let statusBadge;
                    if (item.active) {
                        statusBadge = $('<span>').addClass('badge bg-success').text('Đang hoạt động');
                    } else if (item.revoked) {
                        statusBadge = $('<span>').addClass('badge bg-danger').text('Đã thu hồi');
                    } else {
                        statusBadge = $('<span>').addClass('badge bg-secondary').text('Hết hạn');
                    }
                    row.append($('<td>').append(statusBadge));
                    row.append($('<td>').addClass('small').text(new Date(item.expiresAt).toLocaleString('vi-VN')));

                    const actionCell = $('<td>');
                    if (!item.revoked) {
                        const btn = $('<button>')
                            .addClass('btn btn-sm btn-outline-danger')
                            .attr('type', 'button')
                            .text('Thu hồi')
                            .on('click', function () {
                                api('/auth/revoke', 'POST', { tokenId: item.id }, true)
                                    .done(function (res) {
                                        feedback(res.message);
                                        loadTokensTable();
                                    })
                                    .fail(function (xhr) {
                                        failure(xhr, true);
                                    });
                            });
                        actionCell.append(btn);
                    } else {
                        actionCell.append($('<span>').addClass('text-muted small').text('Đã vô hiệu'));
                    }
                    row.append(actionCell);
                    body.append(row);
                });
                $('#tokensSection').prop('hidden', false);
            })
            .fail(function (xhr) {
                failure(xhr, true);
            });
    }

    $('#loginForm').on('submit', function (event) {
        event.preventDefault();
        api('/auth/login', 'POST', {
            email: $('#email').val(),
            password: $('#password').val()
        })
            .done(function (data) {
                saveTokens(data);
                window.location.href = '/user/profile';
            })
            .fail(function (xhr) {
                failure(xhr);
            });
    });

    $('#signupForm').on('submit', function (event) {
        event.preventDefault();
        api('/auth/signup', 'POST', {
            fullName: $('#fullName').val(),
            email: $('#signupEmail').val(),
            password: $('#signupPassword').val()
        })
            .done(function (data) {
                $('#email').val(data.email);
                $('#signupPassword').val('');
                feedback('Đăng ký thành công. Bạn có thể đăng nhập.');
            })
            .fail(function (xhr) {
                failure(xhr);
            });
    });

    $('#loadUsers').on('click', function () {
        api('/users', 'GET', null, true)
            .done(function (users) {
                const body = $('#usersTable tbody').empty();
                users.forEach(function (user) {
                    const row = $('<tr>');
                    [user.id, user.fullName, user.email].forEach(val => row.append($('<td>').text(val)));
                    body.append(row);
                });
                $('#usersSection').prop('hidden', false);
            })
            .fail(function (xhr) {
                failure(xhr, true);
            });
    });

    $('#loadTokens').on('click', function () {
        loadTokensTable();
    });

    $('#refreshTokenBtn').on('click', function () {
        const refreshToken = localStorage.getItem(REFRESH_KEY);
        if (!refreshToken) {
            feedback('Không tìm thấy Refresh Token.', true);
            return;
        }
        api('/auth/refresh-token', 'POST', { refreshToken })
            .done(function (data) {
                saveTokens(data);
                feedback('Làm mới token thành công (Refresh Token cũ đã được thu hồi trong DB).');
                loadTokensTable();
            })
            .fail(function (xhr) {
                feedback(xhr.responseJSON?.detail || 'Không thể làm mới token.', true);
            });
    });

    $('#revokeCurrentBtn').on('click', function () {
        const currentToken = localStorage.getItem(TOKEN_KEY);
        if (!currentToken) {
            feedback('Không có Access Token hiện tại.', true);
            return;
        }
        api('/auth/revoke', 'POST', { token: currentToken }, true)
            .done(function (res) {
                feedback(res.message + ' Thử bấm "Refresh Token" để cấp cặp mới hoặc "Xem danh sách" để thấy lỗi 401.');
            })
            .fail(function (xhr) {
                failure(xhr, true);
            });
    });

    $('#revokeAllBtn').on('click', function () {
        api('/auth/revoke-all', 'POST', {}, true)
            .done(function () {
                clearTokens();
                window.location.replace('/login?revoked=true');
            })
            .fail(function (xhr) {
                failure(xhr, true);
            });
    });

    $('#logout').on('click', function () {
        const refreshToken = localStorage.getItem(REFRESH_KEY);
        api('/auth/logout', 'POST', refreshToken ? { token: refreshToken } : {}, true)
            .always(function () {
                clearTokens();
                window.location.href = '/login';
            });
    });

    if ($('#profile').length) {
        if (!localStorage.getItem(TOKEN_KEY)) {
            window.location.replace('/login');
            return;
        }
        renderTokenPreview();
        api('/users/me', 'GET', null, true)
            .done(function (data) {
                $('#profile').text(data.fullName);
                $('#profileEmail').text(data.email);
                $('#images').attr('src', data.images || '/images/avatar.svg');
                $('#profileJson').text(JSON.stringify(data, null, 2));
                loadTokensTable();
            })
            .fail(function (xhr) {
                failure(xhr, true);
            });
    }

    const params = new URLSearchParams(window.location.search);
    if (params.has('expired')) {
        feedback('Phiên đăng nhập hết hạn hoặc token đã bị thu hồi. Vui lòng đăng nhập lại.', true);
    } else if (params.has('revoked')) {
        feedback('Đã thu hồi toàn bộ token trong cơ sở dữ liệu.', false);
    }
});
