/* Cross-border procurement — operations console (vanilla JS, no build step). */
const App = (() => {
    'use strict';

    const TOKEN_KEY = 'cb_admin_token';
    const LANG_KEY = 'ripick.admin.lang';
    const I18N = (window.AdminI18n && window.AdminI18n.messages) || { zh: {} };
    const HTML_LANG = (window.AdminI18n && window.AdminI18n.htmlLang) || { zh: 'zh-CN', en: 'en', tr: 'tr' };
    const LOCALES = (window.AdminI18n && window.AdminI18n.locale) || { zh: 'zh-CN', en: 'en-US', tr: 'tr-TR' };

    function normalizeLang(value) {
        if (!value) return '';
        const normalized = String(value).toLowerCase();
        if (normalized === 'zh' || normalized.indexOf('zh-') === 0) return 'zh';
        if (normalized === 'tr' || normalized.indexOf('tr-') === 0) return 'tr';
        if (normalized === 'en' || normalized.indexOf('en-') === 0) return 'en';
        return '';
    }

    function detectLang() {
        let stored = '';
        try { stored = localStorage.getItem(LANG_KEY) || ''; } catch (e) { /* storage may be unavailable */ }
        const fromStore = normalizeLang(stored);
        if (fromStore) return fromStore;
        const browser = ((navigator.languages && navigator.languages[0]) || navigator.language || 'en').toLowerCase();
        if (browser.indexOf('zh') === 0) return 'zh';
        if (browser.indexOf('tr') === 0) return 'tr';
        return 'en';
    }

    let lang = detectLang();

    function t(key, vars) {
        const table = I18N[lang] || {};
        let text = table[key];
        if (text === undefined && I18N.zh) text = I18N.zh[key];
        if (text === undefined) text = key;
        if (vars) {
            Object.keys(vars).forEach((name) => {
                const value = vars[name];
                text = text.replaceAll('{' + name + '}', value === null || value === undefined ? '' : String(value));
            });
        }
        return text;
    }

    const state = {
        token: localStorage.getItem(TOKEN_KEY) || '',
        user: null,
        customer: null,
        route: '',
        demandStatus: '',
        demandQuery: '',
        groupStatus: '',
        groupScope: '',
        groupQuery: '',
        productStatus: '',
        productQuery: '',
        followStage: '',
        exceptionStatus: '',
        auditQuery: ''
    };

    const $ = (selector) => document.querySelector(selector);

    const BADGE_CLASS = {
        NEED_INFO: 'amber', QUOTED: 'blue', INTENT_CONFIRMED: 'purple', FOLLOW_UP: 'purple',
        COMPLETED: 'green', CANCELLED: 'red', CLOSED_LOST: 'red', SENT: 'blue', ACCEPTED: 'green',
        EXPIRED: 'red', WITHDRAWN: 'amber', SUPERSEDED: 'amber', RECRUITING: 'blue',
        CLOSED_PENDING_VERIFICATION: 'amber', FORMED: 'green', FAILED: 'red',
        PENDING_VERIFICATION: 'amber', PROCUREMENT: 'blue', QC: 'purple', SHIPPING: 'purple',
        DELIVERED: 'green', CLOSED: 'green', OPEN: 'amber', IN_PROGRESS: 'blue', RESOLVED: 'green',
        ACTIVE: 'green', WITHDRAWN_AFTER_FREEZE: 'red', FORMAL: 'blue', BUDGET: 'amber',
        PUBLISHED: 'green', ARCHIVED: 'red', DOMESTIC: 'purple', OVERSEAS: 'blue',
        PENDING: 'amber', REJECTED: 'red', PASS: 'green', FAIL: 'red'
    };

    function enumLabel(group, value) {
        if (value === null || value === undefined || value === '') return '-';
        const key = group + '.' + value;
        const translated = t(key);
        return translated === key ? String(value) : translated;
    }

    function label(value) {
        return enumLabel('status', value);
    }

    function badge(value, group) {
        if (!value) return '<span class="badge">-</span>';
        return `<span class="badge ${BADGE_CLASS[value] || ''}">${escapeHtml(enumLabel(group || 'status', value))}</span>`;
    }

    function escapeHtml(value) {
        if (value === null || value === undefined) return '';
        return String(value)
            .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
            .replaceAll('"', '&quot;').replaceAll("'", '&#039;');
    }

    function numberLocale() {
        return LOCALES[lang] || 'en-US';
    }

    function money(amount, currency) {
        if (amount === null || amount === undefined || amount === '') return '-';
        const number = Number(amount);
        if (!Number.isFinite(number)) return `${escapeHtml(currency || '')} ${escapeHtml(amount)}`;
        let formatted;
        try {
            formatted = new Intl.NumberFormat(numberLocale(), {
                minimumFractionDigits: 2, maximumFractionDigits: 2
            }).format(number);
        } catch (e) {
            formatted = number.toFixed(2);
        }
        return `${escapeHtml(currency || '')} ${formatted}`;
    }

    function fmtDate(value, timezone) {
        if (!value) return '-';
        try {
            return new Date(value).toLocaleString(numberLocale(), {
                timeZone: timezone || 'Asia/Shanghai', hour12: false,
                year: 'numeric', month: '2-digit', day: '2-digit',
                hour: '2-digit', minute: '2-digit'
            });
        } catch (e) {
            return value;
        }
    }

    function emptyRow(colspan, key) {
        return `<tr><td colspan="${colspan}"><div class="empty">${escapeHtml(t(key))}</div></td></tr>`;
    }

    function partsInZone(date, timeZone) {
        const formatter = new Intl.DateTimeFormat('en-US', {
            timeZone: timeZone || 'UTC', hourCycle: 'h23',
            year: 'numeric', month: '2-digit', day: '2-digit',
            hour: '2-digit', minute: '2-digit', second: '2-digit'
        });
        const parts = {};
        formatter.formatToParts(date).forEach((part) => { parts[part.type] = part.value; });
        return parts;
    }

    function toZonedInput(date, timeZone) {
        const p = partsInZone(date, timeZone);
        return `${p.year}-${p.month}-${p.day}T${p.hour}:${p.minute}`;
    }

    function fromZonedInput(value, timeZone) {
        if (!value) return null;
        const [datePart, timePart] = value.split('T');
        const [year, month, day] = datePart.split('-').map(Number);
        const [hour, minute] = timePart.split(':').map(Number);
        const asUtc = Date.UTC(year, month - 1, day, hour, minute);
        let guess = asUtc;
        for (let i = 0; i < 2; i += 1) {
            const p = partsInZone(new Date(guess), timeZone);
            const localAsUtc = Date.UTC(Number(p.year), Number(p.month) - 1, Number(p.day),
                Number(p.hour), Number(p.minute), Number(p.second));
            const offset = localAsUtc - guess;
            guess = asUtc - offset;
        }
        return new Date(guess).toISOString();
    }

    function toLocalInput(date) {
        const pad = (n) => String(n).padStart(2, '0');
        return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
    }

    function fromLocalInput(value) {
        if (!value) return null;
        return new Date(value).toISOString();
    }

    function toast(message, isError) {
        const el = $('#toast');
        el.textContent = message;
        el.className = 'toast show' + (isError ? ' error' : '');
        clearTimeout(el._timer);
        el._timer = setTimeout(() => { el.className = 'toast'; }, 3200);
    }

    async function api(path, options = {}) {
        const opts = { method: options.method || 'GET', headers: { ...(options.headers || {}) } };
        if (state.token) opts.headers.Authorization = `Bearer ${state.token}`;
        if (options.body !== undefined) {
            opts.headers['Content-Type'] = 'application/json';
            opts.body = JSON.stringify(options.body);
        }
        const response = await fetch(path, opts);
        if (response.status === 401) {
            logout();
            throw new Error(t('error.sessionExpired'));
        }
        if (response.status === 204) return null;
        const text = await response.text();
        let data = null;
        if (text) {
            try { data = JSON.parse(text); } catch (e) { data = text; }
        }
        if (!response.ok) {
            let message = (data && (data.message || data.code)) || t('error.requestFailed', { status: response.status });
            if (data && data.fieldErrors) {
                message += t('error.fieldPrefix') + Object.values(data.fieldErrors).join(t('error.fieldSeparator'));
            }
            throw new Error(message);
        }
        return data;
    }

    async function openAttachment(id) {
        try {
            const response = await fetch(`/api/attachments/${id}`, {
                headers: { Authorization: `Bearer ${state.token}` }
            });
            if (!response.ok) throw new Error(t('error.attachmentRead'));
            const blob = await response.blob();
            const url = URL.createObjectURL(blob);
            window.open(url, '_blank');
            setTimeout(() => URL.revokeObjectURL(url), 60000);
        } catch (error) {
            toast(error.message, true);
        }
    }

    function applyStaticTexts() {
        document.documentElement.lang = HTML_LANG[lang] || 'en';
        document.title = t('app.title');
        document.querySelectorAll('[data-i18n]').forEach((el) => {
            el.textContent = t(el.dataset.i18n);
        });
        document.querySelectorAll('[data-i18n-placeholder]').forEach((el) => {
            el.placeholder = t(el.dataset.i18nPlaceholder);
        });
        document.querySelectorAll('[data-i18n-aria]').forEach((el) => {
            el.setAttribute('aria-label', t(el.dataset.i18nAria));
        });
        document.querySelectorAll('.lang-switch').forEach((group) => {
            group.setAttribute('aria-label', t('lang.label'));
            group.querySelectorAll('[data-lang]').forEach((button) => {
                button.setAttribute('aria-pressed', button.dataset.lang === lang ? 'true' : 'false');
            });
        });
        if (state.user) renderCurrentUser();
    }

    function renderCurrentUser() {
        if (!state.user) return;
        $('#current-user').innerHTML = `<b>${escapeHtml(state.user.displayName)}</b>${escapeHtml(enumLabel('role', state.user.role))}${state.customer ? ' · ' + escapeHtml(state.customer.name) : ''}`;
    }

    function setLang(next) {
        const normalized = normalizeLang(next);
        if (!normalized) return;
        if (normalized === lang) {
            applyStaticTexts();
            return;
        }
        lang = normalized;
        try { localStorage.setItem(LANG_KEY, lang); } catch (e) { /* storage may be unavailable */ }
        applyStaticTexts();
        if (state.user) {
            closeModal();
            route();
        } else {
            $('#login-error').textContent = '';
        }
    }

    function showLogin() {
        $('#login-screen').classList.remove('hidden');
        $('#app').classList.add('hidden');
        applyStaticTexts();
    }

    function showApp() {
        $('#login-screen').classList.add('hidden');
        $('#app').classList.remove('hidden');
        applyStaticTexts();
        renderCurrentUser();
    }

    function logout() {
        state.token = '';
        state.user = null;
        state.customer = null;
        localStorage.removeItem(TOKEN_KEY);
        showLogin();
    }

    async function login(event) {
        event.preventDefault();
        const form = new FormData(event.target);
        $('#login-error').textContent = '';
        try {
            const result = await api('/api/auth/login', {
                method: 'POST',
                body: { username: form.get('username'), password: form.get('password') }
            });
            state.token = result.token;
            state.user = result.user;
            state.customer = result.customer;
            localStorage.setItem(TOKEN_KEY, result.token);
            showApp();
            if (!location.hash) location.hash = '#/workbench';
            await route();
        } catch (error) {
            $('#login-error').textContent = error.message;
        }
    }

    function setTitle(title, subtitle) {
        $('#page-title').textContent = title;
        $('#page-subtitle').textContent = subtitle || '';
    }

    function setActiveNav(page) {
        document.querySelectorAll('#nav a').forEach((item) => {
            item.classList.toggle('active', item.dataset.route === page);
        });
    }

    async function route() {
        if (!state.user) {
            state.user = await api('/api/auth/me').then((me) => me.user).catch(() => null);
            if (!state.user) { showLogin(); return; }
            renderCurrentUser();
        }
        const raw = location.hash.replace(/^#\/?/, '') || 'workbench';
        state.route = raw;
        const parts = raw.split('/');
        const page = parts[0];
        setActiveNav(page);
        const view = $('#view');
        view.innerHTML = `<div class="card empty">${escapeHtml(t('common.loading'))}</div>`;
        try {
            if (page === 'demands' && parts[1]) await pageDemand(parts[1]);
            else if (page === 'demands') await pageDemands();
            else if (page === 'products') await pageProducts();
            else if (page === 'group-buys' && parts[1]) await pageGroup(parts[1]);
            else if (page === 'group-buys') await pageGroups();
            else if (page === 'follow-ups' && parts[1]) await pageFollowUp(parts[1]);
            else if (page === 'follow-ups') await pageFollowUps();
            else if (page === 'exceptions') await pageExceptions();
            else if (page === 'customers') await pageCustomers();
            else if (page === 'users') await pageUsers();
            else if (page === 'metrics') await pageMetrics();
            else if (page === 'audit') await pageAudit();
            else if (page === 'settings') await pageSettings();
            else await pageWorkbench();
        } catch (error) {
            view.innerHTML = `<div class="card"><div class="empty">${escapeHtml(error.message)}</div></div>`;
        }
    }

    /* ---------------- workbench ---------------- */

    async function pageWorkbench() {
        setTitle(t('page.workbench.title'), t('page.workbench.subtitle'));
        const data = await api('/api/admin/workbench');
        const stat = (labelText, value, hint) => `
            <div class="stat"><span>${escapeHtml(labelText)}</span><b>${value}</b><em>${escapeHtml(hint)}</em></div>`;
        const demandRow = (item) => `
            <div class="list-item">
                <div><div class="t">${escapeHtml(item.title || '-')} ${badge(item.status)}</div>
                <div class="s">${escapeHtml(item.demandNo)} · ${escapeHtml(item.quantity || '-')} ${escapeHtml(item.unit || '')} · ${escapeHtml(t('common.updatedAt', { time: fmtDate(item.updatedAt) }))}</div></div>
                <a class="btn small" href="#/demands/${item.id}">${escapeHtml(t('workbench.action.process'))}</a>
            </div>`;
        const followRow = (item) => `
            <div class="list-item">
                <div><div class="t">${escapeHtml(item.productName || '-')} ${badge(item.stage)}</div>
                <div class="s">${escapeHtml(item.orderNo)} · ${escapeHtml(item.customerName || '')} · ${escapeHtml(item.quantity || '-')} ${escapeHtml(item.unit || '')}</div></div>
                <a class="btn small" href="#/follow-ups/${item.id}">${escapeHtml(t('workbench.action.verify'))}</a>
            </div>`;
        const groupRow = (item) => `
            <div class="list-item">
                <div><div class="t">${escapeHtml(item.title)} ${badge(item.status)}</div>
                <div class="s">${escapeHtml(item.groupNo)} · ${escapeHtml(t('workbench.row.frozen', { frozen: item.frozenTotalQty ?? item.totalQuantity, moq: item.moq }))}</div></div>
                <a class="btn small" href="#/group-buys/${item.id}">${escapeHtml(t('workbench.action.publishResult'))}</a>
            </div>`;
        $('#view').innerHTML = `
            <div class="grid cols-5">
                ${stat(t('workbench.stat.pendingInfo'), data.pendingInfo, t('workbench.stat.pendingInfoHint'))}
                ${stat(t('workbench.stat.awaitingQuote'), data.awaitingQuote, t('workbench.stat.awaitingQuoteHint'))}
                ${stat(t('workbench.stat.acceptedPending'), data.acceptedPendingVerification, t('workbench.stat.acceptedPendingHint'))}
                ${stat(t('workbench.stat.groupsDue'), data.groupsDue, t('workbench.stat.groupsDueHint'))}
                ${stat(t('workbench.stat.openExceptions'), data.openExceptions, t('workbench.stat.openExceptionsHint'))}
            </div>
            <div class="grid cols-2">
                <div class="card">
                    <div class="card-head"><div><h3>${escapeHtml(t('workbench.card.pendingInfo.title'))}</h3><div class="sub">${escapeHtml(t('workbench.card.pendingInfo.sub'))}</div></div>
                    <a class="btn small" href="#/demands">${escapeHtml(t('workbench.card.pendingInfo.link'))}</a></div>
                    <div class="list">${data.pendingInfoList.map(demandRow).join('') || `<div class="empty">${escapeHtml(t('common.empty'))}</div>`}</div>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>${escapeHtml(t('workbench.card.awaitingQuote.title'))}</h3><div class="sub">${escapeHtml(t('workbench.card.awaitingQuote.sub'))}</div></div></div>
                    <div class="list">${data.awaitingQuoteList.map(demandRow).join('') || `<div class="empty">${escapeHtml(t('common.empty'))}</div>`}</div>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>${escapeHtml(t('workbench.card.accepted.title'))}</h3><div class="sub">${escapeHtml(t('workbench.card.accepted.sub'))}</div></div>
                    <a class="btn small" href="#/follow-ups">${escapeHtml(t('workbench.card.accepted.link'))}</a></div>
                    <div class="list">${data.acceptedList.map(followRow).join('') || `<div class="empty">${escapeHtml(t('common.empty'))}</div>`}</div>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>${escapeHtml(t('workbench.card.dueGroups.title'))}</h3><div class="sub">${escapeHtml(t('workbench.card.dueGroups.sub'))}</div></div>
                    <a class="btn small" href="#/group-buys">${escapeHtml(t('workbench.card.dueGroups.link'))}</a></div>
                    <div class="list">${data.dueGroups.map(groupRow).join('') || `<div class="empty">${escapeHtml(t('common.empty'))}</div>`}</div>
                </div>
            </div>
            <div class="notice">${escapeHtml(t('workbench.notice', { count: data.activeCustomers }))}</div>
        `;
    }

    /* ---------------- demands ---------------- */

    async function pageDemands() {
        setTitle(t('page.demands.title'), t('page.demands.subtitle'));
        const query = new URLSearchParams();
        if (state.demandStatus) query.set('status', state.demandStatus);
        if (state.demandQuery) query.set('q', state.demandQuery);
        query.set('size', '50');
        const data = await api(`/api/admin/demands?${query}`);
        const options = ['', 'SUBMITTED', 'NEED_INFO', 'PROCESSING', 'QUOTED', 'GROUP_INTENT',
            'INTENT_CONFIRMED', 'FOLLOW_UP', 'COMPLETED', 'CANCELLED', 'CLOSED_LOST']
            .map((value) => `<option value="${value}" ${state.demandStatus === value ? 'selected' : ''}>${value ? escapeHtml(label(value)) : escapeHtml(t('common.allStatus'))}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar">
                    <select id="demand-status">${options}</select>
                    <input id="demand-query" placeholder="${escapeHtml(t('demands.searchPlaceholder'))}" value="${escapeHtml(state.demandQuery)}">
                    <button class="btn" onclick="App.filterDemands()">${escapeHtml(t('common.filter'))}</button>
                    <span class="spacer"></span>
                    <span class="pill">${escapeHtml(t('common.totalCount', { count: data.total }))}</span>
                </div>
                <table>
                    <thead><tr><th>${escapeHtml(t('demands.col.no'))}</th><th>${escapeHtml(t('demands.col.product'))}</th><th>${escapeHtml(t('demands.col.qty'))}</th><th>${escapeHtml(t('demands.col.status'))}</th><th>${escapeHtml(t('demands.col.quote'))}</th><th>${escapeHtml(t('demands.col.updated'))}</th><th></th></tr></thead>
                    <tbody>${data.items.map((item) => `
                        <tr>
                            <td class="mono">${escapeHtml(item.demandNo)}</td>
                            <td>${escapeHtml(item.title || '-')}</td>
                            <td>${escapeHtml(item.quantity || '-')} ${escapeHtml(item.unit || '')}</td>
                            <td>${badge(item.status)}</td>
                            <td>${badge(item.quoteStatus)}</td>
                            <td class="muted">${fmtDate(item.updatedAt)}</td>
                            <td><a class="btn small" href="#/demands/${item.id}">${escapeHtml(t('common.open'))}</a></td>
                        </tr>`).join('') || emptyRow(7, 'demands.empty')}
                    </tbody>
                </table>
            </div>`;
    }

    function filterDemands() {
        state.demandStatus = $('#demand-status').value;
        state.demandQuery = $('#demand-query').value.trim();
        route();
    }

    async function pageDemand(id) {
        const data = await api(`/api/admin/demands/${id}`);
        const demand = data.demand;
        const customer = data.customer;
        const version = demand.currentVersion || {};
        const quote = demand.quote;
        setTitle(t('demand.title', { demandNo: demand.demandNo }), `${customer ? customer.name : ''} · ${customer ? customer.contactName || '' : ''}`);
        const messageRows = demand.messages.map((message) => `
            <div class="list-item">
                <div><div class="t">${escapeHtml(message.authorName)} ${message.internalOnly ? `<span class="badge amber">${escapeHtml(t('demand.message.internal'))}</span>` : ''}</div>
                <div class="s">${escapeHtml(message.content)}</div></div>
                <span class="muted">${fmtDate(message.createdAt, demand.customerTimezone)}</span>
            </div>`).join('') || `<div class="empty">${escapeHtml(t('demand.message.empty'))}</div>`;
        const attachmentLinks = demand.attachments.map((file) => `
            <a href="javascript:void(0)" onclick="App.attachment(${file.id})">${escapeHtml(file.fileName)} · ${Math.round(file.sizeBytes / 1024)}KB</a>`).join(' · ') || `<span class="muted">${escapeHtml(t('common.none'))}</span>`;

        const sourcing = data.sourcing || {};
        const quotePanel = renderQuotePanel(demand, quote);

        $('#view').innerHTML = `
            <div class="flex">
                <a class="btn small" href="#/demands">${escapeHtml(t('common.backList'))}</a>
                <span class="spacer"></span>
                <button class="btn small" onclick="App.requestInfo(${demand.id})">${escapeHtml(t('demand.requestInfo'))}</button>
                <button class="btn small" onclick="App.internalNote(${demand.id})">${escapeHtml(t('demand.internalNote'))}</button>
                <a class="btn small" href="#/group-buys">${escapeHtml(t('nav.groupBuys'))}</a>
            </div>
            <div class="grid cols-2">
                <div class="card">
                    <div class="card-head"><div><h3>${escapeHtml(t('demand.info.title'))}</h3><div class="sub">${escapeHtml(t('demand.info.version', { version: version.versionNo || '-', time: fmtDate(demand.updatedAt, demand.customerTimezone) }))}</div></div>${badge(demand.status)}</div>
                    <dl class="kv">
                        <dt>${escapeHtml(t('demand.field.customer'))}</dt><dd>${escapeHtml(customer ? customer.name : '-')}${customer ? escapeHtml(t('common.paren', { text: customer.code || '' })) : ''}</dd>
                        <dt>${escapeHtml(t('demand.field.contact'))}</dt><dd>${escapeHtml(customer ? customer.contactName || '-' : '-')} · ${escapeHtml(customer ? customer.contactChannel || '' : '')}</dd>
                        <dt>${escapeHtml(t('demand.field.product'))}</dt><dd>${escapeHtml(version.title || '-')}</dd>
                        <dt>${escapeHtml(t('demand.field.spec'))}</dt><dd>${escapeHtml(version.spec || t('common.toBeSupplemented'))}</dd>
                        <dt>${escapeHtml(t('demand.field.qty'))}</dt><dd>${escapeHtml(version.quantity || '-')} ${escapeHtml(version.unit || '')}</dd>
                        <dt>${escapeHtml(t('demand.field.brand'))}</dt><dd>${escapeHtml(version.brand || 'No Brand')}</dd>
                        <dt>${escapeHtml(t('demand.field.destination'))}</dt><dd>${escapeHtml([version.destinationCountry, version.destinationCity, version.destinationDetail].filter(Boolean).join(' / ') || t('common.toBeSupplemented'))}</dd>
                        <dt>${escapeHtml(t('demand.field.shipping'))}</dt><dd>${escapeHtml(shippingLabel(version.shippingMethod))}</dd>
                        <dt>${escapeHtml(t('demand.field.description'))}</dt><dd>${escapeHtml(version.description || '-')}</dd>
                        <dt>${escapeHtml(t('demand.field.attachments'))}</dt><dd>${attachmentLinks}</dd>
                        <dt>${escapeHtml(t('demand.field.source'))}</dt><dd>${escapeHtml(enumLabel('source', demand.source))}</dd>
                    </dl>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>${escapeHtml(t('demand.sourcing.title'))}</h3><div class="sub">${escapeHtml(t('demand.sourcing.sub'))}</div></div></div>
                    <form id="sourcing-form">
                        <div class="form-grid">
                            <label>SKU<input name="skuCode" value="${escapeHtml(sourcing.skuCode || '')}"></label>
                            <label>${escapeHtml(t('demand.sourcing.unit'))}<input name="unit" value="${escapeHtml(sourcing.unit || t('demand.sourcing.defaultUnit'))}" required></label>
                            <label class="full">${escapeHtml(t('demand.sourcing.productName'))}<input name="productName" value="${escapeHtml(sourcing.productName || version.title || '')}" required></label>
                            <label class="full">${escapeHtml(t('demand.sourcing.spec'))}<textarea name="spec">${escapeHtml(sourcing.spec || version.spec || '')}</textarea></label>
                            <label>${escapeHtml(t('demand.sourcing.supplierRef'))}<input name="supplierRef" value="${escapeHtml(sourcing.supplierRef || '')}"></label>
                            <label>${escapeHtml(t('demand.sourcing.moq'))}<input name="moq" type="number" step="1" value="${sourcing.moq || ''}"></label>
                            <label>${escapeHtml(t('demand.sourcing.costAmount'))}<input name="costAmount" type="number" step="0.01" value="${sourcing.costAmount || ''}"></label>
                            <label>${escapeHtml(t('demand.sourcing.costCurrency'))}<input name="costCurrency" value="${escapeHtml(sourcing.costCurrency || 'USD')}"></label>
                            <label>${escapeHtml(t('demand.sourcing.supplyStatus'))}<input name="supplyStatus" value="${escapeHtml(sourcing.supplyStatus || '')}" placeholder="${escapeHtml(t('demand.sourcing.supplyStatusPlaceholder'))}"></label>
                            <label>${escapeHtml(t('demand.sourcing.verifiedAt'))}<input value="${fmtDate(sourcing.verifiedAt)}" disabled></label>
                            <label class="full">${escapeHtml(t('demand.sourcing.note'))}<textarea name="note">${escapeHtml(sourcing.note || '')}</textarea></label>
                        </div>
                        <div class="modal-actions"><button class="btn primary" type="submit">${escapeHtml(t('demand.sourcing.submit'))}</button></div>
                    </form>
                </div>
            </div>
            <div class="card">
                <div class="card-head"><div><h3>${escapeHtml(t('demand.messages.title'))}</h3><div class="sub">${escapeHtml(t('demand.messages.sub'))}</div></div></div>
                <div class="list">${messageRows}</div>
            </div>
            ${quotePanel}
            <div class="card">
                <div class="card-head"><div><h3>${escapeHtml(t('demand.versions.title'))}</h3><div class="sub">${escapeHtml(t('demand.versions.sub'))}</div></div></div>
                <table><thead><tr><th>${escapeHtml(t('demand.versions.col.version'))}</th><th>${escapeHtml(t('demand.versions.col.product'))}</th><th>${escapeHtml(t('demand.versions.col.qty'))}</th><th>${escapeHtml(t('demand.versions.col.destination'))}</th><th>${escapeHtml(t('demand.versions.col.submittedAt'))}</th></tr></thead>
                <tbody>${demand.versions.map((item) => `
                    <tr><td>V${item.versionNo}</td><td>${escapeHtml(item.title)}</td>
                    <td>${escapeHtml(item.quantity)} ${escapeHtml(item.unit)}</td>
                    <td>${escapeHtml([item.destinationCountry, item.destinationCity].filter(Boolean).join(' / ') || '-')}</td>
                    <td class="muted">${fmtDate(item.createdAt, demand.customerTimezone)}</td></tr>`).join('')}
                </tbody></table>
            </div>`;

        $('#sourcing-form').addEventListener('submit', async (event) => {
            event.preventDefault();
            const fd = new FormData(event.target);
            const numberOrNull = (value) => value === '' ? null : Number(value);
            try {
                await api(`/api/admin/demands/${demand.id}/sourcing`, {
                    method: 'PUT',
                    body: {
                        skuCode: fd.get('skuCode'), productName: fd.get('productName'),
                        spec: fd.get('spec'), unit: fd.get('unit'), supplierRef: fd.get('supplierRef'),
                        moq: numberOrNull(fd.get('moq')), costAmount: numberOrNull(fd.get('costAmount')),
                        costCurrency: fd.get('costCurrency'), supplyStatus: fd.get('supplyStatus'),
                        note: fd.get('note')
                    }
                });
                toast(t('demand.sourcing.saved'));
                route();
            } catch (error) {
                toast(error.message, true);
            }
        });
    }

    function renderQuotePanel(demand, quote) {
        if (!quote) {
            return `<div class="card"><div class="card-head"><div><h3>${escapeHtml(t('quote.title'))}</h3><div class="sub">${escapeHtml(t('quote.subtitle'))}</div></div>
                <button class="btn primary" onclick="App.quoteEditor(${demand.id}, null)">${escapeHtml(t('quote.create'))}</button></div>
                <div class="empty">${escapeHtml(t('quote.empty'))}</div></div>`;
        }
        const current = quote.currentVersion;
        const latest = quote.history[0];
        const canEditDraft = latest && latest.status === 'DRAFT';
        const fees = current && current.fees && current.fees.length ? current.fees.map((fee) => `
            <tr><td>${escapeHtml(fee.name)}</td><td>${money(fee.amount, current.currency)}</td>
            <td>${escapeHtml(enumLabel('inclusion', fee.inclusion))}</td>
            <td>${escapeHtml(fee.payer || '-')}</td><td class="muted">${escapeHtml(fee.note || '')}</td></tr>`).join('') : `<tr><td colspan="5" class="muted">${escapeHtml(t('quote.fee.empty'))}</td></tr>`;
        return `<div class="card">
            <div class="card-head">
                <div><h3>${escapeHtml(t('quote.heading', { no: quote.quoteNo }))} ${badge(quote.status)}</h3>
                <div class="sub">${escapeHtml(t('quote.currentVersion', { version: quote.currentVersionNo }))}</div></div>
                <div class="flex">
                    ${latest && quote.status !== 'ACCEPTED' ? `<button class="btn small" onclick="App.quoteEditor(${demand.id}, ${quote.id})">${escapeHtml(latest.status === 'DRAFT' ? t('quote.editDraft') : t('quote.newVersion'))}</button>` : ''}
                    ${canEditDraft ? `<button class="btn small primary" onclick="App.publishQuote(${quote.id})">${escapeHtml(t('quote.publishDraft'))}</button>` : ''}
                    ${quote.status === 'SENT' ? `<button class="btn small danger" onclick="App.withdrawQuote(${quote.id})">${escapeHtml(t('quote.withdraw'))}</button>` : ''}
                </div>
            </div>
            ${current ? `
                <div class="grid cols-2">
                    <dl class="kv">
                        <dt>${escapeHtml(t('quote.field.product'))}</dt><dd>${escapeHtml(current.productName)}</dd>
                        <dt>${escapeHtml(t('quote.field.spec'))}</dt><dd>${escapeHtml(current.spec || '-')}</dd>
                        <dt>${escapeHtml(t('quote.field.qtyUnit'))}</dt><dd>${escapeHtml(current.quantity)} ${escapeHtml(current.unit)}</dd>
                        <dt>${escapeHtml(t('quote.field.unitSubtotal'))}</dt><dd>${money(current.unitPrice, current.currency)} / ${money(current.subtotal, current.currency)}</dd>
                        <dt>${escapeHtml(t('quote.field.feeSummary'))}</dt><dd>${money(current.shippingFee, current.currency)} / ${money(current.taxFee, current.currency)} / ${money(current.serviceFee, current.currency)}</dd>
                        <dt>${escapeHtml(t('quote.field.discountTotal'))}</dt><dd>${money(current.discount, current.currency)} / <b>${money(current.totalAmount, current.currency)}</b></dd>
                        <dt>${escapeHtml(t('quote.field.destination'))}</dt><dd>${escapeHtml(current.destination)}</dd>
                        <dt>${escapeHtml(t('quote.field.validUntil'))}</dt><dd>${fmtDate(current.validUntil, current.validTimezone)}${escapeHtml(t('common.paren', { text: current.validTimezone }))}</dd>
                    </dl>
                    <dl class="kv">
                        <dt>${escapeHtml(t('quote.field.quoteType'))}</dt><dd>${badge(current.quoteType)} ${current.feesVerified ? `<span class="badge green">${escapeHtml(t('quote.badge.feesVerified'))}</span>` : `<span class="badge amber">${escapeHtml(t('quote.badge.feesUnverified'))}</span>`} ${current.hasUnknownCost ? `<span class="badge red">${escapeHtml(t('quote.badge.unknownCost'))}</span>` : ''}</dd>
                        <dt>${escapeHtml(t('quote.field.customerMoq'))}</dt><dd>${escapeHtml(current.customerMoq || t('quote.notSet'))}</dd>
                        <dt>${escapeHtml(t('quote.field.leadTime'))}</dt><dd>${current.leadTimeDays ? escapeHtml(t('quote.leadTimeValue', { days: current.leadTimeDays })) : '-'}</dd>
                        <dt>${escapeHtml(t('quote.field.deliveryTerms'))}</dt><dd>${escapeHtml(current.deliveryTerms || '-')}</dd>
                        <dt>${escapeHtml(t('quote.field.terms'))}</dt><dd>${escapeHtml(current.termsText || '-')}</dd>
                        <dt>${escapeHtml(t('quote.field.publishedAt'))}</dt><dd>${fmtDate(current.publishedAt, current.validTimezone)}</dd>
                    </dl>
                </div>
                <div class="section-title">${escapeHtml(t('quote.fee.title'))}</div>
                <table><thead><tr><th>${escapeHtml(t('quote.fee.col.name'))}</th><th>${escapeHtml(t('quote.fee.col.amount'))}</th><th>${escapeHtml(t('quote.fee.col.inclusion'))}</th><th>${escapeHtml(t('quote.fee.col.payer'))}</th><th>${escapeHtml(t('quote.fee.col.note'))}</th></tr></thead><tbody>${fees}</tbody></table>
            ` : `<div class="empty">${escapeHtml(t('quote.noVersion'))}</div>`}
            <div class="section-title">${escapeHtml(t('quote.versionHistory'))}</div>
            <table><thead><tr><th>${escapeHtml(t('quote.history.col.version'))}</th><th>${escapeHtml(t('quote.history.col.type'))}</th><th>${escapeHtml(t('quote.history.col.total'))}</th><th>${escapeHtml(t('quote.history.col.status'))}</th><th>${escapeHtml(t('quote.history.col.publishedAt'))}</th><th>${escapeHtml(t('quote.history.col.withdrawReason'))}</th></tr></thead>
            <tbody>${quote.history.map((item) => `<tr><td>V${item.versionNo}</td><td>${badge(item.quoteType)}</td>
                <td>${money(item.totalAmount, item.currency)}</td><td>${badge(item.status)}</td>
                <td class="muted">${fmtDate(item.publishedAt, item.validTimezone)}</td>
                <td class="muted">${escapeHtml(item.withdrawReason || '')}</td></tr>`).join('')}</tbody></table>
            ${quote.status === 'ACCEPTED' ? renderShippingStandard(quote) : ''}
        </div>`;
    }

    function renderShippingStandard(quote) {
        const standard = quote.shippingStandard;
        const files = standard && standard.attachments && standard.attachments.length
            ? standard.attachments.map((file) => `
                <a href="javascript:void(0)" onclick="App.attachment(${file.id})">${escapeHtml(file.fileName)} · ${Math.round(file.sizeBytes / 1024)}KB</a>`).join(' · ')
            : `<span class="muted">${escapeHtml(t('common.none'))}</span>`;
        return `<div class="section-title">${escapeHtml(t('shippingStd.title'))}</div>
            ${standard ? `
                <dl class="kv">
                    <dt>${escapeHtml(t('shippingStd.note'))}</dt><dd class="pre">${escapeHtml(standard.note || '-')}</dd>
                    <dt>${escapeHtml(t('shippingStd.attachments'))}</dt><dd>${files}</dd>
                    <dt>${escapeHtml(t('shippingStd.uploadedBy'))}</dt><dd>${escapeHtml(standard.uploadedByName || '-')} · ${fmtDate(standard.updatedAt)}</dd>
                    <dt>${escapeHtml(t('shippingStd.firstUploaded'))}</dt><dd>${fmtDate(standard.uploadedAt)}</dd>
                </dl>` : `<div class="empty">${escapeHtml(t('shippingStd.empty'))}</div>`}
            <div class="flex" style="margin-top:12px">
                <button class="btn small primary" onclick="App.shippingStandardEditor(${quote.id})">${escapeHtml(standard ? t('shippingStd.edit') : t('shippingStd.upload'))}</button>
                <span class="muted">${escapeHtml(t('shippingStd.hint'))}</span>
            </div>`;
    }

    async function shippingStandardEditor(quoteId) {
        const quote = await api(`/api/admin/quotes/${quoteId}`);
        const standard = quote.shippingStandard || {};
        const attachments = standard.attachments || [];
        const keepRows = attachments.map((file) => {
            const fileLabel = `${file.fileName} · ${Math.round(file.sizeBytes / 1024)}KB`;
            return `
            <label class="checkline"><input type="checkbox" name="keep" value="${file.id}" checked>
                ${escapeHtml(t('shippingStd.keep', { file: fileLabel }))}</label>`;
        }).join('');
        openModal({
            title: t('shippingStd.title'),
            subtitle: t('shippingStd.modalSubtitle'),
            wide: true,
            body: `<div class="form-grid">
                <label class="full">${escapeHtml(t('shippingStd.noteLabel'))}
                    <textarea name="note" rows="4" placeholder="${escapeHtml(t('shippingStd.notePlaceholder'))}">${escapeHtml(standard.note || '')}</textarea>
                </label>
                <label class="full">${escapeHtml(t('shippingStd.addFiles'))}
                    <input type="file" name="files" multiple
                           accept="image/jpeg,image/png,image/webp,application/pdf,.docx,.xlsx,.pptx">
                </label>
                <div class="full">
                    <div class="section-title" style="margin-top:4px">${escapeHtml(t('shippingStd.existing'))}</div>
                    ${keepRows || `<div class="muted">${escapeHtml(t('shippingStd.noAttachments'))}</div>`}
                </div>
            </div>`,
            submitText: t('shippingStd.save'),
            onSubmit: async (fd) => {
                const keep = fd.getAll('keep').map((value) => Number(value));
                const files = fd.getAll('files').filter((file) => file && file.size > 0);
                const uploadedIds = [];
                for (const file of files) {
                    const uploaded = await uploadAttachment(file);
                    uploadedIds.push(uploaded.id);
                }
                await api(`/api/admin/quotes/${quoteId}/shipping-standard`, {
                    method: 'PUT',
                    body: { note: fd.get('note'), attachmentIds: keep.concat(uploadedIds) }
                });
                toast(t('shippingStd.saved'));
                closeModal();
                route();
            }
        });
    }

    async function requestInfo(id) {
        openModal({
            title: t('demand.requestInfo.title'),
            subtitle: t('demand.requestInfo.subtitle'),
            body: `<label>${escapeHtml(t('demand.requestInfo.label'))}<textarea name="content" required placeholder="${escapeHtml(t('demand.requestInfo.placeholder'))}"></textarea></label>`,
            submitText: t('demand.requestInfo.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/demands/${id}/request-info`, { method: 'POST', body: { content: fd.get('content') } });
                toast(t('demand.requestInfo.sent'));
                closeModal();
                route();
            }
        });
    }

    async function internalNote(id) {
        openModal({
            title: t('demand.internalNote.title'),
            subtitle: t('demand.internalNote.subtitle'),
            body: `<label>${escapeHtml(t('demand.internalNote.label'))}<textarea name="content" required></textarea></label>`,
            submitText: t('demand.internalNote.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/demands/${id}/notes`, { method: 'POST', body: { content: fd.get('content') } });
                toast(t('demand.internalNote.saved'));
                closeModal();
                route();
            }
        });
    }

    async function quoteEditor(demandId, quoteId) {
        let quote = null;
        if (quoteId) quote = await api(`/api/admin/quotes/${quoteId}`);
        const version = quote && quote.history && quote.history[0] && quote.history[0].status === 'DRAFT'
            ? quote.history[0] : null;
        const v = version || {
            quoteType: 'FORMAL', productName: '', spec: '', quantity: '', unit: t('quote.editor.defaultUnit'), unitPrice: '',
            shippingFee: 0, taxFee: 0, serviceFee: 0, discount: 0, currency: 'USD', customerMoq: '',
            hasUnknownCost: false, feesVerified: false, destination: '', deliveryTerms: '',
            leadTimeDays: 18, validUntil: new Date(Date.now() + 7 * 86400000).toISOString(),
            validTimezone: 'Europe/Istanbul', termsText: t('quote.editor.defaultTerms'), fees: []
        };
        const feeText = (v.fees || []).map((fee) => `${fee.name}|${fee.amount}|${fee.inclusion}|${fee.payer || ''}|${fee.note || ''}`).join('\n');
        openModal({
            title: version ? t('quote.editor.editTitle') : t('quote.editor.newTitle'),
            subtitle: t('quote.editor.subtitle'),
            wide: true,
            body: `
                <div class="form-grid">
                    <label>${escapeHtml(t('quote.editor.quoteType'))}<select name="quoteType"><option value="FORMAL" ${v.quoteType === 'FORMAL' ? 'selected' : ''}>${escapeHtml(t('status.FORMAL'))}</option><option value="BUDGET" ${v.quoteType === 'BUDGET' ? 'selected' : ''}>${escapeHtml(t('status.BUDGET'))}</option></select></label>
                    <label>${escapeHtml(t('quote.editor.currency'))}<input name="currency" value="${escapeHtml(v.currency)}" required></label>
                    <label class="full">${escapeHtml(t('quote.editor.productName'))}<input name="productName" value="${escapeHtml(v.productName)}" required></label>
                    <label class="full">${escapeHtml(t('quote.editor.spec'))}<textarea name="spec">${escapeHtml(v.spec || '')}</textarea></label>
                    <label>${escapeHtml(t('quote.editor.quantity'))}<input name="quantity" type="number" step="0.01" value="${v.quantity}" required></label>
                    <label>${escapeHtml(t('quote.editor.unit'))}<input name="unit" value="${escapeHtml(v.unit)}" required></label>
                    <label>${escapeHtml(t('quote.editor.unitPrice'))}<input name="unitPrice" type="number" step="0.0001" value="${v.unitPrice}" required></label>
                    <label>${escapeHtml(t('quote.editor.customerMoq'))}<input name="customerMoq" type="number" step="1" value="${v.customerMoq || ''}"></label>
                    <label>${escapeHtml(t('quote.editor.shippingFee'))}<input name="shippingFee" type="number" step="0.01" value="${v.shippingFee}" required></label>
                    <label>${escapeHtml(t('quote.editor.taxFee'))}<input name="taxFee" type="number" step="0.01" value="${v.taxFee}" required></label>
                    <label>${escapeHtml(t('quote.editor.serviceFee'))}<input name="serviceFee" type="number" step="0.01" value="${v.serviceFee}" required></label>
                    <label>${escapeHtml(t('quote.editor.discount'))}<input name="discount" type="number" step="0.01" value="${v.discount}" required></label>
                    <label>${escapeHtml(t('quote.editor.leadTimeDays'))}<input name="leadTimeDays" type="number" step="1" value="${v.leadTimeDays || ''}"></label>
                    <label>${escapeHtml(t('quote.editor.validUntil', { tz: v.validTimezone }))}<input name="validUntil" type="datetime-local" value="${toZonedInput(new Date(v.validUntil), v.validTimezone)}" required></label>
                    <label>${escapeHtml(t('quote.editor.validTimezone'))}<input name="validTimezone" value="${escapeHtml(v.validTimezone)}" required></label>
                    <label class="full">${escapeHtml(t('quote.editor.destination'))}<input name="destination" value="${escapeHtml(v.destination)}" required placeholder="${escapeHtml(t('quote.editor.destinationPlaceholder'))}"></label>
                    <label class="full">${escapeHtml(t('quote.editor.deliveryTerms'))}<textarea name="deliveryTerms">${escapeHtml(v.deliveryTerms || '')}</textarea></label>
                    <label class="full">${escapeHtml(t('quote.editor.termsText'))}<textarea name="termsText">${escapeHtml(v.termsText || '')}</textarea></label>
                    <label class="checkline"><input type="checkbox" name="feesVerified" ${v.feesVerified ? 'checked' : ''}> ${escapeHtml(t('quote.editor.feesVerified'))}</label>
                    <label class="checkline"><input type="checkbox" name="hasUnknownCost" ${v.hasUnknownCost ? 'checked' : ''}> ${escapeHtml(t('quote.editor.hasUnknownCost'))}</label>
                    <label class="full">${escapeHtml(t('quote.editor.fees'))}<textarea name="fees" placeholder="${escapeHtml(t('quote.editor.feesPlaceholder'))}">${escapeHtml(feeText)}</textarea></label>
                </div>`,
            submitText: t('quote.editor.saveDraft'),
            onSubmit: async (fd) => {
                const fees = String(fd.get('fees') || '').split('\n').map((line) => line.trim()).filter(Boolean).map((line) => {
                    const [name, amount, inclusion, payer, note] = line.split('|');
                    return { name: name, amount: Number(amount || 0), inclusion: inclusion || 'INCLUDED', payer: payer || '', note: note || '' };
                });
                const body = {
                    quoteType: fd.get('quoteType'), productName: fd.get('productName'), spec: fd.get('spec'),
                    quantity: Number(fd.get('quantity')), unit: fd.get('unit'), unitPrice: Number(fd.get('unitPrice')),
                    shippingFee: Number(fd.get('shippingFee')), taxFee: Number(fd.get('taxFee')),
                    serviceFee: Number(fd.get('serviceFee')), discount: Number(fd.get('discount')),
                    currency: fd.get('currency'), customerMoq: fd.get('customerMoq') ? Number(fd.get('customerMoq')) : null,
                    hasUnknownCost: fd.get('hasUnknownCost') === 'on', feesVerified: fd.get('feesVerified') === 'on',
                    destination: fd.get('destination'), deliveryTerms: fd.get('deliveryTerms'),
                    leadTimeDays: fd.get('leadTimeDays') ? Number(fd.get('leadTimeDays')) : null,
                    validUntil: fromZonedInput(fd.get('validUntil'), fd.get('validTimezone')), validTimezone: fd.get('validTimezone'),
                    termsText: fd.get('termsText'), fees
                };
                if (version) await api(`/api/admin/quotes/${quote.id}`, { method: 'PUT', body });
                else await api(`/api/admin/demands/${demandId}/quotes`, { method: 'POST', body });
                toast(t('quote.editor.saved'));
                closeModal();
                route();
            }
        });
    }

    async function publishQuote(id) {
        if (!confirm(t('quote.publish.confirm'))) return;
        try {
            await api(`/api/admin/quotes/${id}/publish`, { method: 'POST' });
            toast(t('quote.publish.published'));
            route();
        } catch (error) { toast(error.message, true); }
    }

    async function withdrawQuote(id) {
        openModal({
            title: t('quote.withdraw.title'), subtitle: t('quote.withdraw.subtitle'),
            body: `<label>${escapeHtml(t('quote.withdraw.reason'))}<textarea name="reason" required placeholder="${escapeHtml(t('quote.withdraw.reasonPlaceholder'))}"></textarea></label>`,
            submitText: t('quote.withdraw.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/quotes/${id}/withdraw`, { method: 'POST', body: { reason: fd.get('reason') } });
                toast(t('quote.withdraw.withdrawn')); closeModal(); route();
            }
        });
    }

    /* ---------------- products ---------------- */

    async function pageProducts() {
        setTitle(t('page.products.title'), t('page.products.subtitle'));
        const query = new URLSearchParams();
        if (state.productStatus) query.set('status', state.productStatus);
        if (state.productQuery) query.set('q', state.productQuery);
        query.set('size', '100');
        const data = await api(`/api/admin/products?${query}`);
        const options = ['', 'DRAFT', 'PUBLISHED', 'ARCHIVED']
            .map((value) => `<option value="${value}" ${state.productStatus === value ? 'selected' : ''}>${value ? escapeHtml(label(value)) : escapeHtml(t('common.allStatus'))}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar">
                    <select id="product-status">${options}</select>
                    <input id="product-query" placeholder="${escapeHtml(t('products.searchPlaceholder'))}" value="${escapeHtml(state.productQuery)}">
                    <button class="btn" onclick="App.filterProducts()">${escapeHtml(t('common.filter'))}</button>
                    <span class="spacer"></span>
                    <button class="btn primary" onclick="App.productEditor(null)">${escapeHtml(t('products.new'))}</button>
                </div>
                <table>
                    <thead><tr><th></th><th>${escapeHtml(t('products.col.product'))}</th><th>${escapeHtml(t('products.col.categoryBrand'))}</th><th>${escapeHtml(t('products.col.price'))}</th><th>MOQ</th><th>${escapeHtml(t('products.col.status'))}</th><th>${escapeHtml(t('products.col.updated'))}</th><th></th></tr></thead>
                    <tbody>${data.items.map((item) => `
                        <tr>
                            <td>${item.imageUrl
                                ? `<img class="thumb" data-auth-src="${escapeHtml(item.imageUrl)}" alt="">`
                                : '<span class="thumb thumb-empty">RP</span>'}</td>
                            <td><b>${escapeHtml(item.name)}</b><div class="muted">${escapeHtml(item.productNo)}${item.sku ? ' · ' + escapeHtml(item.sku) : ''}</div></td>
                            <td>${escapeHtml(item.category)}<div class="muted">${escapeHtml(item.brand || '-')}</div></td>
                            <td>${money(item.priceAmount, item.currency)}<div class="muted">${escapeHtml(item.unit)}</div></td>
                            <td>${escapeHtml(item.moq)} ${escapeHtml(item.unit)}</td>
                            <td>${badge(item.status)}</td>
                            <td class="muted">${fmtDate(item.updatedAt)}</td>
                            <td class="actions">
                                <button class="btn small" onclick="App.productEditor(${item.id})">${escapeHtml(t('products.edit'))}</button>
                                ${item.status !== 'PUBLISHED' ? `<button class="btn small primary" onclick="App.publishProduct(${item.id})">${escapeHtml(t('products.publish'))}</button>` : ''}
                                ${item.status === 'PUBLISHED' ? `<button class="btn small danger" onclick="App.archiveProduct(${item.id})">${escapeHtml(t('products.archive'))}</button>` : ''}
                            </td>
                        </tr>`).join('') || emptyRow(8, 'products.empty')}
                    </tbody>
                </table>
                <div class="notice" style="margin-top:14px">${escapeHtml(t('products.notice'))}</div>
            </div>`;
        loadAuthImages();
    }

    function shippingLabel(value) {
        if (!value) return t('common.toBeSupplemented');
        const key = 'shipMethod.' + value;
        const translated = t(key);
        return translated === key ? value : translated;
    }

    function filterProducts() {
        state.productStatus = $('#product-status').value;
        state.productQuery = $('#product-query').value.trim();
        route();
    }

    async function productEditor(id) {
        const product = id ? await api(`/api/admin/products/${id}`) : {
            name: '', subtitle: '', description: '', category: t('products.defaults.category'), brand: '', sku: '',
            spec: '', unit: t('products.defaults.unit'), moq: 20, priceAmount: '', currency: 'USD',
            priceNote: t('products.defaults.priceNote'), imageAttachmentId: null, status: 'DRAFT'
        };
        openModal({
            title: id ? t('products.editor.editTitle', { no: product.productNo }) : t('products.editor.newTitle'),
            subtitle: t('products.editor.subtitle'),
            wide: true,
            body: `<div class="form-grid">
                <label class="full">${escapeHtml(t('products.editor.name'))}<input name="name" value="${escapeHtml(product.name)}" required></label>
                <label class="full">${escapeHtml(t('products.editor.subtitleField'))}<input name="subtitle" value="${escapeHtml(product.subtitle || '')}" placeholder="${escapeHtml(t('products.editor.subtitlePlaceholder'))}"></label>
                <label>${escapeHtml(t('products.editor.category'))}<input name="category" value="${escapeHtml(product.category)}" required></label>
                <label>${escapeHtml(t('products.editor.brand'))}<input name="brand" value="${escapeHtml(product.brand || '')}"></label>
                <label>SKU<input name="sku" value="${escapeHtml(product.sku || '')}"></label>
                <label>${escapeHtml(t('products.editor.unit'))}<input name="unit" value="${escapeHtml(product.unit)}" required></label>
                <label>${escapeHtml(t('products.editor.moq'))}<input name="moq" type="number" step="1" value="${product.moq}" required></label>
                <label>${escapeHtml(t('products.editor.price'))}<input name="priceAmount" type="number" step="0.01" value="${product.priceAmount}" required></label>
                <label>${escapeHtml(t('products.editor.currency'))}<input name="currency" value="${escapeHtml(product.currency)}" required></label>
                <label class="full">${escapeHtml(t('products.editor.priceNote'))}<input name="priceNote" value="${escapeHtml(product.priceNote || '')}"></label>
                <label class="full">${escapeHtml(t('products.editor.spec'))}<textarea name="spec" required>${escapeHtml(product.spec || '')}</textarea></label>
                <label class="full">${escapeHtml(t('products.editor.description'))}<textarea name="description">${escapeHtml(product.description || '')}</textarea></label>
                <label class="full">${escapeHtml(t('products.editor.image'))}
                    <input type="file" name="imageFile" accept="image/jpeg,image/png,image/webp">
                </label>
                <div class="full">
                    <img id="product-image-preview" class="product-preview ${product.imageUrl ? '' : 'hidden'}"
                         ${product.imageUrl ? `data-auth-src="${escapeHtml(product.imageUrl)}"` : ''} alt="">
                </div>
            </div>`,
            submitText: id ? t('products.editor.saveChanges') : t('products.editor.saveDraft'),
            onSubmit: async (fd) => {
                let imageAttachmentId = product.imageAttachmentId || null;
                const file = fd.get('imageFile');
                if (file && file.size > 0) {
                    const uploaded = await uploadAttachment(file);
                    imageAttachmentId = uploaded.id;
                }
                const body = {
                    name: fd.get('name'), subtitle: fd.get('subtitle'), description: fd.get('description'),
                    category: fd.get('category'), brand: fd.get('brand'), sku: fd.get('sku'),
                    spec: fd.get('spec'), unit: fd.get('unit'), moq: Number(fd.get('moq')),
                    priceAmount: Number(fd.get('priceAmount')), currency: fd.get('currency'),
                    priceNote: fd.get('priceNote'), imageAttachmentId
                };
                if (id) await api(`/api/admin/products/${id}`, { method: 'PUT', body });
                else await api('/api/admin/products', { method: 'POST', body });
                toast(t('products.saved'));
                closeModal();
                route();
            }
        });
        loadAuthImages();
    }

    async function publishProduct(id) {
        if (!confirm(t('products.publishConfirm'))) return;
        try {
            await api(`/api/admin/products/${id}/publish`, { method: 'POST' });
            toast(t('products.published'));
            route();
        } catch (error) { toast(error.message, true); }
    }

    async function archiveProduct(id) {
        if (!confirm(t('products.archiveConfirm'))) return;
        try {
            await api(`/api/admin/products/${id}/archive`, { method: 'POST' });
            toast(t('products.archived'));
            route();
        } catch (error) { toast(error.message, true); }
    }

    async function uploadAttachment(file) {
        const data = new FormData();
        data.append('file', file);
        const response = await fetch('/api/attachments', {
            method: 'POST',
            headers: { Authorization: `Bearer ${state.token}` },
            body: data
        });
        if (!response.ok) {
            let message = t('error.uploadFailed');
            try { const json = await response.json(); message = json.message || message; } catch (e) { /* ignore */ }
            throw new Error(message);
        }
        return response.json();
    }

    async function loadAuthImages() {
        for (const image of document.querySelectorAll('img[data-auth-src]')) {
            const url = image.dataset.authSrc;
            if (!url) continue;
            try {
                const response = await fetch(url, { headers: { Authorization: `Bearer ${state.token}` } });
                if (!response.ok) continue;
                const blob = await response.blob();
                image.src = URL.createObjectURL(blob);
            } catch (error) {
                // Keep the placeholder if the image cannot be loaded.
            }
        }
    }

    /* ---------------- group buys ---------------- */

    async function pageGroups() {
        setTitle(t('page.groups.title'), t('page.groups.subtitle'));
        const query = new URLSearchParams();
        if (state.groupStatus) query.set('status', state.groupStatus);
        if (state.groupScope) query.set('scope', state.groupScope);
        if (state.groupQuery) query.set('q', state.groupQuery);
        query.set('size', '50');
        const data = await api(`/api/admin/group-buys?${query}`);
        const options = ['', 'DRAFT', 'RECRUITING', 'CLOSED_PENDING_VERIFICATION', 'FORMED', 'FAILED', 'CANCELLED']
            .map((value) => `<option value="${value}" ${state.groupStatus === value ? 'selected' : ''}>${value ? escapeHtml(label(value)) : escapeHtml(t('common.allStatus'))}</option>`).join('');
        const scopeOptions = ['', 'DOMESTIC', 'OVERSEAS']
            .map((value) => `<option value="${value}" ${state.groupScope === value ? 'selected' : ''}>${value ? escapeHtml(scopeLabel(value)) : escapeHtml(t('groups.scopeAll'))}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar">
                    <select id="group-status">${options}</select>
                    <select id="group-scope">${scopeOptions}</select>
                    <input id="group-query" placeholder="${escapeHtml(t('groups.searchPlaceholder'))}" value="${escapeHtml(state.groupQuery)}">
                    <button class="btn" onclick="App.filterGroups()">${escapeHtml(t('common.filter'))}</button>
                    <span class="spacer"></span>
                    <button class="btn primary" onclick="App.groupEditor(null)">${escapeHtml(t('groups.new'))}</button>
                </div>
                <table><thead><tr><th>${escapeHtml(t('groups.col.groupNo'))}</th><th>${escapeHtml(t('groups.col.product'))}</th><th>${escapeHtml(t('groups.col.type'))}</th><th>${escapeHtml(t('groups.col.status'))}</th><th>${escapeHtml(t('groups.col.totalMoq'))}</th><th>${escapeHtml(t('groups.col.price'))}</th><th>${escapeHtml(t('groups.col.deadline'))}</th><th></th></tr></thead>
                <tbody>${data.items.map((item) => `
                    <tr><td class="mono">${escapeHtml(item.groupNo)}</td>
                    <td>${escapeHtml(item.title)}</td><td>${badge(item.scope || 'OVERSEAS')}</td>
                    <td>${badge(item.status)} ${item.procurementPaused ? `<span class="badge red">${escapeHtml(t('groups.pausedBadge'))}</span>` : ''}</td>
                    <td>${item.frozenTotalQty ?? item.totalQuantity} / ${item.moq} ${escapeHtml(item.unit)} ${item.moqReached ? `<span class="badge green">${escapeHtml(t('groups.moqReachedBadge'))}</span>` : ''}</td>
                    <td>${money(item.priceAmount, item.currency)}</td>
                    <td class="muted">${fmtDate(item.deadlineAt, item.deadlineTimezone)}</td>
                    <td><a class="btn small" href="#/group-buys/${item.id}">${escapeHtml(t('groups.manage'))}</a></td></tr>`).join('') || emptyRow(8, 'groups.empty')}
                </tbody></table>
            </div>`;
    }

    function scopeLabel(value) {
        if (value === 'DOMESTIC') return t('status.DOMESTIC');
        if (value === 'OVERSEAS') return t('status.OVERSEAS');
        return value || t('status.OVERSEAS');
    }

    function filterGroups() {
        state.groupStatus = $('#group-status').value;
        state.groupScope = $('#group-scope').value;
        state.groupQuery = $('#group-query').value.trim();
        route();
    }

    async function pageGroup(id) {
        const group = await api(`/api/admin/group-buys/${id}`);
        const groupScope = group.scope || 'OVERSEAS';
        const domestic = groupScope === 'DOMESTIC';
        setTitle(group.title, t('groups.subtitle', { groupNo: group.groupNo, scope: scopeLabel(groupScope), version: group.termsVersion }));
        const participantRows = (group.participants || []).map((item) => `
            <tr><td class="mono">${escapeHtml(item.customerCode || '')}</td><td>${escapeHtml(item.customerName || '')}</td>
            <td class="mono">${escapeHtml(item.demandNo || '')}</td><td>${item.quantity} ${escapeHtml(group.unit)}</td>
            <td>${badge(item.status)}</td><td class="muted">${fmtDate(item.updatedAt, group.deadlineTimezone)}</td>
            <td>${item.status === 'ACTIVE' && (group.status === 'CLOSED_PENDING_VERIFICATION' || group.status === 'FORMED')
                ? `<button class="btn small danger" onclick="App.approveWithdrawal(${group.id}, ${item.id})">${escapeHtml(t('groups.withdraw'))}</button>` : ''}</td></tr>`).join('');
        const actions = group.allowedActions || [];
        $('#view').innerHTML = `
            <div class="flex"><a class="btn small" href="#/group-buys">${escapeHtml(t('common.backList'))}</a><span class="spacer"></span>
                ${actions.includes('EDIT') ? `<button class="btn small" onclick="App.groupEditor(${group.id})">${escapeHtml(t('groups.editDraft'))}</button>` : ''}
                ${actions.includes('PUBLISH') ? `<button class="btn small primary" onclick="App.publishGroup(${group.id})">${escapeHtml(t('groups.publishRecruiting'))}</button>` : ''}
                ${actions.includes('CANCEL') ? `<button class="btn small danger" onclick="App.cancelGroup(${group.id})">${escapeHtml(t('groups.cancel'))}</button>` : ''}
                ${actions.includes('SET_RESULT') ? `<button class="btn small primary" onclick="App.groupResult(${group.id})">${escapeHtml(t('groups.publishResult'))}</button>` : ''}
            </div>
            <div class="grid cols-4">
                <div class="stat"><span>${escapeHtml(t('groups.stat.currentTotal'))}</span><b>${group.totalQuantity} ${escapeHtml(group.unit)}</b><em>${escapeHtml(group.moqReached ? t('groups.stat.moqReached', { moq: group.moq }) : t('groups.stat.moqNotReached', { moq: group.moq }))}</em></div>
                <div class="stat"><span>${escapeHtml(t('groups.stat.participants'))}</span><b>${group.participantCount}</b><em>${escapeHtml(t('groups.stat.participantHint', { min: group.minParticipantQty, step: group.stepQty }))}</em></div>
                <div class="stat"><span>${escapeHtml(t('groups.stat.frozen'))}</span><b>${group.frozenTotalQty ?? '-'}</b><em>${escapeHtml(t('groups.stat.frozenHint'))}</em></div>
                <div class="stat"><span>${escapeHtml(t('groups.stat.effective'))}</span><b>${group.currentEffectiveQty ?? group.totalQuantity}</b><em>${escapeHtml(group.procurementPaused ? t('groups.stat.effectivePaused') : t('groups.stat.effectiveHint'))}</em></div>
            </div>
            ${group.procurementPaused ? `<div class="notice warn">${escapeHtml(t('groups.pausedNotice', { reason: group.pauseReason || '' }))}</div>` : ''}
            <div class="grid cols-2 group-detail-grid">
                <div class="card">
                    <div class="card-head"><div><h3>${escapeHtml(t('groups.fixed.title'))}</h3><div class="sub">${escapeHtml(t('groups.fixed.sub'))}</div></div>${badge(group.status)}</div>
                    <dl class="kv">
                        <dt>${escapeHtml(t('groups.fixed.type'))}</dt><dd>${badge(groupScope)}${domestic ? ` <span class="badge green">${escapeHtml(t('groups.freeShipping'))}</span>` : ''}</dd>
                        <dt>${escapeHtml(t('groups.fixed.skuProduct'))}</dt><dd>${escapeHtml(group.skuCode || '-')} · ${escapeHtml(group.productName)}</dd>
                        <dt>${escapeHtml(t('groups.fixed.spec'))}</dt><dd>${escapeHtml(group.spec || '-')}</dd>
                        <dt>${escapeHtml(t('groups.fixed.unitStep'))}</dt><dd>${escapeHtml(group.unit)} / ${group.stepQty}</dd>
                        <dt>${escapeHtml(t('groups.fixed.moqMin'))}</dt><dd>${group.moq} / ${group.minParticipantQty}</dd>
                        <dt>${escapeHtml(t('groups.fixed.price'))}</dt><dd><b>${money(group.priceAmount, group.currency)}</b> / ${escapeHtml(group.unit)}</dd>
                        <dt>${escapeHtml(t('groups.fixed.priceTerms'))}</dt><dd>${escapeHtml(group.priceTerms || '-')}</dd>
                        <dt>${escapeHtml(t('groups.fixed.destination'))}</dt><dd>${domestic ? escapeHtml(t('groups.destinationDomestic')) : escapeHtml([group.destinationCountry, group.destinationDetail].filter(Boolean).join(' / '))}</dd>
                        <dt>${escapeHtml(t('groups.fixed.shipping'))}</dt><dd>${domestic ? escapeHtml(t('groups.freeShipping')) : money(group.shippingFee ?? 0, group.currency)}</dd>
                        <dt>${escapeHtml(t('groups.fixed.deadline'))}</dt><dd>${fmtDate(group.deadlineAt, group.deadlineTimezone)}${escapeHtml(t('common.paren', { text: group.deadlineTimezone }))}</dd>
                        <dt>${escapeHtml(t('groups.fixed.exitRule'))}</dt><dd>${escapeHtml(group.exitRule || '-')}</dd>
                        <dt>${escapeHtml(t('groups.fixed.failureRule'))}</dt><dd>${escapeHtml(group.failureRule || '-')}</dd>
                        <dt>${escapeHtml(t('groups.fixed.serviceTerms'))}</dt><dd>${escapeHtml(group.serviceTerms || '-')}</dd>
                        <dt>${escapeHtml(t('groups.fixed.result'))}</dt><dd>${badge(group.result)} ${escapeHtml(group.resultReason || '')}</dd>
                    </dl>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>${escapeHtml(t('groups.participants.title'))}</h3><div class="sub">${escapeHtml(t('groups.participants.sub'))}</div></div></div>
                    <table><thead><tr><th>${escapeHtml(t('groups.participants.col.customer'))}</th><th>${escapeHtml(t('groups.participants.col.name'))}</th><th>${escapeHtml(t('groups.participants.col.demand'))}</th><th>${escapeHtml(t('groups.participants.col.qty'))}</th><th>${escapeHtml(t('groups.participants.col.status'))}</th><th>${escapeHtml(t('groups.participants.col.updated'))}</th><th></th></tr></thead>
                    <tbody>${participantRows || emptyRow(7, 'groups.participants.empty')}</tbody></table>
                </div>
            </div>`;
    }

    async function groupEditor(id) {
        let group = null;
        if (id) group = await api(`/api/admin/group-buys/${id}`);
        const g = group || {
            scope: 'OVERSEAS',
            title: '', skuCode: '', productName: '', spec: '', unit: t('groups.defaults.unit'), stepQty: 20, moq: 100,
            minParticipantQty: 20, priceAmount: '', currency: 'USD', priceTerms: t('groups.defaults.priceTerms'),
            destinationCountry: 'TR', destinationDetail: 'Istanbul', shippingFee: 0,
            deadlineAt: new Date(Date.now() + 7 * 86400000).toISOString(),
            deadlineTimezone: 'Europe/Istanbul', exitRule: t('groups.defaults.exitRule'),
            failureRule: t('groups.defaults.failureRule'),
            serviceTerms: t('groups.defaults.serviceTerms')
        };
        const initialDomestic = g.scope === 'DOMESTIC';
        openModal({
            title: id ? t('groups.editor.editTitle') : t('groups.editor.newTitle'),
            subtitle: t('groups.editor.subtitle'),
            wide: true,
            body: `<div class="form-grid">
                <div class="full">
                    <span class="field-label">${escapeHtml(t('groups.editor.scope'))}</span>
                    <div class="scope-options">
                        <label class="checkline"><input type="radio" name="scope" value="DOMESTIC" ${initialDomestic ? 'checked' : ''}> ${escapeHtml(t('status.DOMESTIC'))}</label>
                        <label class="checkline"><input type="radio" name="scope" value="OVERSEAS" ${initialDomestic ? '' : 'checked'}> ${escapeHtml(t('status.OVERSEAS'))}</label>
                    </div>
                </div>
                <label class="full">${escapeHtml(t('groups.editor.title'))}<input name="title" value="${escapeHtml(g.title)}" required></label>
                <label>${escapeHtml(t('groups.editor.sku'))}<input name="skuCode" value="${escapeHtml(g.skuCode || '')}"></label>
                <label>${escapeHtml(t('groups.editor.productName'))}<input name="productName" value="${escapeHtml(g.productName)}" required></label>
                <label class="full">${escapeHtml(t('groups.editor.spec'))}<textarea name="spec">${escapeHtml(g.spec || '')}</textarea></label>
                <label>${escapeHtml(t('groups.editor.unit'))}<input name="unit" value="${escapeHtml(g.unit)}" required></label>
                <label>${escapeHtml(t('groups.editor.stepQty'))}<input name="stepQty" type="number" step="1" value="${g.stepQty}" required></label>
                <label>${escapeHtml(t('groups.editor.moq'))}<input name="moq" type="number" step="1" value="${g.moq}" required></label>
                <label>${escapeHtml(t('groups.editor.minParticipantQty'))}<input name="minParticipantQty" type="number" step="1" value="${g.minParticipantQty}" required></label>
                <label>${escapeHtml(t('groups.editor.priceAmount'))}<input name="priceAmount" type="number" step="0.01" value="${g.priceAmount}" required></label>
                <label>${escapeHtml(t('groups.editor.currency'))}<input name="currency" value="${escapeHtml(g.currency)}" required></label>
                <label class="full">${escapeHtml(t('groups.editor.priceTerms'))}<textarea name="priceTerms">${escapeHtml(g.priceTerms || '')}</textarea></label>
                <label>${escapeHtml(t('groups.editor.destinationCountry'))}<input name="destinationCountry" value="${escapeHtml(initialDomestic ? 'CN' : g.destinationCountry)}" required></label>
                <label data-scope="overseas">${escapeHtml(t('groups.editor.destinationDetail'))}<input name="destinationDetail" value="${escapeHtml(g.destinationDetail || '')}"></label>
                <label data-scope="overseas">${escapeHtml(t('groups.editor.shippingFee', { currency: g.currency }))}<input name="shippingFee" type="number" step="0.01" min="0" value="${Number(g.shippingFee || 0)}"></label>
                <div class="full scope-note" data-scope="domestic">${escapeHtml(t('groups.editor.domesticNote'))}</div>
                <label>${escapeHtml(t('groups.editor.deadlineAt', { tz: g.deadlineTimezone }))}<input name="deadlineAt" type="datetime-local" value="${toZonedInput(new Date(g.deadlineAt), g.deadlineTimezone)}" required></label>
                <label>${escapeHtml(t('groups.editor.deadlineTimezone'))}<input name="deadlineTimezone" value="${escapeHtml(g.deadlineTimezone)}" required></label>
                <label class="full">${escapeHtml(t('groups.editor.exitRule'))}<textarea name="exitRule">${escapeHtml(g.exitRule || '')}</textarea></label>
                <label class="full">${escapeHtml(t('groups.editor.failureRule'))}<textarea name="failureRule">${escapeHtml(g.failureRule || '')}</textarea></label>
                <label class="full">${escapeHtml(t('groups.editor.serviceTerms'))}<textarea name="serviceTerms">${escapeHtml(g.serviceTerms || '')}</textarea></label>
            </div>`,
            submitText: id ? t('groups.editor.saveTerms') : t('groups.editor.createDraft'),
            onSubmit: async (fd) => {
                const scope = fd.get('scope') === 'DOMESTIC' ? 'DOMESTIC' : 'OVERSEAS';
                const domestic = scope === 'DOMESTIC';
                const body = {
                    title: fd.get('title'), skuCode: fd.get('skuCode'), productName: fd.get('productName'),
                    spec: fd.get('spec'), unit: fd.get('unit'), stepQty: Number(fd.get('stepQty')),
                    moq: Number(fd.get('moq')), minParticipantQty: Number(fd.get('minParticipantQty')),
                    priceAmount: Number(fd.get('priceAmount')), currency: fd.get('currency'),
                    priceTerms: fd.get('priceTerms'), scope,
                    destinationCountry: domestic ? 'CN' : fd.get('destinationCountry'),
                    destinationDetail: domestic ? null : (fd.get('destinationDetail') || null),
                    shippingFee: domestic ? 0 : Number(fd.get('shippingFee') || 0),
                    deadlineAt: fromZonedInput(fd.get('deadlineAt'), fd.get('deadlineTimezone')),
                    deadlineTimezone: fd.get('deadlineTimezone'), exitRule: fd.get('exitRule'),
                    failureRule: fd.get('failureRule'), serviceTerms: fd.get('serviceTerms')
                };
                const saved = id
                    ? await api(`/api/admin/group-buys/${id}`, { method: 'PUT', body })
                    : await api('/api/admin/group-buys', { method: 'POST', body });
                toast(t('groups.saved'));
                closeModal();
                location.hash = `#/group-buys/${saved.id}`;
                if (location.hash === `#/group-buys/${saved.id}`) route();
            }
        });
        const form = $('#modal-form');
        if (!form) return;
        let overseasCountry = initialDomestic ? 'TR' : (g.destinationCountry || 'TR');
        let overseasDetail = g.destinationDetail || '';
        let overseasFee = Number(g.shippingFee || 0);
        const countryInput = form.querySelector('input[name="destinationCountry"]');
        const detailInput = form.querySelector('input[name="destinationDetail"]');
        const feeInput = form.querySelector('input[name="shippingFee"]');
        const syncScope = () => {
            const scope = form.querySelector('input[name="scope"]:checked').value;
            const domestic = scope === 'DOMESTIC';
            form.querySelectorAll('[data-scope="overseas"]').forEach((el) => {
                el.style.display = domestic ? 'none' : '';
                el.querySelectorAll('input, textarea, select').forEach((input) => { input.disabled = domestic; });
            });
            form.querySelectorAll('[data-scope="domestic"]').forEach((el) => {
                el.style.display = domestic ? '' : 'none';
            });
            countryInput.readOnly = domestic;
            if (domestic) {
                countryInput.value = 'CN';
            } else {
                countryInput.value = overseasCountry;
                detailInput.value = overseasDetail;
                feeInput.value = overseasFee;
            }
        };
        countryInput.addEventListener('input', () => {
            if (!countryInput.readOnly) overseasCountry = countryInput.value;
        });
        detailInput.addEventListener('input', () => { overseasDetail = detailInput.value; });
        feeInput.addEventListener('input', () => { overseasFee = feeInput.value; });
        form.querySelectorAll('input[name="scope"]').forEach((radio) => radio.addEventListener('change', syncScope));
        syncScope();
    }

    async function publishGroup(id) {
        if (!confirm(t('groups.publishConfirm'))) return;
        try { await api(`/api/admin/group-buys/${id}/publish`, { method: 'POST' }); toast(t('groups.published')); route(); }
        catch (error) { toast(error.message, true); }
    }

    async function cancelGroup(id) {
        openModal({
            title: t('groups.cancel.title'), subtitle: t('groups.cancel.subtitle'),
            body: `<label>${escapeHtml(t('groups.cancel.reason'))}<textarea name="reason" required></textarea></label>`,
            submitText: t('groups.cancel.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/group-buys/${id}/cancel`, { method: 'POST', body: { reason: fd.get('reason') } });
                toast(t('groups.cancelled')); closeModal(); route();
            }
        });
    }

    async function groupResult(id) {
        openModal({
            title: t('groups.result.title'), subtitle: t('groups.result.subtitle'),
            body: `<div class="form-grid">
                <label>${escapeHtml(t('groups.result.label'))}<select name="formed"><option value="true">${escapeHtml(t('groups.result.formed'))}</option><option value="false">${escapeHtml(t('groups.result.failed'))}</option></select></label>
                <label class="full">${escapeHtml(t('groups.result.reason'))}<textarea name="reason" required placeholder="${escapeHtml(t('groups.result.reasonPlaceholder'))}"></textarea></label>
            </div>`,
            submitText: t('groups.result.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/group-buys/${id}/result`, {
                    method: 'POST', body: { formed: fd.get('formed') === 'true', reason: fd.get('reason') }
                });
                toast(t('groups.result.published')); closeModal(); route();
            }
        });
    }

    async function approveWithdrawal(groupId, participationId) {
        openModal({
            title: t('groups.withdraw.title'), subtitle: t('groups.withdraw.subtitle'),
            body: `<div class="form-grid">
                <label>${escapeHtml(t('groups.withdraw.quantity'))}<input name="quantity" type="number" step="1" placeholder="${escapeHtml(t('groups.withdraw.quantityPlaceholder'))}"></label>
                <label class="full">${escapeHtml(t('groups.withdraw.reason'))}<textarea name="reason" required></textarea></label>
            </div>`,
            submitText: t('groups.withdraw.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/group-buys/${groupId}/participations/${participationId}/approve-withdrawal`, {
                    method: 'POST', body: {
                        reason: fd.get('reason'),
                        quantity: fd.get('quantity') ? Number(fd.get('quantity')) : null
                    }
                });
                toast(t('groups.withdraw.recorded')); closeModal(); route();
            }
        });
    }

    /* ---------------- follow-ups ---------------- */

    async function pageFollowUps() {
        setTitle(t('page.followUps.title'), t('page.followUps.subtitle'));
        const query = new URLSearchParams();
        if (state.followStage) query.set('stage', state.followStage);
        query.set('size', '50');
        const data = await api(`/api/admin/follow-ups?${query}`);
        const options = ['', 'PENDING_VERIFICATION', 'PROCUREMENT', 'QC', 'SHIPPING', 'DELIVERED', 'CLOSED', 'CANCELLED']
            .map((value) => `<option value="${value}" ${state.followStage === value ? 'selected' : ''}>${value ? escapeHtml(label(value)) : escapeHtml(t('followUps.allStages'))}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar"><select id="follow-stage">${options}</select>
                <button class="btn" onclick="App.filterFollowUps()">${escapeHtml(t('common.filter'))}</button><span class="spacer"></span><span class="pill">${escapeHtml(t('common.totalCount', { count: data.total }))}</span></div>
                <table><thead><tr><th>${escapeHtml(t('followUps.col.orderNo'))}</th><th>${escapeHtml(t('followUps.col.customer'))}</th><th>${escapeHtml(t('followUps.col.product'))}</th><th>${escapeHtml(t('followUps.col.qty'))}</th><th>${escapeHtml(t('followUps.col.stage'))}</th><th>${escapeHtml(t('followUps.col.conditions'))}</th><th>${escapeHtml(t('followUps.col.updated'))}</th><th></th></tr></thead>
                <tbody>${data.items.map((item) => `
                    <tr><td class="mono">${escapeHtml(item.orderNo)}</td><td>${escapeHtml(item.customerName || '')}</td>
                    <td>${escapeHtml(item.productName || '')}</td><td>${item.quantity} ${escapeHtml(item.unit || '')}</td>
                    <td>${badge(item.stage)}</td>
                    <td>${item.procurementBlocked ? `<span class="badge amber">${escapeHtml(t('followUps.blocked'))}</span>` : `<span class="badge green">${escapeHtml(t('followUps.ready'))}</span>`}${item.qcBlocked ? ` <span class="badge red">${escapeHtml(t('followUps.qcBlocked'))}</span>` : ''}</td>
                    <td class="muted">${fmtDate(item.updatedAt)}</td>
                    <td><a class="btn small" href="#/follow-ups/${item.id}">${escapeHtml(t('common.open'))}</a></td></tr>`).join('') || emptyRow(8, 'followUps.empty')}
                </tbody></table>
            </div>`;
    }

    function filterFollowUps() { state.followStage = $('#follow-stage').value; route(); }

    async function pageFollowUp(id) {
        const order = await api(`/api/admin/follow-ups/${id}`);
        setTitle(t('followUp.title', { orderNo: order.orderNo }), `${order.customerName || ''} · ${order.productName || ''}`);
        const actions = order.allowedActions || [];
        const eventRows = order.events.map((event) => `
            <div class="timeline-item"><div class="timeline-dot"></div><div class="timeline-body">
                <b>${escapeHtml(label(event.toStage || event.action))}</b>
                <p>${escapeHtml(event.note || event.action)}</p>
                <span>${escapeHtml(event.operatorName)} · ${fmtDate(event.createdAt, order.customerTimezone)}</span>
            </div></div>`).join('') || `<div class="empty">${escapeHtml(t('followUp.emptyEvents'))}</div>`;
        const exceptionRows = order.exceptions.map((item) => `
            <div class="list-item"><div><div class="t">${escapeHtml(item.caseNo)} ${badge(item.status)}</div>
            <div class="s">${escapeHtml(item.description)}</div></div>
            <a class="btn small" href="#/exceptions">${escapeHtml(t('common.process'))}</a></div>`).join('') || `<div class="empty">${escapeHtml(t('followUp.emptyExceptions'))}</div>`;
        const flag = (value) => value ? `<span class="badge green">${escapeHtml(t('common.yes'))}</span>` : `<span class="badge amber">${escapeHtml(t('common.no'))}</span>`;
        $('#view').innerHTML = `
            <div class="flex"><a class="btn small" href="#/follow-ups">${escapeHtml(t('common.back'))}</a><span class="spacer"></span>
                ${actions.includes('EDIT_RELEASE') ? `<button class="btn small" onclick="App.releaseEditor(${order.id})">${escapeHtml(t('followUp.action.release'))}</button>` : ''}
                ${actions.includes('START_PROCUREMENT') ? `<button class="btn small primary" onclick="App.startProcurement(${order.id})">${escapeHtml(t('followUp.action.startProcurement'))}</button>` : ''}
                ${actions.includes('RECORD_QC') ? `<button class="btn small primary" onclick="App.qcEditor(${order.id})">${escapeHtml(t('followUp.action.recordQc'))}</button>` : ''}
                ${actions.includes('SHIP') ? `<button class="btn small primary" onclick="App.shipEditor(${order.id})">${escapeHtml(t('followUp.action.ship'))}</button>` : ''}
                ${actions.includes('DELIVER') ? `<button class="btn small" onclick="App.deliverOrder(${order.id})">${escapeHtml(t('followUp.action.deliver'))}</button>` : ''}
                ${actions.includes('CLOSE') ? `<button class="btn small" onclick="App.closeOrder(${order.id})">${escapeHtml(t('followUp.action.close'))}</button>` : ''}
                ${actions.includes('CANCEL') ? `<button class="btn small danger" onclick="App.cancelOrder(${order.id})">${escapeHtml(t('followUp.action.cancel'))}</button>` : ''}
                ${actions.includes('ADD_EXCEPTION') ? `<button class="btn small" onclick="App.exceptionEditor(${order.id})">${escapeHtml(t('followUp.action.exception'))}</button>` : ''}
            </div>
            <div class="grid cols-2">
                <div class="card">
                    <div class="card-head"><div><h3>${escapeHtml(t('followUp.snapshot.title'))}</h3><div class="sub">${escapeHtml(t('followUp.snapshot.sub'))}</div></div>${badge(order.stage)}</div>
                    <dl class="kv">
                        <dt>${escapeHtml(t('followUp.field.customer'))}</dt><dd>${escapeHtml(order.customerName || '')}</dd>
                        <dt>${escapeHtml(t('followUp.field.product'))}</dt><dd>${escapeHtml(order.productName || '')}</dd>
                        <dt>${escapeHtml(t('followUp.field.spec'))}</dt><dd>${escapeHtml(order.spec || '-')}</dd>
                        <dt>${escapeHtml(t('followUp.field.qty'))}</dt><dd>${order.quantity} ${escapeHtml(order.unit || '')}</dd>
                        <dt>${escapeHtml(t('followUp.field.amount'))}</dt><dd>${money(order.totalAmount, order.currency)}</dd>
                        <dt>${escapeHtml(t('followUp.field.source'))}</dt><dd>${escapeHtml(enumLabel('followSource', order.sourceType))} ${escapeHtml(order.groupNo || '')}</dd>
                        <dt>${escapeHtml(t('followUp.field.demandNo'))}</dt><dd class="mono">${escapeHtml(order.demandNo || '')}</dd>
                        <dt>${escapeHtml(t('followUp.field.createdAt'))}</dt><dd>${fmtDate(order.createdAt, order.customerTimezone)}</dd>
                        <dt>${escapeHtml(t('followUp.field.tracking'))}</dt><dd>${escapeHtml(order.carrier || '-')} ${escapeHtml(order.trackingNo || '')}</dd>
                        <dt>${escapeHtml(t('followUp.field.deliveredAt'))}</dt><dd>${fmtDate(order.deliveredAt, order.customerTimezone)}</dd>
                    </dl>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>${escapeHtml(t('followUp.release.title'))}</h3><div class="sub">${escapeHtml(t('followUp.release.sub'))}</div></div></div>
                    <dl class="kv">
                        <dt>${escapeHtml(t('followUp.release.policy'))}</dt><dd>${order.procurementPolicyOk ? `<span class="badge green">${escapeHtml(t('followUp.release.confirmed'))}</span>` : `<span class="badge amber">${escapeHtml(t('followUp.release.unconfirmed'))}</span>`}</dd>
                        <dt>${escapeHtml(t('followUp.release.paymentVerified'))}</dt><dd>${flag(order.paymentVerified)}</dd>
                        <dt>${escapeHtml(t('followUp.release.goodsLocked'))}</dt><dd>${flag(order.goodsLocked)}</dd>
                        <dt>${escapeHtml(t('followUp.release.procurementReleased'))}</dt><dd>${flag(order.procurementReleased)}</dd>
                        <dt>${escapeHtml(t('followUp.release.qcResult'))}</dt><dd>${badge(order.qcResult, 'qc')} ${escapeHtml(order.qcNote || '')}</dd>
                        <dt>${escapeHtml(t('followUp.release.qcAt'))}</dt><dd>${fmtDate(order.qcCheckedAt, order.customerTimezone)}</dd>
                        <dt>${escapeHtml(t('followUp.release.shippedAt'))}</dt><dd>${fmtDate(order.shippedAt, order.customerTimezone)}</dd>
                        <dt>${escapeHtml(t('followUp.release.closedAt'))}</dt><dd>${fmtDate(order.closedAt, order.customerTimezone)}</dd>
                    </dl>
                    ${order.snapshotJson ? `<div class="section-title">${escapeHtml(t('followUp.release.snapshotRaw'))}</div><pre class="mono pre" style="max-height:180px;overflow:auto;background:#fafbfe;padding:10px;border-radius:8px">${escapeHtml(order.snapshotJson)}</pre>` : ''}
                </div>
            </div>
            <div class="grid cols-2">
                <div class="card"><div class="card-head"><div><h3>${escapeHtml(t('followUp.events.title'))}</h3></div></div><div class="timeline">${eventRows}</div></div>
                <div class="card"><div class="card-head"><div><h3>${escapeHtml(t('followUp.exceptions.title'))}</h3></div></div><div class="list">${exceptionRows}</div></div>
            </div>`;
    }

    function releaseEditor(id) {
        openModal({
            title: t('followUp.releaseEditor.title'), subtitle: t('followUp.releaseEditor.subtitle'),
            body: `<div class="form-grid">
                <label class="checkline"><input type="checkbox" name="paymentVerified"> ${escapeHtml(t('followUp.releaseEditor.paymentVerified'))}</label>
                <label class="checkline"><input type="checkbox" name="goodsLocked"> ${escapeHtml(t('followUp.releaseEditor.goodsLocked'))}</label>
                <label class="checkline"><input type="checkbox" name="procurementReleased"> ${escapeHtml(t('followUp.releaseEditor.procurementReleased'))}</label>
                <label class="full">${escapeHtml(t('followUp.releaseEditor.note'))}<textarea name="note"></textarea></label>
            </div>`,
            submitText: t('common.save'),
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/release`, {
                    method: 'POST', body: {
                        paymentVerified: fd.get('paymentVerified') === 'on',
                        goodsLocked: fd.get('goodsLocked') === 'on',
                        procurementReleased: fd.get('procurementReleased') === 'on',
                        note: fd.get('note')
                    }
                });
                toast(t('followUp.releaseEditor.saved')); closeModal(); route();
            }
        });
    }

    async function startProcurement(id) {
        const note = prompt(t('followUp.startProcurement.prompt'));
        if (note === null) return;
        try {
            await api(`/api/admin/follow-ups/${id}/start-procurement`, { method: 'POST', body: { note } });
            toast(t('followUp.startProcurement.started')); route();
        } catch (error) { toast(error.message, true); }
    }

    function qcEditor(id) {
        openModal({
            title: t('followUp.qcEditor.title'), subtitle: t('followUp.qcEditor.subtitle'),
            body: `<div class="form-grid">
                <label>${escapeHtml(t('followUp.qcEditor.result'))}<select name="result"><option value="PASS">${escapeHtml(t('qc.PASS'))}</option><option value="FAIL">${escapeHtml(t('qc.FAIL'))}</option></select></label>
                <label class="full">${escapeHtml(t('followUp.releaseEditor.note'))}<textarea name="note" placeholder="${escapeHtml(t('followUp.qcEditor.notePlaceholder'))}"></textarea></label>
            </div>`,
            submitText: t('followUp.qcEditor.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/qc`, {
                    method: 'POST', body: { result: fd.get('result'), note: fd.get('note') }
                });
                toast(t('followUp.qcEditor.saved')); closeModal(); route();
            }
        });
    }

    function shipEditor(id) {
        openModal({
            title: t('followUp.shipEditor.title'), subtitle: t('followUp.shipEditor.subtitle'),
            body: `<div class="form-grid">
                <label>${escapeHtml(t('followUp.shipEditor.carrier'))}<input name="carrier" required placeholder="${escapeHtml(t('followUp.shipEditor.carrierPlaceholder'))}"></label>
                <label>${escapeHtml(t('followUp.shipEditor.trackingNo'))}<input name="trackingNo" required></label>
                <label>${escapeHtml(t('followUp.shipEditor.shippedAt'))}<input name="shippedAt" type="datetime-local" value="${toLocalInput(new Date())}"></label>
                <label class="full">${escapeHtml(t('followUp.shipEditor.note'))}<textarea name="note"></textarea></label>
            </div>`,
            submitText: t('followUp.shipEditor.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/ship`, {
                    method: 'POST', body: {
                        carrier: fd.get('carrier'), trackingNo: fd.get('trackingNo'),
                        shippedAt: fromLocalInput(fd.get('shippedAt')), note: fd.get('note')
                    }
                });
                toast(t('followUp.shipEditor.saved')); closeModal(); route();
            }
        });
    }

    function deliverOrder(id) {
        openModal({
            title: t('followUp.deliver.title'), subtitle: t('followUp.deliver.subtitle'),
            body: `<label>${escapeHtml(t('followUp.deliver.note'))}<textarea name="note"></textarea></label>`,
            submitText: t('followUp.deliver.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/deliver`, { method: 'POST', body: { note: fd.get('note') } });
                toast(t('followUp.deliver.saved')); closeModal(); route();
            }
        });
    }

    function closeOrder(id) {
        openModal({
            title: t('followUp.close.title'), subtitle: t('followUp.close.subtitle'),
            body: `<label>${escapeHtml(t('followUp.close.note'))}<textarea name="note"></textarea></label>`,
            submitText: t('followUp.close.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/close`, { method: 'POST', body: { note: fd.get('note') } });
                toast(t('followUp.close.saved')); closeModal(); route();
            }
        });
    }

    function cancelOrder(id) {
        openModal({
            title: t('followUp.cancel.title'), subtitle: t('followUp.cancel.subtitle'),
            body: `<label>${escapeHtml(t('followUp.cancel.reason'))}<textarea name="reason" required></textarea></label>`,
            submitText: t('followUp.cancel.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/cancel`, { method: 'POST', body: { reason: fd.get('reason') } });
                toast(t('followUp.cancel.saved')); closeModal(); route();
            }
        });
    }

    async function exceptionEditor(followUpId) {
        openModal({
            title: t('followUp.exception.title'), subtitle: t('followUp.exception.subtitle'),
            body: `<div class="form-grid">
                <label>${escapeHtml(t('followUp.exception.type'))}<select name="type">
                    <option value="OUT_OF_STOCK">${escapeHtml(t('exceptionType.OUT_OF_STOCK'))}</option><option value="SPEC_CHANGE">${escapeHtml(t('exceptionType.SPEC_CHANGE'))}</option>
                    <option value="PRICE_DISPUTE">${escapeHtml(t('exceptionType.PRICE_DISPUTE'))}</option><option value="LOGISTICS_DELAY">${escapeHtml(t('exceptionType.LOGISTICS_DELAY'))}</option>
                    <option value="QUALITY_ISSUE">${escapeHtml(t('exceptionType.QUALITY_ISSUE'))}</option><option value="CANCELLATION">${escapeHtml(t('exceptionType.CANCELLATION'))}</option>
                    <option value="OTHER">${escapeHtml(t('exceptionType.OTHER'))}</option></select></label>
                <label class="full">${escapeHtml(t('followUp.exception.description'))}<textarea name="description" required></textarea></label>
            </div>`,
            submitText: t('followUp.exception.submit'),
            onSubmit: async (fd) => {
                await api('/api/admin/exceptions', {
                    method: 'POST', body: { type: fd.get('type'), description: fd.get('description'), followUpId }
                });
                toast(t('followUp.exception.saved')); closeModal(); route();
            }
        });
    }

    /* ---------------- exceptions ---------------- */

    async function pageExceptions() {
        setTitle(t('page.exceptions.title'), t('page.exceptions.subtitle'));
        const query = new URLSearchParams();
        if (state.exceptionStatus) query.set('status', state.exceptionStatus);
        query.set('size', '50');
        const data = await api(`/api/admin/exceptions?${query}`);
        const options = ['', 'OPEN', 'IN_PROGRESS', 'RESOLVED']
            .map((value) => `<option value="${value}" ${state.exceptionStatus === value ? 'selected' : ''}>${value ? escapeHtml(label(value)) : escapeHtml(t('common.allStatus'))}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar"><select id="exception-status">${options}</select>
                <button class="btn" onclick="App.filterExceptions()">${escapeHtml(t('common.filter'))}</button><span class="spacer"></span>
                <span class="pill">${escapeHtml(t('common.totalCount', { count: data.total }))}</span></div>
                <table><thead><tr><th>${escapeHtml(t('exceptions.col.no'))}</th><th>${escapeHtml(t('exceptions.col.type'))}</th><th>${escapeHtml(t('exceptions.col.customer'))}</th><th>${escapeHtml(t('exceptions.col.description'))}</th><th>${escapeHtml(t('exceptions.col.status'))}</th><th>${escapeHtml(t('exceptions.col.decision'))}</th><th>${escapeHtml(t('exceptions.col.created'))}</th><th></th></tr></thead>
                <tbody>${data.items.map((item) => `
                    <tr><td class="mono">${escapeHtml(item.caseNo)}</td><td>${escapeHtml(enumLabel('exceptionType', item.type))}</td>
                    <td>${escapeHtml(item.customerName || '')}</td><td>${escapeHtml(item.description)}</td>
                    <td>${badge(item.status)}</td><td>${badge(item.customerDecision, 'decision')}</td>
                    <td class="muted">${fmtDate(item.createdAt)}</td>
                    <td><button class="btn small" onclick="App.exceptionDetail(${item.id})">${escapeHtml(t('common.process'))}</button></td></tr>`).join('') || emptyRow(8, 'exceptions.empty')}
                </tbody></table>
            </div>`;
    }

    function filterExceptions() { state.exceptionStatus = $('#exception-status').value; route(); }

    async function exceptionDetail(id) {
        const item = await api(`/api/admin/exceptions/${id}`);
        openModal({
            title: t('exception.title', { caseNo: item.caseNo }),
            subtitle: t('exception.subtitle', { customer: item.customerName || '', type: enumLabel('exceptionType', item.type), status: label(item.status) }),
            wide: true,
            body: `
                <div class="notice ${item.status === 'RESOLVED' ? '' : 'warn'}">${escapeHtml(item.description)}</div>
                <div class="grid cols-2" style="margin-top:16px">
                    <dl class="kv"><dt>${escapeHtml(t('exception.customerDecision'))}</dt><dd>${badge(item.customerDecision, 'decision')}</dd>
                    <dt>${escapeHtml(t('exception.customerFeedback'))}</dt><dd>${escapeHtml(item.customerFeedback || '-')}</dd>
                    <dt>${escapeHtml(t('exception.demandNo'))}</dt><dd class="mono">${escapeHtml(item.demandNo || '-')}</dd>
                    <dt>${escapeHtml(t('exception.owner'))}</dt><dd>${escapeHtml(item.ownerName || '-')}</dd></dl>
                    <dl class="kv"><dt>${escapeHtml(t('exception.proposedSolution'))}</dt><dd>${escapeHtml(item.proposedSolution || '-')}</dd>
                    <dt>${escapeHtml(t('exception.changedTerms'))}</dt><dd>${item.solutionChangedTerms ? `<span class="badge amber">${escapeHtml(t('exception.changedTermsYes'))}</span>` : escapeHtml(t('common.no'))}</dd>
                    <dt>${escapeHtml(t('exception.resolution'))}</dt><dd>${escapeHtml(item.resolution || '-')}</dd>
                    <dt>${escapeHtml(t('exception.resolvedAt'))}</dt><dd>${fmtDate(item.resolvedAt)}</dd></dl>
                </div>
                ${item.status !== 'RESOLVED' ? `
                <div class="divider"></div>
                <form id="resolve-form"><div class="form-grid">
                    <label class="full">${escapeHtml(t('exception.form.solution'))}<textarea name="solution" placeholder="${escapeHtml(t('exception.form.solutionPlaceholder'))}">${escapeHtml(item.proposedSolution || '')}</textarea></label>
                    <label class="full">${escapeHtml(t('exception.form.resolution'))}<textarea name="resolution"></textarea></label>
                    <label class="checkline"><input type="checkbox" name="changedTerms"> ${escapeHtml(t('exception.form.changedTerms'))}</label>
                    <label>${escapeHtml(t('exception.form.status'))}<select name="status"><option value="IN_PROGRESS">${escapeHtml(t('status.IN_PROGRESS'))}</option><option value="RESOLVED">${escapeHtml(t('status.RESOLVED'))}</option></select></label>
                </div>
                <div class="modal-actions"><button class="btn" type="button" onclick="App.closeModal()">${escapeHtml(t('common.close'))}</button>
                <button class="btn primary" type="submit">${escapeHtml(t('exception.form.save'))}</button></div></form>
                ` : `<div class="modal-actions"><button class="btn" type="button" onclick="App.closeModal()">${escapeHtml(t('common.close'))}</button></div>`}
            `,
            noForm: true
        });
        const form = $('#resolve-form');
        if (form) form.addEventListener('submit', async (event) => {
            event.preventDefault();
            const fd = new FormData(form);
            try {
                await api(`/api/admin/exceptions/${id}/resolve`, {
                    method: 'POST', body: {
                        solution: fd.get('solution'), resolution: fd.get('resolution'),
                        changedTerms: fd.get('changedTerms') === 'on', status: fd.get('status')
                    }
                });
                toast(t('exception.saved')); closeModal(); route();
            } catch (error) { toast(error.message, true); }
        });
    }

    /* ---------------- customers & users ---------------- */

    async function pageCustomers() {
        setTitle(t('page.customers.title'), t('page.customers.subtitle'));
        const customers = await api('/api/admin/customers');
        $('#view').innerHTML = `
            <div class="card">
                <div class="card-head"><div><h3>${escapeHtml(t('customers.card.title'))}</h3><div class="sub">${escapeHtml(t('customers.card.sub'))}</div></div>
                <button class="btn primary" onclick="App.customerEditor()">${escapeHtml(t('customers.new'))}</button></div>
                <table><thead><tr><th>${escapeHtml(t('customers.col.code'))}</th><th>${escapeHtml(t('customers.col.name'))}</th><th>${escapeHtml(t('customers.col.contact'))}</th><th>${escapeHtml(t('customers.col.country'))}</th><th>${escapeHtml(t('customers.col.segment'))}</th><th>${escapeHtml(t('customers.col.status'))}</th><th>${escapeHtml(t('customers.col.account'))}</th><th></th></tr></thead>
                <tbody>${customers.map((entry) => `
                    <tr><td class="mono">${escapeHtml(entry.customer.code)}</td><td>${escapeHtml(entry.customer.name)}</td>
                    <td>${escapeHtml(entry.customer.contactName || '-')}<div class="muted">${escapeHtml(entry.customer.contactChannel || '')}</div></td>
                    <td>${escapeHtml(entry.customer.country)}</td><td>${escapeHtml(enumLabel('segment', entry.customer.segment))}</td>
                    <td>${entry.customer.status === 'ACTIVE' ? `<span class="badge green">${escapeHtml(t('customers.active'))}</span>` : `<span class="badge red">${escapeHtml(t('customers.disabled'))}</span>`}</td>
                    <td>${entry.users.map((u) => escapeHtml(u.username)).join(', ') || `<span class="badge amber">${escapeHtml(t('customers.noAccount'))}</span>`}</td>
                    <td><button class="btn small" onclick="App.toggleCustomer(${entry.customer.id}, '${entry.customer.status}')">${escapeHtml(entry.customer.status === 'ACTIVE' ? t('customers.disable') : t('customers.enable'))}</button>
                    <a class="btn small" href="#/users">${escapeHtml(t('customers.accountLink'))}</a></td></tr>`).join('') || emptyRow(8, 'customers.empty')}
                </tbody></table>
            </div>`;
    }

    function customerEditor() {
        openModal({
            title: t('customers.editor.title'), subtitle: t('customers.editor.subtitle'),
            body: `<div class="form-grid">
                <label>${escapeHtml(t('customers.editor.code'))}<input name="code" required placeholder="TR-XXX"></label>
                <label>${escapeHtml(t('customers.editor.name'))}<input name="name" required></label>
                <label>${escapeHtml(t('customers.editor.contactName'))}<input name="contactName"></label>
                <label>${escapeHtml(t('customers.editor.contactChannel'))}<input name="contactChannel" placeholder="${escapeHtml(t('customers.editor.contactChannelPlaceholder'))}"></label>
                <label>${escapeHtml(t('customers.editor.country'))}<input name="country" value="TR" required></label>
                <label>${escapeHtml(t('customers.editor.segment'))}<select name="segment"><option value="MID_SELLER">${escapeHtml(t('segment.MID_SELLER'))}</option><option value="SMALL_B">${escapeHtml(t('segment.SMALL_B'))}</option></select></label>
                <label>${escapeHtml(t('customers.editor.timezone'))}<input name="timezone" value="Europe/Istanbul"></label>
            </div>`,
            submitText: t('customers.editor.submit'),
            onSubmit: async (fd) => {
                await api('/api/admin/customers', { method: 'POST', body: {
                    code: fd.get('code'), name: fd.get('name'), contactName: fd.get('contactName'),
                    contactChannel: fd.get('contactChannel'), country: fd.get('country'),
                    segment: fd.get('segment'), timezone: fd.get('timezone')
                }});
                toast(t('customers.created')); closeModal(); route();
            }
        });
    }

    async function toggleCustomer(id, current) {
        const target = current === 'ACTIVE' ? 'DISABLED' : 'ACTIVE';
        const confirmText = target === 'DISABLED' ? t('customers.toggle.disableConfirm') : t('customers.toggle.enableConfirm');
        if (!confirm(confirmText)) return;
        try {
            await api(`/api/admin/customers/${id}/status`, { method: 'POST', body: { status: target, reason: t('common.operatorAction') } });
            toast(t('customers.updated')); route();
        } catch (error) { toast(error.message, true); }
    }

    async function pageUsers() {
        setTitle(t('page.users.title'), t('page.users.subtitle'));
        const [users, customers] = await Promise.all([api('/api/admin/users'), api('/api/admin/customers')]);
        const customerOptions = customers.map((entry) => `<option value="${entry.customer.id}">${escapeHtml(entry.customer.name)}${escapeHtml(t('common.paren', { text: entry.customer.code }))}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="card-head"><div><h3>${escapeHtml(t('users.card.title'))}</h3><div class="sub">${escapeHtml(t('users.card.sub'))}</div></div>
                <button class="btn primary" onclick="App.userEditor()">${escapeHtml(t('users.new'))}</button></div>
                <table><thead><tr><th>${escapeHtml(t('users.col.username'))}</th><th>${escapeHtml(t('users.col.displayName'))}</th><th>${escapeHtml(t('users.col.role'))}</th><th>${escapeHtml(t('users.col.customer'))}</th><th>${escapeHtml(t('users.col.status'))}</th><th>${escapeHtml(t('users.col.lastLogin'))}</th><th></th></tr></thead>
                <tbody>${users.map((user) => `
                    <tr><td class="mono">${escapeHtml(user.username)}</td><td>${escapeHtml(user.displayName)}</td>
                    <td>${escapeHtml(enumLabel('role', user.role))}</td><td>${user.customerId ? escapeHtml(customers.find((c) => c.customer.id === user.customerId)?.customer.name || user.customerId) : '-'}</td>
                    <td>${user.status === 'ACTIVE' ? `<span class="badge green">${escapeHtml(t('customers.active'))}</span>` : `<span class="badge red">${escapeHtml(t('customers.disabled'))}</span>`}</td>
                    <td class="muted">-</td>
                    <td><button class="btn small" onclick="App.toggleUser(${user.id}, '${user.status}')">${escapeHtml(user.status === 'ACTIVE' ? t('users.disable') : t('users.enable'))}</button>
                    <button class="btn small" onclick="App.resetPassword(${user.id})">${escapeHtml(t('users.reset'))}</button></td></tr>`).join('')}
                </tbody></table>
                <div class="notice" style="margin-top:14px">${escapeHtml(t('users.notice'))}</div>
            </div>`;
        // keep customer options available for the modal
        state.customerOptions = customerOptions;
    }

    function userEditor() {
        openModal({
            title: t('users.editor.title'), subtitle: t('users.editor.subtitle'),
            body: `<div class="form-grid">
                <label>${escapeHtml(t('users.editor.username'))}<input name="username" required></label>
                <label>${escapeHtml(t('users.editor.displayName'))}<input name="displayName" required></label>
                <label>${escapeHtml(t('users.editor.password'))}<input name="password" type="password" minlength="8" required></label>
                <label>${escapeHtml(t('users.editor.role'))}<select name="role"><option value="CUSTOMER">${escapeHtml(t('role.CUSTOMER'))}</option><option value="OPERATOR">${escapeHtml(t('role.OPERATOR'))}</option><option value="ADMIN">${escapeHtml(t('role.ADMIN'))}</option></select></label>
                <label class="full">${escapeHtml(t('users.editor.customer'))}<select name="customerId"><option value="">${escapeHtml(t('users.editor.unbound'))}</option>${state.customerOptions || ''}</select></label>
            </div>`,
            submitText: t('users.editor.submit'),
            onSubmit: async (fd) => {
                await api('/api/admin/users', { method: 'POST', body: {
                    username: fd.get('username'), password: fd.get('password'), displayName: fd.get('displayName'),
                    role: fd.get('role'), customerId: fd.get('customerId') ? Number(fd.get('customerId')) : null
                }});
                toast(t('users.created')); closeModal(); route();
            }
        });
    }

    async function toggleUser(id, current) {
        const target = current === 'ACTIVE' ? 'DISABLED' : 'ACTIVE';
        const confirmText = target === 'DISABLED' ? t('users.toggle.disableConfirm') : t('users.toggle.enableConfirm');
        if (!confirm(confirmText)) return;
        try {
            await api(`/api/admin/users/${id}/status`, { method: 'POST', body: { status: target, reason: t('common.operatorAction') } });
            toast(t('users.updated')); route();
        } catch (error) { toast(error.message, true); }
    }

    function resetPassword(id) {
        openModal({
            title: t('users.reset.title'), subtitle: t('users.reset.subtitle'),
            body: `<label>${escapeHtml(t('users.reset.password'))}<input name="password" type="password" minlength="8" required></label>`,
            submitText: t('users.reset.submit'),
            onSubmit: async (fd) => {
                await api(`/api/admin/users/${id}/reset-password`, { method: 'POST', body: { password: fd.get('password') } });
                toast(t('users.reset.done')); closeModal();
            }
        });
    }

    /* ---------------- metrics / audit / settings ---------------- */

    function metricLabel(item) {
        if (item && item.key) {
            const key = 'metric.' + item.key;
            const translated = t(key);
            if (translated !== key) return translated;
        }
        return (item && (item.label || item.key)) || '-';
    }

    async function pageMetrics() {
        setTitle(t('page.metrics.title'), t('page.metrics.subtitle'));
        const data = await api('/api/admin/metrics');
        $('#view').innerHTML = `
            <div class="grid cols-4">
                <div class="stat"><span>${escapeHtml(t('metrics.stat.totalDemands'))}</span><b>${data.totalDemands}</b><em>${escapeHtml(t('metrics.stat.totalDemandsHint'))}</em></div>
                <div class="stat"><span>${escapeHtml(t('metrics.stat.quotable'))}</span><b>${data.quotableDemands}</b><em>${escapeHtml(t('metrics.stat.quotableHint'))}</em></div>
                <div class="stat"><span>${escapeHtml(t('metrics.stat.quoted'))}</span><b>${data.quotedDemands}</b><em>${escapeHtml(t('metrics.stat.quotedHint'))}</em></div>
                <div class="stat"><span>${escapeHtml(t('metrics.stat.accepted'))}</span><b>${data.acceptedDemands}</b><em>${escapeHtml(t('metrics.stat.acceptedHint'))}</em></div>
            </div>
            <div class="card">
                <div class="card-head"><div><h3>${escapeHtml(t('metrics.card.title'))}</h3><div class="sub">${escapeHtml(t('metrics.card.sub'))}</div></div></div>
                <table><thead><tr><th>${escapeHtml(t('metrics.col.metric'))}</th><th>${escapeHtml(t('metrics.col.numerator'))}</th><th>${escapeHtml(t('metrics.col.denominator'))}</th><th>${escapeHtml(t('metrics.col.rate'))}</th></tr></thead>
                <tbody>${data.metrics.map((item) => `<tr><td>${escapeHtml(metricLabel(item))}</td><td>${item.numerator}</td>
                    <td>${item.denominator}</td><td>${item.rate === null ? '-' : (item.rate * 100).toFixed(1) + '%'}</td></tr>`).join('')}</tbody></table>
            </div>
            <div class="notice">${escapeHtml(t('metrics.notice', {
                closed: data.closedGroups, moq: data.moqReachedGroups, formed: data.formedGroups,
                followUps: data.followUps, procured: data.procuredFollowUps
            }))}</div>`;
    }

    async function pageAudit() {
        setTitle(t('page.audit.title'), t('page.audit.subtitle'));
        const data = await api(`/api/admin/audit-logs?size=100${state.auditQuery ? '&objectType=' + encodeURIComponent(state.auditQuery) : ''}`);
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar"><input id="audit-query" placeholder="${escapeHtml(t('audit.placeholder'))}" value="${escapeHtml(state.auditQuery)}">
                <button class="btn" onclick="App.filterAudit()">${escapeHtml(t('common.filter'))}</button><span class="spacer"></span><span class="pill">${escapeHtml(t('audit.recent', { total: data.total }))}</span></div>
                <table><thead><tr><th>${escapeHtml(t('audit.col.time'))}</th><th>${escapeHtml(t('audit.col.actor'))}</th><th>${escapeHtml(t('audit.col.action'))}</th><th>${escapeHtml(t('audit.col.object'))}</th><th>${escapeHtml(t('audit.col.note'))}</th><th></th></tr></thead>
                <tbody>${data.items.map((item) => `
                    <tr><td class="muted">${fmtDate(item.createdAt)}</td><td>${escapeHtml(item.actorName || '-')}</td>
                    <td class="mono">${escapeHtml(item.action)}</td><td class="mono">${escapeHtml(item.objectType)}#${item.objectId || ''}</td>
                    <td>${escapeHtml(item.extra || '')}</td>
                    <td><button class="btn small" onclick="App.auditDetail(${item.id})">${escapeHtml(t('common.detail'))}</button></td></tr>`).join('') || emptyRow(6, 'audit.empty')}
                </tbody></table>
            </div>`;
        state.auditCache = data.items;
    }

    function filterAudit() { state.auditQuery = $('#audit-query').value.trim(); route(); }

    function auditDetail(id) {
        const item = (state.auditCache || []).find((entry) => entry.id === id);
        if (!item) return;
        openModal({
            title: t('audit.detail.title', { action: item.action }),
            subtitle: `${item.objectType}#${item.objectId} · ${item.actorName} · ${fmtDate(item.createdAt)}`,
            body: `<div class="section-title">${escapeHtml(t('audit.detail.before'))}</div><pre class="mono pre">${escapeHtml(item.beforeJson || '-')}</pre>
                <div class="section-title">${escapeHtml(t('audit.detail.after'))}</div><pre class="mono pre">${escapeHtml(item.afterJson || '-')}</pre>
                <div class="section-title">${escapeHtml(t('audit.detail.context'))}</div><p>${escapeHtml(item.extra || '-')} · IP ${escapeHtml(item.ip || '-')}</p>`,
            noForm: true
        });
    }

    async function pageSettings() {
        setTitle(t('page.settings.title'), t('page.settings.subtitle'));
        const values = await api('/api/admin/settings');
        $('#view').innerHTML = `
            <div class="card" style="max-width:840px">
                <div class="card-head"><div><h3>${escapeHtml(t('settings.card.title'))}</h3><div class="sub">${escapeHtml(t('settings.card.sub'))}</div></div></div>
                <form id="settings-form">
                    <div class="form-grid">
                        <label class="checkline full"><input type="checkbox" name="configured" ${values['procurement.policy.configured'] === 'true' ? 'checked' : ''}> ${escapeHtml(t('settings.configured'))}</label>
                        <label class="full">${escapeHtml(t('settings.note'))}<textarea name="note">${escapeHtml(values['procurement.policy.note'] || '')}</textarea></label>
                        <label class="full">${escapeHtml(t('settings.platformName'))}<input name="platformName" value="${escapeHtml(values['platform.name'] || t('brand.name'))}"></label>
                    </div>
                    <div class="modal-actions"><button class="btn primary" type="submit">${escapeHtml(t('settings.save'))}</button></div>
                </form>
                <div class="notice warn" style="margin-top:16px">${escapeHtml(t('settings.warning'))}</div>
            </div>`;
        $('#settings-form').addEventListener('submit', async (event) => {
            event.preventDefault();
            const fd = new FormData(event.target);
            try {
                await api('/api/admin/settings', { method: 'PUT', body: {
                    'procurement.policy.configured': fd.get('configured') === 'on' ? 'true' : 'false',
                    'procurement.policy.note': fd.get('note'),
                    'platform.name': fd.get('platformName')
                }});
                toast(t('settings.saved')); route();
            } catch (error) { toast(error.message, true); }
        });
    }

    /* ---------------- modal / boot ---------------- */

    function openModal({ title, subtitle, body, submitText, onSubmit, wide, noForm }) {
        const root = $('#modal-root');
        const fallbackSubmit = t('common.save');
        root.innerHTML = `
            <div class="modal-backdrop" onclick="if(event.target===this)App.closeModal()">
                <div class="modal ${wide ? 'wide' : ''}">
                    <h2>${escapeHtml(title)}</h2>
                    <div class="modal-sub">${escapeHtml(subtitle || '')}</div>
                    ${noForm ? body : `<form id="modal-form">
                        ${body}
                        <div class="modal-actions">
                            <button class="btn" type="button" onclick="App.closeModal()">${escapeHtml(t('common.cancel'))}</button>
                            <button class="btn primary" type="submit">${escapeHtml(submitText || fallbackSubmit)}</button>
                        </div>
                    </form>`}
                </div>
            </div>`;
        const form = $('#modal-form');
        if (!noForm && onSubmit) {
            form.addEventListener('submit', async (event) => {
                event.preventDefault();
                const button = form.querySelector('button[type="submit"]');
                if (button) { button.disabled = true; button.textContent = t('common.processing'); }
                try {
                    await onSubmit(new FormData(form));
                } catch (error) {
                    toast(error.message, true);
                    if (button) { button.disabled = false; button.textContent = submitText || fallbackSubmit; }
                }
            });
        }
    }

    function closeModal() {
        $('#modal-root').innerHTML = '';
    }

    function boot() {
        $('#login-form').addEventListener('submit', login);
        document.querySelectorAll('.lang-switch [data-lang]').forEach((button) => {
            button.addEventListener('click', () => setLang(button.dataset.lang));
        });
        applyStaticTexts();
        window.addEventListener('hashchange', route);
        if (state.token) {
            api('/api/auth/me')
                .then((me) => {
                    state.user = me.user;
                    state.customer = me.customer;
                    showApp();
                    route();
                })
                .catch(() => {
                    state.token = '';
                    localStorage.removeItem(TOKEN_KEY);
                    showLogin();
                });
        } else {
            showLogin();
        }
    }

    return {
        boot, logout, refresh: route, setLang,
        filterDemands, filterProducts, filterGroups, filterFollowUps, filterExceptions, filterAudit,
        productEditor, publishProduct, archiveProduct,
        attachment: openAttachment,
        requestInfo, internalNote, quoteEditor, publishQuote, withdrawQuote, shippingStandardEditor,
        groupEditor, publishGroup, cancelGroup, groupResult, approveWithdrawal,
        releaseEditor, startProcurement, qcEditor, shipEditor, deliverOrder, closeOrder, cancelOrder,
        exceptionEditor, exceptionDetail,
        customerEditor, toggleCustomer, userEditor, toggleUser, resetPassword,
        auditDetail, closeModal
    };
})();

document.addEventListener('DOMContentLoaded', App.boot);
