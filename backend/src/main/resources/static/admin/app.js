/* Cross-border procurement — operations console (vanilla JS, no build step). */
const App = (() => {
    'use strict';

    const TOKEN_KEY = 'cb_admin_token';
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

    const STATUS_LABELS = {
        SUBMITTED: '已提交', NEED_INFO: '待补充', PROCESSING: '处理中', QUOTED: '已报价',
        GROUP_INTENT: '拼单意向中', INTENT_CONFIRMED: '意向已确认', FOLLOW_UP: '跟进中',
        COMPLETED: '已完成', CANCELLED: '已取消', CLOSED_LOST: '未成交关闭',
        DRAFT: '草稿', SENT: '已发出', ACCEPTED: '已接受', EXPIRED: '已过期',
        WITHDRAWN: '已撤回', SUPERSEDED: '已替代',
        RECRUITING: '招募中', CLOSED_PENDING_VERIFICATION: '截止待核实', FORMED: '已成团',
        FAILED: '未成团', PENDING_VERIFICATION: '待业务核实', PROCUREMENT: '采购处理中',
        QC: '品控处理中', SHIPPING: '运输中', DELIVERED: '已交付', CLOSED: '已关闭',
        OPEN: '待处理', IN_PROGRESS: '处理中', RESOLVED: '已解决',
        ACTIVE: '有效', WITHDRAWN_AFTER_FREEZE: '截止后撤回',
        FORMAL: '正式报价', BUDGET: '预算估算',
        PUBLISHED: '已发布', ARCHIVED: '已下架',
        DOMESTIC: '国内（中国）拼单', OVERSEAS: '国外拼单'
    };

    const BADGE_CLASS = {
        NEED_INFO: 'amber', QUOTED: 'blue', INTENT_CONFIRMED: 'purple', FOLLOW_UP: 'purple',
        COMPLETED: 'green', CANCELLED: 'red', CLOSED_LOST: 'red', SENT: 'blue', ACCEPTED: 'green',
        EXPIRED: 'red', WITHDRAWN: 'amber', SUPERSEDED: 'amber', RECRUITING: 'blue',
        CLOSED_PENDING_VERIFICATION: 'amber', FORMED: 'green', FAILED: 'red',
        PENDING_VERIFICATION: 'amber', PROCUREMENT: 'blue', QC: 'purple', SHIPPING: 'purple',
        DELIVERED: 'green', CLOSED: 'green', OPEN: 'amber', IN_PROGRESS: 'blue', RESOLVED: 'green',
        ACTIVE: 'green', WITHDRAWN_AFTER_FREEZE: 'red', FORMAL: 'blue', BUDGET: 'amber',
        PUBLISHED: 'green', ARCHIVED: 'red', DOMESTIC: 'purple', OVERSEAS: 'blue'
    };

    function label(value) {
        return STATUS_LABELS[value] || value || '-';
    }

    function badge(value) {
        if (!value) return '<span class="badge">-</span>';
        return `<span class="badge ${BADGE_CLASS[value] || ''}">${escapeHtml(label(value))}</span>`;
    }

    function escapeHtml(value) {
        if (value === null || value === undefined) return '';
        return String(value)
            .replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
            .replaceAll('"', '&quot;').replaceAll("'", '&#039;');
    }

    function money(amount, currency) {
        if (amount === null || amount === undefined || amount === '') return '-';
        const number = Number(amount);
        return `${escapeHtml(currency || '')} ${Number.isFinite(number) ? number.toFixed(2) : amount}`;
    }

    function fmtDate(value, timezone) {
        if (!value) return '-';
        try {
            return new Date(value).toLocaleString('zh-CN', {
                timeZone: timezone || 'Asia/Shanghai', hour12: false,
                year: 'numeric', month: '2-digit', day: '2-digit',
                hour: '2-digit', minute: '2-digit'
            });
        } catch (e) {
            return value;
        }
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
            throw new Error('登录已过期，请重新登录');
        }
        if (response.status === 204) return null;
        const text = await response.text();
        let data = null;
        if (text) {
            try { data = JSON.parse(text); } catch (e) { data = text; }
        }
        if (!response.ok) {
            let message = (data && (data.message || data.code)) || `请求失败 (${response.status})`;
            if (data && data.fieldErrors) {
                message += '：' + Object.values(data.fieldErrors).join('；');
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
            if (!response.ok) throw new Error('附件无法读取或无权访问');
            const blob = await response.blob();
            const url = URL.createObjectURL(blob);
            window.open(url, '_blank');
            setTimeout(() => URL.revokeObjectURL(url), 60000);
        } catch (error) {
            toast(error.message, true);
        }
    }

    function showLogin() {
        $('#login-screen').classList.remove('hidden');
        $('#app').classList.add('hidden');
    }

    function showApp() {
        $('#login-screen').classList.add('hidden');
        $('#app').classList.remove('hidden');
        $('#current-user').innerHTML = `<b>${escapeHtml(state.user.displayName)}</b>${escapeHtml(state.user.role)}${state.customer ? ' · ' + escapeHtml(state.customer.name) : ''}`;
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
        }
        const raw = location.hash.replace(/^#\/?/, '') || 'workbench';
        state.route = raw;
        const parts = raw.split('/');
        const page = parts[0];
        setActiveNav(page);
        const view = $('#view');
        view.innerHTML = '<div class="card empty">加载中…</div>';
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
        setTitle('工作台', '优先处理待补充、待报价、已接受待核实、待截止与异常事项');
        const data = await api('/api/admin/workbench');
        const stat = (labelText, value, hint) => `
            <div class="stat"><span>${labelText}</span><b>${value}</b><em>${hint}</em></div>`;
        const demandRow = (item) => `
            <div class="list-item">
                <div><div class="t">${escapeHtml(item.title || '-')} ${badge(item.status)}</div>
                <div class="s">${escapeHtml(item.demandNo)} · ${escapeHtml(item.quantity || '-')} ${escapeHtml(item.unit || '')} · 更新 ${fmtDate(item.updatedAt)}</div></div>
                <a class="btn small" href="#/demands/${item.id}">处理</a>
            </div>`;
        const followRow = (item) => `
            <div class="list-item">
                <div><div class="t">${escapeHtml(item.productName || '-')} ${badge(item.stage)}</div>
                <div class="s">${escapeHtml(item.orderNo)} · ${escapeHtml(item.customerName || '')} · ${escapeHtml(item.quantity || '-')} ${escapeHtml(item.unit || '')}</div></div>
                <a class="btn small" href="#/follow-ups/${item.id}">核实</a>
            </div>`;
        const groupRow = (item) => `
            <div class="list-item">
                <div><div class="t">${escapeHtml(item.title)} ${badge(item.status)}</div>
                <div class="s">${escapeHtml(item.groupNo)} · 冻结 ${item.frozenTotalQty ?? item.totalQuantity} / MOQ ${item.moq}</div></div>
                <a class="btn small" href="#/group-buys/${item.id}">公布结果</a>
            </div>`;
        $('#view').innerHTML = `
            <div class="grid cols-5">
                ${stat('待补充信息', data.pendingInfo, '运营已要求客户补充')}
                ${stat('待报价', data.awaitingQuote, '尚无正式报价')}
                ${stat('已接受待核实', data.acceptedPendingVerification, '核款/锁货/放行')}
                ${stat('待截止处理', data.groupsDue, '已冻结待公布结果')}
                ${stat('未结异常', data.openExceptions, '异常与取消申请')}
            </div>
            <div class="grid cols-2">
                <div class="card">
                    <div class="card-head"><div><h3>待补充需求</h3><div class="sub">客户需补充规格、数量或目的地</div></div>
                    <a class="btn small" href="#/demands">全部需求</a></div>
                    <div class="list">${data.pendingInfoList.map(demandRow).join('') || '<div class="empty">暂无</div>'}</div>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>待人工报价</h3><div class="sub">已提交或处理中，尚无可接受报价</div></div></div>
                    <div class="list">${data.awaitingQuoteList.map(demandRow).join('') || '<div class="empty">暂无</div>'}</div>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>已接受待核实</h3><div class="sub">进入跟进单，核实采购放行条件</div></div>
                    <a class="btn small" href="#/follow-ups">全部跟进</a></div>
                    <div class="list">${data.acceptedList.map(followRow).join('') || '<div class="empty">暂无</div>'}</div>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>拼单截止待核实</h3><div class="sub">冻结数量已固定，需公布成团或失败</div></div>
                    <a class="btn small" href="#/group-buys">拼单管理</a></div>
                    <div class="list">${data.dueGroups.map(groupRow).join('') || '<div class="empty">暂无</div>'}</div>
                </div>
            </div>
            <div class="notice">待决策项未确认前：报价必须标记费用是否核实；拼单“达标”不等于“已采购”；未配置采购政策时不能标记已采购。当前活跃客户 ${data.activeCustomers} 家。</div>
        `;
    }

    /* ---------------- demands ---------------- */

    async function pageDemands() {
        setTitle('采购需求', '客户需求、版本、补充记录与报价入口');
        const query = new URLSearchParams();
        if (state.demandStatus) query.set('status', state.demandStatus);
        if (state.demandQuery) query.set('q', state.demandQuery);
        query.set('size', '50');
        const data = await api(`/api/admin/demands?${query}`);
        const options = ['', 'SUBMITTED', 'NEED_INFO', 'PROCESSING', 'QUOTED', 'GROUP_INTENT',
            'INTENT_CONFIRMED', 'FOLLOW_UP', 'COMPLETED', 'CANCELLED', 'CLOSED_LOST']
            .map((value) => `<option value="${value}" ${state.demandStatus === value ? 'selected' : ''}>${value ? label(value) : '全部状态'}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar">
                    <select id="demand-status">${options}</select>
                    <input id="demand-query" placeholder="需求编号" value="${escapeHtml(state.demandQuery)}">
                    <button class="btn" onclick="App.filterDemands()">筛选</button>
                    <span class="spacer"></span>
                    <span class="pill">共 ${data.total} 条</span>
                </div>
                <table>
                    <thead><tr><th>编号</th><th>商品</th><th>数量</th><th>状态</th><th>报价</th><th>更新时间</th><th></th></tr></thead>
                    <tbody>${data.items.map((item) => `
                        <tr>
                            <td class="mono">${escapeHtml(item.demandNo)}</td>
                            <td>${escapeHtml(item.title || '-')}</td>
                            <td>${escapeHtml(item.quantity || '-')} ${escapeHtml(item.unit || '')}</td>
                            <td>${badge(item.status)}</td>
                            <td>${badge(item.quoteStatus)}</td>
                            <td class="muted">${fmtDate(item.updatedAt)}</td>
                            <td><a class="btn small" href="#/demands/${item.id}">打开</a></td>
                        </tr>`).join('') || '<tr><td colspan="7"><div class="empty">暂无需求</div></td></tr>'}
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
        setTitle(`需求 ${demand.demandNo}`, `${customer ? customer.name : ''} · ${customer ? customer.contactName || '' : ''}`);
        const messageRows = demand.messages.map((message) => `
            <div class="list-item">
                <div><div class="t">${escapeHtml(message.authorName)} ${message.internalOnly ? '<span class="badge amber">内部</span>' : ''}</div>
                <div class="s">${escapeHtml(message.content)}</div></div>
                <span class="muted">${fmtDate(message.createdAt, demand.customerTimezone)}</span>
            </div>`).join('') || '<div class="empty">暂无记录</div>';
        const attachmentLinks = demand.attachments.map((file) => `
            <a href="javascript:void(0)" onclick="App.attachment(${file.id})">${escapeHtml(file.fileName)} · ${Math.round(file.sizeBytes / 1024)}KB</a>`).join(' · ') || '<span class="muted">无</span>';

        const sourcing = data.sourcing || {};
        const quotePanel = renderQuotePanel(demand, quote);

        $('#view').innerHTML = `
            <div class="flex">
                <a class="btn small" href="#/demands">← 返回列表</a>
                <span class="spacer"></span>
                <button class="btn small" onclick="App.requestInfo(${demand.id})">要求补充</button>
                <button class="btn small" onclick="App.internalNote(${demand.id})">内部备注</button>
                <a class="btn small" href="#/group-buys">拼单管理</a>
            </div>
            <div class="grid cols-2">
                <div class="card">
                    <div class="card-head"><div><h3>需求信息</h3><div class="sub">版本 V${version.versionNo || '-'} · 更新 ${fmtDate(demand.updatedAt, demand.customerTimezone)}</div></div>${badge(demand.status)}</div>
                    <dl class="kv">
                        <dt>客户主体</dt><dd>${escapeHtml(customer ? customer.name : '-')}（${escapeHtml(customer ? customer.code : '')}）</dd>
                        <dt>联系人</dt><dd>${escapeHtml(customer ? customer.contactName || '-' : '-')} · ${escapeHtml(customer ? customer.contactChannel || '' : '')}</dd>
                        <dt>商品</dt><dd>${escapeHtml(version.title || '-')}</dd>
                        <dt>规格</dt><dd>${escapeHtml(version.spec || '待补充')}</dd>
                        <dt>数量</dt><dd>${escapeHtml(version.quantity || '-')} ${escapeHtml(version.unit || '')}</dd>
                        <dt>品牌</dt><dd>${escapeHtml(version.brand || 'No Brand')}</dd>
                        <dt>目的地</dt><dd>${escapeHtml([version.destinationCountry, version.destinationCity, version.destinationDetail].filter(Boolean).join(' / ') || '待补充')}</dd>
                        <dt>快递方式</dt><dd>${escapeHtml(shippingLabel(version.shippingMethod))}</dd>
                        <dt>描述</dt><dd>${escapeHtml(version.description || '-')}</dd>
                        <dt>附件</dt><dd>${attachmentLinks}</dd>
                        <dt>来源</dt><dd>${escapeHtml(demand.source)}</dd>
                    </dl>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>内部选货与货源</h3><div class="sub">仅运营可见，不进入客户响应</div></div></div>
                    <form id="sourcing-form">
                        <div class="form-grid">
                            <label>SKU<input name="skuCode" value="${escapeHtml(sourcing.skuCode || '')}"></label>
                            <label>单位<input name="unit" value="${escapeHtml(sourcing.unit || '台')}" required></label>
                            <label class="full">对客商品名称<input name="productName" value="${escapeHtml(sourcing.productName || version.title || '')}" required></label>
                            <label class="full">规格<textarea name="spec">${escapeHtml(sourcing.spec || version.spec || '')}</textarea></label>
                            <label>供应商标识<input name="supplierRef" value="${escapeHtml(sourcing.supplierRef || '')}"></label>
                            <label>可采购 MOQ<input name="moq" type="number" step="1" value="${sourcing.moq || ''}"></label>
                            <label>内部成本<input name="costAmount" type="number" step="0.01" value="${sourcing.costAmount || ''}"></label>
                            <label>成本币种<input name="costCurrency" value="${escapeHtml(sourcing.costCurrency || 'USD')}"></label>
                            <label>供货情况<input name="supplyStatus" value="${escapeHtml(sourcing.supplyStatus || '')}" placeholder="人工核实记录，不展示为实时库存"></label>
                            <label>核实时间<input value="${fmtDate(sourcing.verifiedAt)}" disabled></label>
                            <label class="full">内部备注<textarea name="note">${escapeHtml(sourcing.note || '')}</textarea></label>
                        </div>
                        <div class="modal-actions"><button class="btn primary" type="submit">保存货源记录</button></div>
                    </form>
                </div>
            </div>
            <div class="card">
                <div class="card-head"><div><h3>补充与沟通记录</h3><div class="sub">客户可见记录与内部备注分开保存</div></div></div>
                <div class="list">${messageRows}</div>
            </div>
            ${quotePanel}
            <div class="card">
                <div class="card-head"><div><h3>版本历史</h3><div class="sub">需求条件变化会生成新版本并撤回旧报价</div></div></div>
                <table><thead><tr><th>版本</th><th>商品</th><th>数量</th><th>目的地</th><th>提交时间</th></tr></thead>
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
                toast('货源记录已保存');
                route();
            } catch (error) {
                toast(error.message, true);
            }
        });
    }

    function renderQuotePanel(demand, quote) {
        if (!quote) {
            return `<div class="card"><div class="card-head"><div><h3>报价</h3><div class="sub">人工选货后制作对客报价</div></div>
                <button class="btn primary" onclick="App.quoteEditor(${demand.id}, null)">创建报价</button></div>
                <div class="empty">尚未创建报价</div></div>`;
        }
        const current = quote.currentVersion;
        const latest = quote.history[0];
        const canEditDraft = latest && latest.status === 'DRAFT';
        const fees = current && current.fees && current.fees.length ? current.fees.map((fee) => `
            <tr><td>${escapeHtml(fee.name)}</td><td>${money(fee.amount, current.currency)}</td>
            <td>${fee.inclusion === 'INCLUDED' ? '已包含' : fee.inclusion === 'EXTRA' ? '另计' : '不适用'}</td>
            <td>${escapeHtml(fee.payer || '-')}</td><td class="muted">${escapeHtml(fee.note || '')}</td></tr>`).join('') : '<tr><td colspan="5" class="muted">未填写费用明细</td></tr>';
        return `<div class="card">
            <div class="card-head">
                <div><h3>报价 ${escapeHtml(quote.quoteNo)} ${badge(quote.status)}</h3>
                <div class="sub">当前版本 V${quote.currentVersionNo} · 同一需求同时只有一版可接受</div></div>
                <div class="flex">
                    ${latest && quote.status !== 'ACCEPTED' ? `<button class="btn small" onclick="App.quoteEditor(${demand.id}, ${quote.id})">${latest.status === 'DRAFT' ? '编辑草稿' : '新建版本'}</button>` : ''}
                    ${canEditDraft ? `<button class="btn small primary" onclick="App.publishQuote(${quote.id})">发布草稿</button>` : ''}
                    ${quote.status === 'SENT' ? `<button class="btn small danger" onclick="App.withdrawQuote(${quote.id})">撤回报价</button>` : ''}
                </div>
            </div>
            ${current ? `
                <div class="grid cols-2">
                    <dl class="kv">
                        <dt>商品</dt><dd>${escapeHtml(current.productName)}</dd>
                        <dt>规格</dt><dd>${escapeHtml(current.spec || '-')}</dd>
                        <dt>数量 / 单位</dt><dd>${escapeHtml(current.quantity)} ${escapeHtml(current.unit)}</dd>
                        <dt>单价 / 小计</dt><dd>${money(current.unitPrice, current.currency)} / ${money(current.subtotal, current.currency)}</dd>
                        <dt>运费 / 税费 / 服务费</dt><dd>${money(current.shippingFee, current.currency)} / ${money(current.taxFee, current.currency)} / ${money(current.serviceFee, current.currency)}</dd>
                        <dt>折扣 / 总额</dt><dd>${money(current.discount, current.currency)} / <b>${money(current.totalAmount, current.currency)}</b></dd>
                        <dt>目的地</dt><dd>${escapeHtml(current.destination)}</dd>
                        <dt>有效期</dt><dd>${fmtDate(current.validUntil, current.validTimezone)}（${escapeHtml(current.validTimezone)}）</dd>
                    </dl>
                    <dl class="kv">
                        <dt>报价类型</dt><dd>${badge(current.quoteType)} ${current.feesVerified ? '<span class="badge green">费用已核实</span>' : '<span class="badge amber">费用未核实</span>'} ${current.hasUnknownCost ? '<span class="badge red">存在未知成本</span>' : ''}</dd>
                        <dt>单客户 MOQ</dt><dd>${escapeHtml(current.customerMoq || '未设置')}</dd>
                        <dt>交期</dt><dd>${current.leadTimeDays ? current.leadTimeDays + ' 天（估计）' : '-'}</dd>
                        <dt>交付条件</dt><dd>${escapeHtml(current.deliveryTerms || '-')}</dd>
                        <dt>采购条款</dt><dd>${escapeHtml(current.termsText || '-')}</dd>
                        <dt>发布时间</dt><dd>${fmtDate(current.publishedAt, current.validTimezone)}</dd>
                    </dl>
                </div>
                <div class="section-title">费用边界</div>
                <table><thead><tr><th>费用</th><th>金额</th><th>口径</th><th>付款方</th><th>说明</th></tr></thead><tbody>${fees}</tbody></table>
            ` : '<div class="empty">没有可展示的报价版本</div>'}
            <div class="section-title">版本记录</div>
            <table><thead><tr><th>版本</th><th>类型</th><th>总额</th><th>状态</th><th>发布时间</th><th>撤回原因</th></tr></thead>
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
            : '<span class="muted">无</span>';
        return `<div class="section-title">出货标准</div>
            ${standard ? `
                <dl class="kv">
                    <dt>说明</dt><dd class="pre">${escapeHtml(standard.note || '-')}</dd>
                    <dt>附件</dt><dd>${files}</dd>
                    <dt>上传人 / 更新时间</dt><dd>${escapeHtml(standard.uploadedByName || '-')} · ${fmtDate(standard.updatedAt)}</dd>
                    <dt>首次上传</dt><dd>${fmtDate(standard.uploadedAt)}</dd>
                </dl>` : '<div class="empty">尚未上传出货标准；客户接受报价后可上传</div>'}
            <div class="flex" style="margin-top:12px">
                <button class="btn small primary" onclick="App.shippingStandardEditor(${quote.id})">${standard ? '修改出货标准' : '上传出货标准'}</button>
                <span class="muted">客户在 App 报价单详情可见并下载附件</span>
            </div>`;
    }

    async function shippingStandardEditor(quoteId) {
        const quote = await api(`/api/admin/quotes/${quoteId}`);
        const standard = quote.shippingStandard || {};
        const attachments = standard.attachments || [];
        const keepRows = attachments.map((file) => `
            <label class="checkline"><input type="checkbox" name="keep" value="${file.id}" checked>
                保留 ${escapeHtml(file.fileName)} · ${Math.round(file.sizeBytes / 1024)}KB</label>`).join('');
        openModal({
            title: '出货标准',
            subtitle: '仅客户已接受(ACCEPTED)的报价可上传；附件仅对该客户可见并可下载',
            wide: true,
            body: `<div class="form-grid">
                <label class="full">说明（包装、装箱、唛头、装柜、出货文件要求等）
                    <textarea name="note" rows="4" placeholder="例如：每箱 20 件，外箱唛头需含订单号与目的仓；提供装箱单与发票模板">${escapeHtml(standard.note || '')}</textarea>
                </label>
                <label class="full">新增附件（可多选；JPG/PNG/WEBP/PDF/DOCX/XLSX/PPTX，单个 ≤10MB）
                    <input type="file" name="files" multiple
                           accept="image/jpeg,image/png,image/webp,application/pdf,.docx,.xlsx,.pptx">
                </label>
                <div class="full">
                    <div class="section-title" style="margin-top:4px">已有附件（取消勾选即移除）</div>
                    ${keepRows || '<div class="muted">暂无附件</div>'}
                </div>
            </div>`,
            submitText: '保存出货标准',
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
                toast('出货标准已保存');
                closeModal();
                route();
            }
        });
    }

    async function requestInfo(id) {
        openModal({
            title: '要求客户补充信息',
            subtitle: '该消息对客户可见，并会把需求置为待补充',
            body: `<label>补充要求<textarea name="content" required placeholder="例如：请补充具体型号、每箱数量与目的地仓库"></textarea></label>`,
            submitText: '发送',
            onSubmit: async (fd) => {
                await api(`/api/admin/demands/${id}/request-info`, { method: 'POST', body: { content: fd.get('content') } });
                toast('已发送补充要求');
                closeModal();
                route();
            }
        });
    }

    async function internalNote(id) {
        openModal({
            title: '内部备注',
            subtitle: '仅运营可见，客户响应中不会返回',
            body: `<label>备注<textarea name="content" required></textarea></label>`,
            submitText: '保存',
            onSubmit: async (fd) => {
                await api(`/api/admin/demands/${id}/notes`, { method: 'POST', body: { content: fd.get('content') } });
                toast('备注已保存');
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
            quoteType: 'FORMAL', productName: '', spec: '', quantity: '', unit: '台', unitPrice: '',
            shippingFee: 0, taxFee: 0, serviceFee: 0, discount: 0, currency: 'USD', customerMoq: '',
            hasUnknownCost: false, feesVerified: false, destination: '', deliveryTerms: '',
            leadTimeDays: 18, validUntil: new Date(Date.now() + 7 * 86400000).toISOString(),
            validTimezone: 'Europe/Istanbul', termsText: '本报价为采购意向确认，不代表已付款、已锁货或已向供应商下单。', fees: []
        };
        const feeText = (v.fees || []).map((fee) => `${fee.name}|${fee.amount}|${fee.inclusion}|${fee.payer || ''}|${fee.note || ''}`).join('\n');
        openModal({
            title: version ? '编辑报价草稿' : '新建报价版本',
            subtitle: '发出后商品、金额、有效期与条款将冻结为不可覆盖快照',
            wide: true,
            body: `
                <div class="form-grid">
                    <label>报价类型<select name="quoteType"><option value="FORMAL" ${v.quoteType === 'FORMAL' ? 'selected' : ''}>正式报价</option><option value="BUDGET" ${v.quoteType === 'BUDGET' ? 'selected' : ''}>预算估算</option></select></label>
                    <label>币种<input name="currency" value="${escapeHtml(v.currency)}" required></label>
                    <label class="full">对客商品名称<input name="productName" value="${escapeHtml(v.productName)}" required></label>
                    <label class="full">规格<textarea name="spec">${escapeHtml(v.spec || '')}</textarea></label>
                    <label>数量<input name="quantity" type="number" step="0.01" value="${v.quantity}" required></label>
                    <label>单位<input name="unit" value="${escapeHtml(v.unit)}" required></label>
                    <label>单价<input name="unitPrice" type="number" step="0.0001" value="${v.unitPrice}" required></label>
                    <label>单客户 MOQ<input name="customerMoq" type="number" step="1" value="${v.customerMoq || ''}"></label>
                    <label>运费<input name="shippingFee" type="number" step="0.01" value="${v.shippingFee}" required></label>
                    <label>税费<input name="taxFee" type="number" step="0.01" value="${v.taxFee}" required></label>
                    <label>服务费<input name="serviceFee" type="number" step="0.01" value="${v.serviceFee}" required></label>
                    <label>折扣<input name="discount" type="number" step="0.01" value="${v.discount}" required></label>
                    <label>预计交期（天）<input name="leadTimeDays" type="number" step="1" value="${v.leadTimeDays || ''}"></label>
                    <label>有效期（${escapeHtml(v.validTimezone)}）<input name="validUntil" type="datetime-local" value="${toZonedInput(new Date(v.validUntil), v.validTimezone)}" required></label>
                    <label>展示时区<input name="validTimezone" value="${escapeHtml(v.validTimezone)}" required></label>
                    <label class="full">交付目的地<input name="destination" value="${escapeHtml(v.destination)}" required placeholder="国家 / 城市 / 仓库级别"></label>
                    <label class="full">交付条件<textarea name="deliveryTerms">${escapeHtml(v.deliveryTerms || '')}</textarea></label>
                    <label class="full">采购条款<textarea name="termsText">${escapeHtml(v.termsText || '')}</textarea></label>
                    <label class="checkline"><input type="checkbox" name="feesVerified" ${v.feesVerified ? 'checked' : ''}> 必要费用已核实（正式报价必填）</label>
                    <label class="checkline"><input type="checkbox" name="hasUnknownCost" ${v.hasUnknownCost ? 'checked' : ''}> 仍存在未知必要成本（只能作为预算估算）</label>
                    <label class="full">费用明细（每行：名称|金额|INCLUDED/EXTRA/NOT_APPLICABLE|付款方|说明）<textarea name="fees" placeholder="头程运费|120|INCLUDED|客户|含清关后派送">${escapeHtml(feeText)}</textarea></label>
                </div>`,
            submitText: version ? '保存草稿' : '保存草稿',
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
                toast('报价草稿已保存');
                closeModal();
                route();
            }
        });
    }

    async function publishQuote(id) {
        if (!confirm('发布后该版本将不可覆盖，旧的可接受版本会被标记为已替代。确认发布？')) return;
        try {
            await api(`/api/admin/quotes/${id}/publish`, { method: 'POST' });
            toast('报价已发布');
            route();
        } catch (error) { toast(error.message, true); }
    }

    async function withdrawQuote(id) {
        openModal({
            title: '撤回报价', subtitle: '客户将收到撤回通知，旧版本不可再接受',
            body: `<label>撤回原因<textarea name="reason" required placeholder="缺货 / 价格错误 / 运输条件变化"></textarea></label>`,
            submitText: '确认撤回',
            onSubmit: async (fd) => {
                await api(`/api/admin/quotes/${id}/withdraw`, { method: 'POST', body: { reason: fd.get('reason') } });
                toast('报价已撤回'); closeModal(); route();
            }
        });
    }

    /* ---------------- products ---------------- */

    async function pageProducts() {
        setTitle('商品管理', '维护对客商品目录；发布后客户端可查询，下架后立即隐藏');
        const query = new URLSearchParams();
        if (state.productStatus) query.set('status', state.productStatus);
        if (state.productQuery) query.set('q', state.productQuery);
        query.set('size', '100');
        const data = await api(`/api/admin/products?${query}`);
        const options = ['', 'DRAFT', 'PUBLISHED', 'ARCHIVED']
            .map((value) => `<option value="${value}" ${state.productStatus === value ? 'selected' : ''}>${value ? label(value) : '全部状态'}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar">
                    <select id="product-status">${options}</select>
                    <input id="product-query" placeholder="名称 / 品牌 / SKU / 分类" value="${escapeHtml(state.productQuery)}">
                    <button class="btn" onclick="App.filterProducts()">筛选</button>
                    <span class="spacer"></span>
                    <button class="btn primary" onclick="App.productEditor(null)">新建商品</button>
                </div>
                <table>
                    <thead><tr><th></th><th>商品</th><th>分类 / 品牌</th><th>参考价</th><th>MOQ</th><th>状态</th><th>更新</th><th></th></tr></thead>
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
                                <button class="btn small" onclick="App.productEditor(${item.id})">编辑</button>
                                ${item.status !== 'PUBLISHED' ? `<button class="btn small primary" onclick="App.publishProduct(${item.id})">发布</button>` : ''}
                                ${item.status === 'PUBLISHED' ? `<button class="btn small danger" onclick="App.archiveProduct(${item.id})">下架</button>` : ''}
                            </td>
                        </tr>`).join('') || '<tr><td colspan="8"><div class="empty">暂无商品，先新建并发布</div></td></tr>'}
                    </tbody>
                </table>
                <div class="notice" style="margin-top:14px">商品页展示的是参考价与参考 MOQ，不构成正式报价；客户进入商品详情后可发起询价，最终以运营发布的报价版本为准。</div>
            </div>`;
        loadAuthImages();
    }

    function shippingLabel(value) {
        return ({
            EXPRESS: '国际快递',
            AIR: '空运',
            SEA: '海运',
            RAIL: '铁路',
            PICKUP: '客户自提'
        })[value] || value || '待补充';
    }

    function filterProducts() {
        state.productStatus = $('#product-status').value;
        state.productQuery = $('#product-query').value.trim();
        route();
    }

    async function productEditor(id) {
        const product = id ? await api(`/api/admin/products/${id}`) : {
            name: '', subtitle: '', description: '', category: '充电与电源', brand: '', sku: '',
            spec: '', unit: '台', moq: 20, priceAmount: '', currency: 'USD',
            priceNote: '参考价，正式报价以运营确认为准', imageAttachmentId: null, status: 'DRAFT'
        };
        openModal({
            title: id ? `编辑商品 ${product.productNo}` : '新建商品',
            subtitle: '保存为草稿；发布后客户端商品列表即可查询',
            wide: true,
            body: `<div class="form-grid">
                <label class="full">商品名称<input name="name" value="${escapeHtml(product.name)}" required></label>
                <label class="full">副标题<input name="subtitle" value="${escapeHtml(product.subtitle || '')}" placeholder="卖点 / 规格摘要"></label>
                <label>分类<input name="category" value="${escapeHtml(product.category)}" required></label>
                <label>品牌<input name="brand" value="${escapeHtml(product.brand || '')}"></label>
                <label>SKU<input name="sku" value="${escapeHtml(product.sku || '')}"></label>
                <label>单位<input name="unit" value="${escapeHtml(product.unit)}" required></label>
                <label>参考 MOQ<input name="moq" type="number" step="1" value="${product.moq}" required></label>
                <label>参考价<input name="priceAmount" type="number" step="0.01" value="${product.priceAmount}" required></label>
                <label>币种<input name="currency" value="${escapeHtml(product.currency)}" required></label>
                <label class="full">价格说明<input name="priceNote" value="${escapeHtml(product.priceNote || '')}"></label>
                <label class="full">规格<textarea name="spec" required>${escapeHtml(product.spec || '')}</textarea></label>
                <label class="full">商品描述<textarea name="description">${escapeHtml(product.description || '')}</textarea></label>
                <label class="full">商品图片
                    <input type="file" name="imageFile" accept="image/jpeg,image/png,image/webp">
                </label>
                <div class="full">
                    <img id="product-image-preview" class="product-preview ${product.imageUrl ? '' : 'hidden'}"
                         ${product.imageUrl ? `data-auth-src="${escapeHtml(product.imageUrl)}"` : ''} alt="">
                </div>
            </div>`,
            submitText: id ? '保存修改' : '保存草稿',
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
                toast('商品已保存');
                closeModal();
                route();
            }
        });
        loadAuthImages();
    }

    async function publishProduct(id) {
        if (!confirm('发布后客户端将能查询到该商品。确认发布？')) return;
        try {
            await api(`/api/admin/products/${id}/publish`, { method: 'POST' });
            toast('商品已发布');
            route();
        } catch (error) { toast(error.message, true); }
    }

    async function archiveProduct(id) {
        if (!confirm('下架后客户端将立即隐藏该商品。确认下架？')) return;
        try {
            await api(`/api/admin/products/${id}/archive`, { method: 'POST' });
            toast('商品已下架');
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
            let message = '附件上传失败';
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
        setTitle('拼单管理', '一个团对应一个 SKU、相同单位与一致的采购交付条件');
        const query = new URLSearchParams();
        if (state.groupStatus) query.set('status', state.groupStatus);
        if (state.groupScope) query.set('scope', state.groupScope);
        if (state.groupQuery) query.set('q', state.groupQuery);
        query.set('size', '50');
        const data = await api(`/api/admin/group-buys?${query}`);
        const options = ['', 'DRAFT', 'RECRUITING', 'CLOSED_PENDING_VERIFICATION', 'FORMED', 'FAILED', 'CANCELLED']
            .map((value) => `<option value="${value}" ${state.groupStatus === value ? 'selected' : ''}>${value ? label(value) : '全部状态'}</option>`).join('');
        const scopeOptions = ['', 'DOMESTIC', 'OVERSEAS']
            .map((value) => `<option value="${value}" ${state.groupScope === value ? 'selected' : ''}>${value ? scopeLabel(value) : '全部类型'}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar">
                    <select id="group-status">${options}</select>
                    <select id="group-scope">${scopeOptions}</select>
                    <input id="group-query" placeholder="团号或标题" value="${escapeHtml(state.groupQuery)}">
                    <button class="btn" onclick="App.filterGroups()">筛选</button>
                    <span class="spacer"></span>
                    <button class="btn primary" onclick="App.groupEditor(null)">新建拼单</button>
                </div>
                <table><thead><tr><th>团号</th><th>商品</th><th>类型</th><th>状态</th><th>总量 / MOQ</th><th>价格</th><th>截止</th><th></th></tr></thead>
                <tbody>${data.items.map((item) => `
                    <tr><td class="mono">${escapeHtml(item.groupNo)}</td>
                    <td>${escapeHtml(item.title)}</td><td>${badge(item.scope || 'OVERSEAS')}</td>
                    <td>${badge(item.status)} ${item.procurementPaused ? '<span class="badge red">采购暂停</span>' : ''}</td>
                    <td>${item.frozenTotalQty ?? item.totalQuantity} / ${item.moq} ${escapeHtml(item.unit)} ${item.moqReached ? '<span class="badge green">已达 MOQ</span>' : ''}</td>
                    <td>${money(item.priceAmount, item.currency)}</td>
                    <td class="muted">${fmtDate(item.deadlineAt, item.deadlineTimezone)}</td>
                    <td><a class="btn small" href="#/group-buys/${item.id}">管理</a></td></tr>`).join('') || '<tr><td colspan="8"><div class="empty">暂无拼单</div></td></tr>'}
                </tbody></table>
            </div>`;
    }

    function scopeLabel(value) {
        if (value === 'DOMESTIC') return '国内（中国）拼单';
        if (value === 'OVERSEAS') return '国外拼单';
        return value || '国外拼单';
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
        setTitle(group.title, `${group.groupNo} · ${scopeLabel(groupScope)} · 条款版本 V${group.termsVersion}`);
        const participantRows = (group.participants || []).map((item) => `
            <tr><td class="mono">${escapeHtml(item.customerCode || '')}</td><td>${escapeHtml(item.customerName || '')}</td>
            <td class="mono">${escapeHtml(item.demandNo || '')}</td><td>${item.quantity} ${escapeHtml(group.unit)}</td>
            <td>${badge(item.status)}</td><td class="muted">${fmtDate(item.updatedAt, group.deadlineTimezone)}</td>
            <td>${item.status === 'ACTIVE' && (group.status === 'CLOSED_PENDING_VERIFICATION' || group.status === 'FORMED')
                ? `<button class="btn small danger" onclick="App.approveWithdrawal(${group.id}, ${item.id})">登记撤回</button>` : ''}</td></tr>`).join('');
        const actions = group.allowedActions || [];
        $('#view').innerHTML = `
            <div class="flex"><a class="btn small" href="#/group-buys">← 返回列表</a><span class="spacer"></span>
                ${actions.includes('EDIT') ? `<button class="btn small" onclick="App.groupEditor(${group.id})">编辑草稿</button>` : ''}
                ${actions.includes('PUBLISH') ? `<button class="btn small primary" onclick="App.publishGroup(${group.id})">发布招募</button>` : ''}
                ${actions.includes('CANCEL') ? `<button class="btn small danger" onclick="App.cancelGroup(${group.id})">取消拼单</button>` : ''}
                ${actions.includes('SET_RESULT') ? `<button class="btn small primary" onclick="App.groupResult(${group.id})">公布结果</button>` : ''}
            </div>
            <div class="grid cols-4">
                <div class="stat"><span>当前有效总量</span><b>${group.totalQuantity} ${escapeHtml(group.unit)}</b><em>MOQ ${group.moq} · ${group.moqReached ? '已达标' : '未达标'}</em></div>
                <div class="stat"><span>有效参与客户</span><b>${group.participantCount}</b><em>单客户最小 ${group.minParticipantQty} · 步长 ${group.stepQty}</em></div>
                <div class="stat"><span>截止冻结量</span><b>${group.frozenTotalQty ?? '-'}</b><em>先冻结快照，再核实成团</em></div>
                <div class="stat"><span>当前有效拟采购量</span><b>${group.currentEffectiveQty ?? group.totalQuantity}</b><em>${group.procurementPaused ? '采购已暂停' : '按截止后撤回调整'}</em></div>
            </div>
            ${group.procurementPaused ? `<div class="notice warn">采购暂停：${escapeHtml(group.pauseReason || '')}</div>` : ''}
            <div class="grid cols-2">
                <div class="card">
                    <div class="card-head"><div><h3>固定条款</h3><div class="sub">发布后不可覆盖，改价/改截止需关闭原团新建</div></div>${badge(group.status)}</div>
                    <dl class="kv">
                        <dt>拼单类型</dt><dd>${badge(groupScope)}${domestic ? ' <span class="badge green">免邮费</span>' : ''}</dd>
                        <dt>SKU / 商品</dt><dd>${escapeHtml(group.skuCode || '-')} · ${escapeHtml(group.productName)}</dd>
                        <dt>规格</dt><dd>${escapeHtml(group.spec || '-')}</dd>
                        <dt>单位 / 步长</dt><dd>${escapeHtml(group.unit)} / ${group.stepQty}</dd>
                        <dt>团 MOQ / 单客最小</dt><dd>${group.moq} / ${group.minParticipantQty}</dd>
                        <dt>价格</dt><dd><b>${money(group.priceAmount, group.currency)}</b> / ${escapeHtml(group.unit)}</dd>
                        <dt>价格口径</dt><dd>${escapeHtml(group.priceTerms || '-')}</dd>
                        <dt>目的地</dt><dd>${domestic ? 'CN（中国，国内拼单）' : escapeHtml([group.destinationCountry, group.destinationDetail].filter(Boolean).join(' / '))}</dd>
                        <dt>邮费</dt><dd>${domestic ? '免邮费' : money(group.shippingFee ?? 0, group.currency)}</dd>
                        <dt>截止时间</dt><dd>${fmtDate(group.deadlineAt, group.deadlineTimezone)}（${escapeHtml(group.deadlineTimezone)}）</dd>
                        <dt>退出规则</dt><dd>${escapeHtml(group.exitRule || '-')}</dd>
                        <dt>失败处理</dt><dd>${escapeHtml(group.failureRule || '-')}</dd>
                        <dt>服务说明</dt><dd>${escapeHtml(group.serviceTerms || '-')}</dd>
                        <dt>结果</dt><dd>${badge(group.result)} ${escapeHtml(group.resultReason || '')}</dd>
                    </dl>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>参与明细</h3><div class="sub">仅供运营，客户侧不可见其他客户身份</div></div></div>
                    <table><thead><tr><th>客户</th><th>名称</th><th>需求</th><th>数量</th><th>状态</th><th>更新</th><th></th></tr></thead>
                    <tbody>${participantRows || '<tr><td colspan="7"><div class="empty">暂无参与</div></td></tr>'}</tbody></table>
                </div>
            </div>`;
    }

    async function groupEditor(id) {
        let group = null;
        if (id) group = await api(`/api/admin/group-buys/${id}`);
        const g = group || {
            scope: 'OVERSEAS',
            title: '', skuCode: '', productName: '', spec: '', unit: '台', stepQty: 20, moq: 100,
            minParticipantQty: 20, priceAmount: '', currency: 'USD', priceTerms: '达到团 MOQ 后的单价，含品控与目的地派送；税费另按 D05 确认。',
            destinationCountry: 'TR', destinationDetail: 'Istanbul', shippingFee: 0,
            deadlineAt: new Date(Date.now() + 7 * 86400000).toISOString(),
            deadlineTimezone: 'Europe/Istanbul', exitRule: '招募截止前可退出；截止后只能提交变更或取消申请。',
            failureRule: '未达 MOQ 或货源不可用则不成团，不生成采购单，不显示退款成功。',
            serviceTerms: '运营人工核实采购条件；成团不代表已付款或已锁货。'
        };
        const initialDomestic = g.scope === 'DOMESTIC';
        openModal({
            title: id ? '编辑拼单草稿' : '新建拼单',
            subtitle: '团 MOQ 与单客户最小参与量分别管理，数量必须符合步长；国内（中国）拼单免邮费',
            wide: true,
            body: `<div class="form-grid">
                <div class="full">
                    <span class="field-label">拼单类型</span>
                    <div class="scope-options">
                        <label class="checkline"><input type="radio" name="scope" value="DOMESTIC" ${initialDomestic ? 'checked' : ''}> 国内（中国）拼单</label>
                        <label class="checkline"><input type="radio" name="scope" value="OVERSEAS" ${initialDomestic ? '' : 'checked'}> 国外拼单</label>
                    </div>
                </div>
                <label class="full">团标题<input name="title" value="${escapeHtml(g.title)}" required></label>
                <label>SKU<input name="skuCode" value="${escapeHtml(g.skuCode || '')}"></label>
                <label>商品名称<input name="productName" value="${escapeHtml(g.productName)}" required></label>
                <label class="full">规格<textarea name="spec">${escapeHtml(g.spec || '')}</textarea></label>
                <label>单位<input name="unit" value="${escapeHtml(g.unit)}" required></label>
                <label>数量步长<input name="stepQty" type="number" step="1" value="${g.stepQty}" required></label>
                <label>团 MOQ<input name="moq" type="number" step="1" value="${g.moq}" required></label>
                <label>单客最小参与量<input name="minParticipantQty" type="number" step="1" value="${g.minParticipantQty}" required></label>
                <label>达到 MOQ 后单价<input name="priceAmount" type="number" step="0.01" value="${g.priceAmount}" required></label>
                <label>币种<input name="currency" value="${escapeHtml(g.currency)}" required></label>
                <label class="full">价格口径<textarea name="priceTerms">${escapeHtml(g.priceTerms || '')}</textarea></label>
                <label>目的国<input name="destinationCountry" value="${escapeHtml(initialDomestic ? 'CN' : g.destinationCountry)}" required></label>
                <label data-scope="overseas">目的地说明<input name="destinationDetail" value="${escapeHtml(g.destinationDetail || '')}"></label>
                <label data-scope="overseas">邮费（${escapeHtml(g.currency)}）<input name="shippingFee" type="number" step="0.01" min="0" value="${Number(g.shippingFee || 0)}"></label>
                <div class="full scope-note" data-scope="domestic">国内拼单免邮费：目的国固定为中国（CN），无需填写国际目的地与邮费。</div>
                <label>截止时间（${escapeHtml(g.deadlineTimezone)}）<input name="deadlineAt" type="datetime-local" value="${toZonedInput(new Date(g.deadlineAt), g.deadlineTimezone)}" required></label>
                <label>截止时区<input name="deadlineTimezone" value="${escapeHtml(g.deadlineTimezone)}" required></label>
                <label class="full">退出规则<textarea name="exitRule">${escapeHtml(g.exitRule || '')}</textarea></label>
                <label class="full">失败处理<textarea name="failureRule">${escapeHtml(g.failureRule || '')}</textarea></label>
                <label class="full">服务说明<textarea name="serviceTerms">${escapeHtml(g.serviceTerms || '')}</textarea></label>
            </div>`,
            submitText: id ? '保存条款' : '创建草稿',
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
                toast('拼单已保存');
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
        if (!confirm('发布后条款冻结，客户可开始登记。确认发布？')) return;
        try { await api(`/api/admin/group-buys/${id}/publish`, { method: 'POST' }); toast('拼单已发布'); route(); }
        catch (error) { toast(error.message, true); }
    }

    async function cancelGroup(id) {
        openModal({
            title: '取消拼单', subtitle: '取消后停止参与变更，原团不可重新打开',
            body: `<label>取消原因<textarea name="reason" required></textarea></label>`,
            submitText: '确认取消',
            onSubmit: async (fd) => {
                await api(`/api/admin/group-buys/${id}/cancel`, { method: 'POST', body: { reason: fd.get('reason') } });
                toast('拼单已取消'); closeModal(); route();
            }
        });
    }

    async function groupResult(id) {
        openModal({
            title: '公布拼单结果', subtitle: '达标仍需核实采购条件；失败不生成采购单',
            body: `<div class="form-grid">
                <label>结果<select name="formed"><option value="true">成团</option><option value="false">失败</option></select></label>
                <label class="full">原因说明<textarea name="reason" required placeholder="核实采购条件、供应商 MOQ 与有效客户意向"></textarea></label>
            </div>`,
            submitText: '确认公布',
            onSubmit: async (fd) => {
                await api(`/api/admin/group-buys/${id}/result`, {
                    method: 'POST', body: { formed: fd.get('formed') === 'true', reason: fd.get('reason') }
                });
                toast('结果已公布'); closeModal(); route();
            }
        });
    }

    async function approveWithdrawal(groupId, participationId) {
        openModal({
            title: '登记截止后撤回', subtitle: '截止快照不变；系统重新计算当前有效拟采购量',
            body: `<div class="form-grid">
                <label>撤回数量<input name="quantity" type="number" step="1" placeholder="留空表示全部撤回"></label>
                <label class="full">撤回原因<textarea name="reason" required></textarea></label>
            </div>`,
            submitText: '确认登记',
            onSubmit: async (fd) => {
                await api(`/api/admin/group-buys/${groupId}/participations/${participationId}/approve-withdrawal`, {
                    method: 'POST', body: {
                        reason: fd.get('reason'),
                        quantity: fd.get('quantity') ? Number(fd.get('quantity')) : null
                    }
                });
                toast('已登记撤回并重新计算有效量'); closeModal(); route();
            }
        });
    }

    /* ---------------- follow-ups ---------------- */

    async function pageFollowUps() {
        setTitle('采购跟进', '采购、品控、发运、交付分别留痕；状态不能替代资金事实');
        const query = new URLSearchParams();
        if (state.followStage) query.set('stage', state.followStage);
        query.set('size', '50');
        const data = await api(`/api/admin/follow-ups?${query}`);
        const options = ['', 'PENDING_VERIFICATION', 'PROCUREMENT', 'QC', 'SHIPPING', 'DELIVERED', 'CLOSED', 'CANCELLED']
            .map((value) => `<option value="${value}" ${state.followStage === value ? 'selected' : ''}>${value ? label(value) : '全部阶段'}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar"><select id="follow-stage">${options}</select>
                <button class="btn" onclick="App.filterFollowUps()">筛选</button><span class="spacer"></span><span class="pill">共 ${data.total} 条</span></div>
                <table><thead><tr><th>跟进单</th><th>客户</th><th>商品</th><th>数量</th><th>阶段</th><th>采购条件</th><th>更新</th><th></th></tr></thead>
                <tbody>${data.items.map((item) => `
                    <tr><td class="mono">${escapeHtml(item.orderNo)}</td><td>${escapeHtml(item.customerName || '')}</td>
                    <td>${escapeHtml(item.productName || '')}</td><td>${item.quantity} ${escapeHtml(item.unit || '')}</td>
                    <td>${badge(item.stage)}</td>
                    <td>${item.procurementBlocked ? '<span class="badge amber">条件未满足</span>' : '<span class="badge green">可推进</span>'}${item.qcBlocked ? ' <span class="badge red">品控异常</span>' : ''}</td>
                    <td class="muted">${fmtDate(item.updatedAt)}</td>
                    <td><a class="btn small" href="#/follow-ups/${item.id}">打开</a></td></tr>`).join('') || '<tr><td colspan="8"><div class="empty">暂无跟进单</div></td></tr>'}
                </tbody></table>
            </div>`;
    }

    function filterFollowUps() { state.followStage = $('#follow-stage').value; route(); }

    async function pageFollowUp(id) {
        const order = await api(`/api/admin/follow-ups/${id}`);
        setTitle(`跟进单 ${order.orderNo}`, `${order.customerName || ''} · ${order.productName || ''}`);
        const actions = order.allowedActions || [];
        const eventRows = order.events.map((event) => `
            <div class="timeline-item"><div class="timeline-dot"></div><div class="timeline-body">
                <b>${escapeHtml(label(event.toStage || event.action))}</b>
                <p>${escapeHtml(event.note || event.action)}</p>
                <span>${escapeHtml(event.operatorName)} · ${fmtDate(event.createdAt, order.customerTimezone)}</span>
            </div></div>`).join('') || '<div class="empty">暂无事件</div>';
        const exceptionRows = order.exceptions.map((item) => `
            <div class="list-item"><div><div class="t">${escapeHtml(item.caseNo)} ${badge(item.status)}</div>
            <div class="s">${escapeHtml(item.description)}</div></div>
            <a class="btn small" href="#/exceptions">处理</a></div>`).join('') || '<div class="empty">无异常</div>';
        const flag = (value) => value ? '<span class="badge green">是</span>' : '<span class="badge amber">否</span>';
        $('#view').innerHTML = `
            <div class="flex"><a class="btn small" href="#/follow-ups">← 返回</a><span class="spacer"></span>
                ${actions.includes('EDIT_RELEASE') ? `<button class="btn small" onclick="App.releaseEditor(${order.id})">登记核款/锁货/放行</button>` : ''}
                ${actions.includes('START_PROCUREMENT') ? `<button class="btn small primary" onclick="App.startProcurement(${order.id})">进入采购处理</button>` : ''}
                ${actions.includes('RECORD_QC') ? `<button class="btn small primary" onclick="App.qcEditor(${order.id})">录入品控</button>` : ''}
                ${actions.includes('SHIP') ? `<button class="btn small primary" onclick="App.shipEditor(${order.id})">登记发运</button>` : ''}
                ${actions.includes('DELIVER') ? `<button class="btn small" onclick="App.deliverOrder(${order.id})">登记交付</button>` : ''}
                ${actions.includes('CLOSE') ? `<button class="btn small" onclick="App.closeOrder(${order.id})">关闭订单</button>` : ''}
                ${actions.includes('CANCEL') ? `<button class="btn small danger" onclick="App.cancelOrder(${order.id})">取消</button>` : ''}
                ${actions.includes('ADD_EXCEPTION') ? `<button class="btn small" onclick="App.exceptionEditor(${order.id})">登记异常</button>` : ''}
            </div>
            <div class="grid cols-2">
                <div class="card">
                    <div class="card-head"><div><h3>已确认快照</h3><div class="sub">不随商品主数据修改而变化</div></div>${badge(order.stage)}</div>
                    <dl class="kv">
                        <dt>客户</dt><dd>${escapeHtml(order.customerName || '')}</dd>
                        <dt>商品</dt><dd>${escapeHtml(order.productName || '')}</dd>
                        <dt>规格</dt><dd>${escapeHtml(order.spec || '-')}</dd>
                        <dt>数量</dt><dd>${order.quantity} ${escapeHtml(order.unit || '')}</dd>
                        <dt>金额</dt><dd>${money(order.totalAmount, order.currency)}</dd>
                        <dt>来源</dt><dd>${escapeHtml(order.sourceType)} ${escapeHtml(order.groupNo || '')}</dd>
                        <dt>需求编号</dt><dd class="mono">${escapeHtml(order.demandNo || '')}</dd>
                        <dt>创建时间</dt><dd>${fmtDate(order.createdAt, order.customerTimezone)}</dd>
                        <dt>跟踪信息</dt><dd>${escapeHtml(order.carrier || '-')} ${escapeHtml(order.trackingNo || '')}</dd>
                        <dt>交付时间</dt><dd>${fmtDate(order.deliveredAt, order.customerTimezone)}</dd>
                    </dl>
                </div>
                <div class="card">
                    <div class="card-head"><div><h3>采购放行条件</h3><div class="sub">仅人工记录，不代表银行实收</div></div></div>
                    <dl class="kv">
                        <dt>采购政策</dt><dd>${order.procurementPolicyOk ? '<span class="badge green">已确认</span>' : '<span class="badge amber">未确认</span>'}</dd>
                        <dt>核款</dt><dd>${flag(order.paymentVerified)}</dd>
                        <dt>锁货</dt><dd>${flag(order.goodsLocked)}</dd>
                        <dt>采购放行</dt><dd>${flag(order.procurementReleased)}</dd>
                        <dt>品控结论</dt><dd>${badge(order.qcResult)} ${escapeHtml(order.qcNote || '')}</dd>
                        <dt>品控时间</dt><dd>${fmtDate(order.qcCheckedAt, order.customerTimezone)}</dd>
                        <dt>发运时间</dt><dd>${fmtDate(order.shippedAt, order.customerTimezone)}</dd>
                        <dt>关闭时间</dt><dd>${fmtDate(order.closedAt, order.customerTimezone)}</dd>
                    </dl>
                    ${order.snapshotJson ? `<div class="section-title">快照原文</div><pre class="mono pre" style="max-height:180px;overflow:auto;background:#fafbfe;padding:10px;border-radius:8px">${escapeHtml(order.snapshotJson)}</pre>` : ''}
                </div>
            </div>
            <div class="grid cols-2">
                <div class="card"><div class="card-head"><div><h3>处理记录</h3></div></div><div class="timeline">${eventRows}</div></div>
                <div class="card"><div class="card-head"><div><h3>关联异常</h3></div></div><div class="list">${exceptionRows}</div></div>
            </div>`;
    }

    function releaseEditor(id) {
        openModal({
            title: '登记采购放行条件', subtitle: '仅记录人工核实结果，不证明资金已到账',
            body: `<div class="form-grid">
                <label class="checkline"><input type="checkbox" name="paymentVerified"> 已人工核实收款</label>
                <label class="checkline"><input type="checkbox" name="goodsLocked"> 已锁货</label>
                <label class="checkline"><input type="checkbox" name="procurementReleased"> 满足采购放行条件</label>
                <label class="full">说明<textarea name="note"></textarea></label>
            </div>`,
            submitText: '保存',
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/release`, {
                    method: 'POST', body: {
                        paymentVerified: fd.get('paymentVerified') === 'on',
                        goodsLocked: fd.get('goodsLocked') === 'on',
                        procurementReleased: fd.get('procurementReleased') === 'on',
                        note: fd.get('note')
                    }
                });
                toast('放行条件已记录'); closeModal(); route();
            }
        });
    }

    async function startProcurement(id) {
        const note = prompt('确认采购放行条件已满足，进入采购处理中。可填写说明：');
        if (note === null) return;
        try {
            await api(`/api/admin/follow-ups/${id}/start-procurement`, { method: 'POST', body: { note } });
            toast('已进入采购处理中'); route();
        } catch (error) { toast(error.message, true); }
    }

    function qcEditor(id) {
        openModal({
            title: '录入品控结果', subtitle: '不合格将自动生成质量异常并禁止发运',
            body: `<div class="form-grid">
                <label>结论<select name="result"><option value="PASS">合格</option><option value="FAIL">不合格</option></select></label>
                <label class="full">说明<textarea name="note" placeholder="检查时间、项目、结论，可补充附件"></textarea></label>
            </div>`,
            submitText: '保存品控结果',
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/qc`, {
                    method: 'POST', body: { result: fd.get('result'), note: fd.get('note') }
                });
                toast('品控结果已记录'); closeModal(); route();
            }
        });
    }

    function shipEditor(id) {
        openModal({
            title: '登记发运', subtitle: '无承运商接口时仅展示运营人工更新时间',
            body: `<div class="form-grid">
                <label>物流方式<input name="carrier" required placeholder="空运 / 海运 / 卡航"></label>
                <label>运单号<input name="trackingNo" required></label>
                <label>发运时间<input name="shippedAt" type="datetime-local" value="${toLocalInput(new Date())}"></label>
                <label class="full">说明<textarea name="note"></textarea></label>
            </div>`,
            submitText: '确认发运',
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/ship`, {
                    method: 'POST', body: {
                        carrier: fd.get('carrier'), trackingNo: fd.get('trackingNo'),
                        shippedAt: fromLocalInput(fd.get('shippedAt')), note: fd.get('note')
                    }
                });
                toast('发运已登记'); closeModal(); route();
            }
        });
    }

    function deliverOrder(id) {
        openModal({
            title: '登记交付', subtitle: '记录交付证据后进入已交付，关闭需另行确认',
            body: `<label>交付说明<textarea name="note"></textarea></label>`,
            submitText: '确认交付',
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/deliver`, { method: 'POST', body: { note: fd.get('note') } });
                toast('已登记交付'); closeModal(); route();
            }
        });
    }

    function closeOrder(id) {
        openModal({
            title: '关闭跟进单', subtitle: '按 D07 验收与售后条件确认后关闭',
            body: `<label>关闭说明<textarea name="note"></textarea></label>`,
            submitText: '确认关闭',
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/close`, { method: 'POST', body: { note: fd.get('note') } });
                toast('跟进单已关闭'); closeModal(); route();
            }
        });
    }

    function cancelOrder(id) {
        openModal({
            title: '取消跟进单', subtitle: '取消不等于退款成功，资金事项按 D06 线下处理',
            body: `<label>取消原因<textarea name="reason" required></textarea></label>`,
            submitText: '确认取消',
            onSubmit: async (fd) => {
                await api(`/api/admin/follow-ups/${id}/cancel`, { method: 'POST', body: { reason: fd.get('reason') } });
                toast('跟进单已取消'); closeModal(); route();
            }
        });
    }

    async function exceptionEditor(followUpId) {
        openModal({
            title: '登记异常', subtitle: '异常独立标记，不抹去当前采购阶段',
            body: `<div class="form-grid">
                <label>类型<select name="type">
                    <option value="OUT_OF_STOCK">缺货</option><option value="SPEC_CHANGE">规格变更</option>
                    <option value="PRICE_DISPUTE">价格争议</option><option value="LOGISTICS_DELAY">物流延误</option>
                    <option value="QUALITY_ISSUE">质量问题</option><option value="CANCELLATION">取消申请</option>
                    <option value="OTHER">其他</option></select></label>
                <label class="full">问题描述<textarea name="description" required></textarea></label>
            </div>`,
            submitText: '提交',
            onSubmit: async (fd) => {
                await api('/api/admin/exceptions', {
                    method: 'POST', body: { type: fd.get('type'), description: fd.get('description'), followUpId }
                });
                toast('异常已登记'); closeModal(); route();
            }
        });
    }

    /* ---------------- exceptions ---------------- */

    async function pageExceptions() {
        setTitle('异常与取消', '缺货、变更、延误、质量与取消申请集中处理');
        const query = new URLSearchParams();
        if (state.exceptionStatus) query.set('status', state.exceptionStatus);
        query.set('size', '50');
        const data = await api(`/api/admin/exceptions?${query}`);
        const options = ['', 'OPEN', 'IN_PROGRESS', 'RESOLVED']
            .map((value) => `<option value="${value}" ${state.exceptionStatus === value ? 'selected' : ''}>${value ? label(value) : '全部状态'}</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar"><select id="exception-status">${options}</select>
                <button class="btn" onclick="App.filterExceptions()">筛选</button><span class="spacer"></span>
                <span class="pill">共 ${data.total} 条</span></div>
                <table><thead><tr><th>编号</th><th>类型</th><th>客户</th><th>描述</th><th>状态</th><th>决策</th><th>创建</th><th></th></tr></thead>
                <tbody>${data.items.map((item) => `
                    <tr><td class="mono">${escapeHtml(item.caseNo)}</td><td>${escapeHtml(item.type)}</td>
                    <td>${escapeHtml(item.customerName || '')}</td><td>${escapeHtml(item.description)}</td>
                    <td>${badge(item.status)}</td><td>${badge(item.customerDecision)}</td>
                    <td class="muted">${fmtDate(item.createdAt)}</td>
                    <td><button class="btn small" onclick="App.exceptionDetail(${item.id})">处理</button></td></tr>`).join('') || '<tr><td colspan="8"><div class="empty">暂无异常</div></td></tr>'}
                </tbody></table>
            </div>`;
    }

    function filterExceptions() { state.exceptionStatus = $('#exception-status').value; route(); }

    async function exceptionDetail(id) {
        const item = await api(`/api/admin/exceptions/${id}`);
        openModal({
            title: `异常 ${item.caseNo}`,
            subtitle: `${item.customerName || ''} · ${item.type} · 当前 ${label(item.status)}`,
            wide: true,
            body: `
                <div class="notice ${item.status === 'RESOLVED' ? '' : 'warn'}">${escapeHtml(item.description)}</div>
                <div class="grid cols-2" style="margin-top:16px">
                    <dl class="kv"><dt>客户决策</dt><dd>${badge(item.customerDecision)}</dd>
                    <dt>客户反馈</dt><dd>${escapeHtml(item.customerFeedback || '-')}</dd>
                    <dt>关联需求</dt><dd class="mono">${escapeHtml(item.demandNo || '-')}</dd>
                    <dt>负责人</dt><dd>${escapeHtml(item.ownerName || '-')}</dd></dl>
                    <dl class="kv"><dt>提出方案</dt><dd>${escapeHtml(item.proposedSolution || '-')}</dd>
                    <dt>涉及条款变化</dt><dd>${item.solutionChangedTerms ? '<span class="badge amber">是，需重新确认快照</span>' : '否'}</dd>
                    <dt>结论</dt><dd>${escapeHtml(item.resolution || '-')}</dd>
                    <dt>解决时间</dt><dd>${fmtDate(item.resolvedAt)}</dd></dl>
                </div>
                ${item.status !== 'RESOLVED' ? `
                <div class="divider"></div>
                <form id="resolve-form"><div class="form-grid">
                    <label class="full">处理方案（对客）<textarea name="solution" placeholder="替代商品 / 减量 / 取消 / 延误说明；涉及金额、数量、商品变化必须重新出报价版本">${escapeHtml(item.proposedSolution || '')}</textarea></label>
                    <label class="full">内部结论<textarea name="resolution"></textarea></label>
                    <label class="checkline"><input type="checkbox" name="changedTerms"> 方案涉及商品、金额、数量或费用变化</label>
                    <label>状态<select name="status"><option value="IN_PROGRESS">处理中</option><option value="RESOLVED">已解决</option></select></label>
                </div>
                <div class="modal-actions"><button class="btn" type="button" onclick="App.closeModal()">关闭</button>
                <button class="btn primary" type="submit">保存处理</button></div></form>
                ` : `<div class="modal-actions"><button class="btn" type="button" onclick="App.closeModal()">关闭</button></div>`}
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
                toast('异常处理已保存'); closeModal(); route();
            } catch (error) { toast(error.message, true); }
        });
    }

    /* ---------------- customers & users ---------------- */

    async function pageCustomers() {
        setTitle('客户主体', '一个主体先绑定一个登录账号；停用不删除历史');
        const customers = await api('/api/admin/customers');
        $('#view').innerHTML = `
            <div class="card">
                <div class="card-head"><div><h3>客户主体</h3><div class="sub">受控开户，无自助注册</div></div>
                <button class="btn primary" onclick="App.customerEditor()">新建客户主体</button></div>
                <table><thead><tr><th>编号</th><th>名称</th><th>联系人</th><th>国家</th><th>客群</th><th>状态</th><th>账号</th><th></th></tr></thead>
                <tbody>${customers.map((entry) => `
                    <tr><td class="mono">${escapeHtml(entry.customer.code)}</td><td>${escapeHtml(entry.customer.name)}</td>
                    <td>${escapeHtml(entry.customer.contactName || '-')}<div class="muted">${escapeHtml(entry.customer.contactChannel || '')}</div></td>
                    <td>${escapeHtml(entry.customer.country)}</td><td>${escapeHtml(entry.customer.segment)}</td>
                    <td>${entry.customer.status === 'ACTIVE' ? '<span class="badge green">启用</span>' : '<span class="badge red">停用</span>'}</td>
                    <td>${entry.users.map((u) => escapeHtml(u.username)).join(', ') || '<span class="badge amber">未开户</span>'}</td>
                    <td><button class="btn small" onclick="App.toggleCustomer(${entry.customer.id}, '${entry.customer.status}')">${entry.customer.status === 'ACTIVE' ? '停用' : '启用'}</button>
                    <a class="btn small" href="#/users">账号</a></td></tr>`).join('') || '<tr><td colspan="8"><div class="empty">暂无客户</div></td></tr>'}
                </tbody></table>
            </div>`;
    }

    function customerEditor() {
        openModal({
            title: '新建客户主体', subtitle: '客户只能访问归属自身的数据',
            body: `<div class="form-grid">
                <label>主体编号<input name="code" required placeholder="TR-XXX"></label>
                <label>主体名称<input name="name" required></label>
                <label>联系人<input name="contactName"></label>
                <label>联系渠道<input name="contactChannel" placeholder="WhatsApp / 电话 / 邮箱"></label>
                <label>国家<input name="country" value="TR" required></label>
                <label>客群<select name="segment"><option value="MID_SELLER">中型卖家</option><option value="SMALL_B">小 B</option></select></label>
                <label>展示时区<input name="timezone" value="Europe/Istanbul"></label>
            </div>`,
            submitText: '创建',
            onSubmit: async (fd) => {
                await api('/api/admin/customers', { method: 'POST', body: {
                    code: fd.get('code'), name: fd.get('name'), contactName: fd.get('contactName'),
                    contactChannel: fd.get('contactChannel'), country: fd.get('country'),
                    segment: fd.get('segment'), timezone: fd.get('timezone')
                }});
                toast('客户主体已创建'); closeModal(); route();
            }
        });
    }

    async function toggleCustomer(id, current) {
        const target = current === 'ACTIVE' ? 'DISABLED' : 'ACTIVE';
        if (!confirm(target === 'DISABLED' ? '停用后该主体下账号无法登录，历史保留。确认？' : '确认启用？')) return;
        try {
            await api(`/api/admin/customers/${id}/status`, { method: 'POST', body: { status: target, reason: '运营后台操作' } });
            toast('状态已更新'); route();
        } catch (error) { toast(error.message, true); }
    }

    async function pageUsers() {
        setTitle('账号权限', '客户/采购运营/管理员；停用立即阻断登录');
        const [users, customers] = await Promise.all([api('/api/admin/users'), api('/api/admin/customers')]);
        const customerOptions = customers.map((entry) => `<option value="${entry.customer.id}">${escapeHtml(entry.customer.name)}（${escapeHtml(entry.customer.code)}）</option>`).join('');
        $('#view').innerHTML = `
            <div class="card">
                <div class="card-head"><div><h3>平台账号</h3><div class="sub">角色决定接口访问边界，附件下载同样鉴权</div></div>
                <button class="btn primary" onclick="App.userEditor()">新建账号</button></div>
                <table><thead><tr><th>登录名</th><th>显示名称</th><th>角色</th><th>客户主体</th><th>状态</th><th>最近登录</th><th></th></tr></thead>
                <tbody>${users.map((user) => `
                    <tr><td class="mono">${escapeHtml(user.username)}</td><td>${escapeHtml(user.displayName)}</td>
                    <td>${escapeHtml(user.role)}</td><td>${user.customerId ? customers.find((c) => c.customer.id === user.customerId)?.customer.name || user.customerId : '-'}</td>
                    <td>${user.status === 'ACTIVE' ? '<span class="badge green">启用</span>' : '<span class="badge red">停用</span>'}</td>
                    <td class="muted">-</td>
                    <td><button class="btn small" onclick="App.toggleUser(${user.id}, '${user.status}')">${user.status === 'ACTIVE' ? '停用' : '启用'}</button>
                    <button class="btn small" onclick="App.resetPassword(${user.id})">重置密码</button></td></tr>`).join('')}
                </tbody></table>
                <div class="notice" style="margin-top:14px">演示账号：admin / admin123，operator / operator123，customer1 / customer123，customer2 / customer123。生产环境请立即修改。</div>
            </div>`;
        // keep customer options available for the modal
        state.customerOptions = customerOptions;
    }

    function userEditor() {
        openModal({
            title: '新建账号', subtitle: '客户账号必须绑定客户主体',
            body: `<div class="form-grid">
                <label>登录名<input name="username" required></label>
                <label>显示名称<input name="displayName" required></label>
                <label>初始密码<input name="password" type="password" minlength="8" required></label>
                <label>角色<select name="role"><option value="CUSTOMER">客户</option><option value="OPERATOR">采购运营</option><option value="ADMIN">管理员</option></select></label>
                <label class="full">客户主体<select name="customerId"><option value="">运营/管理员不绑定</option>${state.customerOptions || ''}</select></label>
            </div>`,
            submitText: '创建账号',
            onSubmit: async (fd) => {
                await api('/api/admin/users', { method: 'POST', body: {
                    username: fd.get('username'), password: fd.get('password'), displayName: fd.get('displayName'),
                    role: fd.get('role'), customerId: fd.get('customerId') ? Number(fd.get('customerId')) : null
                }});
                toast('账号已创建'); closeModal(); route();
            }
        });
    }

    async function toggleUser(id, current) {
        const target = current === 'ACTIVE' ? 'DISABLED' : 'ACTIVE';
        if (!confirm(target === 'DISABLED' ? '停用后该账号立即无法登录，确认？' : '确认启用？')) return;
        try {
            await api(`/api/admin/users/${id}/status`, { method: 'POST', body: { status: target, reason: '运营后台操作' } });
            toast('状态已更新'); route();
        } catch (error) { toast(error.message, true); }
    }

    function resetPassword(id) {
        openModal({
            title: '重置密码', subtitle: '至少 8 位；重置不会解除停用',
            body: `<label>新密码<input name="password" type="password" minlength="8" required></label>`,
            submitText: '确认重置',
            onSubmit: async (fd) => {
                await api(`/api/admin/users/${id}/reset-password`, { method: 'POST', body: { password: fd.get('password') } });
                toast('密码已重置'); closeModal();
            }
        });
    }

    /* ---------------- metrics / audit / settings ---------------- */

    async function pageMetrics() {
        setTitle('试点指标', '按固定批次与观察期口径计算，不设未确认目标值');
        const data = await api('/api/admin/metrics');
        $('#view').innerHTML = `
            <div class="grid cols-4">
                <div class="stat"><span>需求总数</span><b>${data.totalDemands}</b><em>演示数据单独标记后可排除</em></div>
                <div class="stat"><span>可报价需求</span><b>${data.quotableDemands}</b><em>规格/数量/单位/目的地齐全</em></div>
                <div class="stat"><span>已发出正式报价</span><b>${data.quotedDemands}</b><em>预算估算不计入</em></div>
                <div class="stat"><span>方案已接受</span><b>${data.acceptedDemands}</b><em>改价不重复计需求</em></div>
            </div>
            <div class="card">
                <div class="card-head"><div><h3>指标口径</h3><div class="sub">拼单达标与成团分开统计；实际采购与意向确认分开</div></div></div>
                <table><thead><tr><th>指标</th><th>分子</th><th>分母</th><th>比率</th></tr></thead>
                <tbody>${data.metrics.map((item) => `<tr><td>${escapeHtml(item.label)}</td><td>${item.numerator}</td>
                    <td>${item.denominator}</td><td>${item.rate === null ? '-' : (item.rate * 100).toFixed(1) + '%'}</td></tr>`).join('')}</tbody></table>
            </div>
            <div class="notice">拼单已截止 ${data.closedGroups} 个，其中达标 ${data.moqReachedGroups} 个、成团 ${data.formedGroups} 个；跟进单 ${data.followUps} 张，有采购记录 ${data.procuredFollowUps} 张。</div>`;
    }

    async function pageAudit() {
        setTitle('审计日志', '关键动作可追溯到操作者、时间、对象与版本');
        const data = await api(`/api/admin/audit-logs?size=100${state.auditQuery ? '&objectType=' + encodeURIComponent(state.auditQuery) : ''}`);
        $('#view').innerHTML = `
            <div class="card">
                <div class="toolbar"><input id="audit-query" placeholder="对象类型，如 DEMAND / QUOTE / GROUP_BUY" value="${escapeHtml(state.auditQuery)}">
                <button class="btn" onclick="App.filterAudit()">筛选</button><span class="spacer"></span><span class="pill">最近 ${data.total} 条</span></div>
                <table><thead><tr><th>时间</th><th>操作者</th><th>动作</th><th>对象</th><th>说明</th><th></th></tr></thead>
                <tbody>${data.items.map((item) => `
                    <tr><td class="muted">${fmtDate(item.createdAt)}</td><td>${escapeHtml(item.actorName || '-')}</td>
                    <td class="mono">${escapeHtml(item.action)}</td><td class="mono">${escapeHtml(item.objectType)}#${item.objectId || ''}</td>
                    <td>${escapeHtml(item.extra || '')}</td>
                    <td><button class="btn small" onclick="App.auditDetail(${item.id})">详情</button></td></tr>`).join('') || '<tr><td colspan="6"><div class="empty">暂无日志</div></td></tr>'}
                </tbody></table>
            </div>`;
        state.auditCache = data.items;
    }

    function filterAudit() { state.auditQuery = $('#audit-query').value.trim(); route(); }

    function auditDetail(id) {
        const item = (state.auditCache || []).find((entry) => entry.id === id);
        if (!item) return;
        openModal({
            title: `审计 ${item.action}`,
            subtitle: `${item.objectType}#${item.objectId} · ${item.actorName} · ${fmtDate(item.createdAt)}`,
            body: `<div class="section-title">变更前</div><pre class="mono pre">${escapeHtml(item.beforeJson || '-')}</pre>
                <div class="section-title">变更后</div><pre class="mono pre">${escapeHtml(item.afterJson || '-')}</pre>
                <div class="section-title">上下文</div><p>${escapeHtml(item.extra || '-')} · IP ${escapeHtml(item.ip || '-')}</p>`,
            noForm: true
        });
    }

    async function pageSettings() {
        setTitle('系统设置', '未决业务政策集中配置，未确认时相关动作被禁止');
        const values = await api('/api/admin/settings');
        $('#view').innerHTML = `
            <div class="card" style="max-width:840px">
                <div class="card-head"><div><h3>业务政策</h3><div class="sub">对应 PRD D05/D06 采购放行与资金流程</div></div></div>
                <form id="settings-form">
                    <div class="form-grid">
                        <label class="checkline full"><input type="checkbox" name="configured" ${values['procurement.policy.configured'] === 'true' ? 'checked' : ''}> 采购政策已配置（允许满足条件的跟进单标记已采购）</label>
                        <label class="full">采购政策说明<textarea name="note">${escapeHtml(values['procurement.policy.note'] || '')}</textarea></label>
                        <label class="full">平台名称<input name="platformName" value="${escapeHtml(values['platform.name'] || '锐采 RiPick')}"></label>
                    </div>
                    <div class="modal-actions"><button class="btn primary" type="submit">保存设置</button></div>
                </form>
                <div class="notice warn" style="margin-top:16px">未配置采购政策时，系统拒绝把跟进单推进到“采购处理中”，避免以页面状态代替真实资金与采购条件。</div>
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
                toast('设置已保存'); route();
            } catch (error) { toast(error.message, true); }
        });
    }

    /* ---------------- modal / boot ---------------- */

    function openModal({ title, subtitle, body, submitText, onSubmit, wide, noForm }) {
        const root = $('#modal-root');
        root.innerHTML = `
            <div class="modal-backdrop" onclick="if(event.target===this)App.closeModal()">
                <div class="modal ${wide ? 'wide' : ''}">
                    <h2>${escapeHtml(title)}</h2>
                    <div class="modal-sub">${escapeHtml(subtitle || '')}</div>
                    ${noForm ? body : `<form id="modal-form">
                        ${body}
                        <div class="modal-actions">
                            <button class="btn" type="button" onclick="App.closeModal()">取消</button>
                            <button class="btn primary" type="submit">${escapeHtml(submitText || '保存')}</button>
                        </div>
                    </form>`}
                </div>
            </div>`;
        const form = $('#modal-form');
        if (!noForm && onSubmit) {
            form.addEventListener('submit', async (event) => {
                event.preventDefault();
                const button = form.querySelector('button[type="submit"]');
                if (button) { button.disabled = true; button.textContent = '处理中…'; }
                try {
                    await onSubmit(new FormData(form));
                } catch (error) {
                    toast(error.message, true);
                    if (button) { button.disabled = false; button.textContent = submitText || '保存'; }
                }
            });
        }
    }

    function closeModal() {
        $('#modal-root').innerHTML = '';
    }

    function filterFollowUpsAlias() { filterFollowUps(); }

    function boot() {
        $('#login-form').addEventListener('submit', login);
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
        boot, logout, refresh: route,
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
