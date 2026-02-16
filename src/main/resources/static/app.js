// ===== API Base URL =====
const API = '';

// ===== Navigation =====
function showSection(name) {
    document.querySelectorAll('.section').forEach(s => s.classList.remove('active'));
    document.querySelectorAll('.nav-link').forEach(l => l.classList.remove('active'));
    document.getElementById('section-' + name).classList.add('active');
    document.querySelector(`[data-section="${name}"]`).classList.add('active');

    // Load data for each section
    if (name === 'dashboard') loadDashboard();
    else if (name === 'subnets') loadSubnets();
    else if (name === 'ips') populateSubnetDropdown();
    else if (name === 'audit') loadAudit();
}

// ===== Toast Notifications =====
function toast(msg, type = 'success') {
    const container = document.getElementById('toast-container');
    const t = document.createElement('div');
    t.className = `toast ${type}`;
    const icon = type === 'success' ? '✓' : type === 'error' ? '✕' : 'ℹ';
    t.innerHTML = `<span style="font-size:1.1rem">${icon}</span> ${msg}`;
    container.appendChild(t);
    setTimeout(() => { t.style.opacity = '0'; t.style.transform = 'translateX(40px)'; setTimeout(() => t.remove(), 300); }, 3500);
}

// ===== Modal Helpers =====
function openModal(id) { document.getElementById(id).classList.add('open'); }
function closeModal(id) { document.getElementById(id).classList.remove('open'); }

// ===== API Helpers =====
async function api(path, opts = {}) {
    try {
        const res = await fetch(API + path, {
            headers: { 'Content-Type': 'application/json', ...opts.headers },
            ...opts
        });
        const text = await res.text();
        const data = text ? JSON.parse(text) : null;
        if (!res.ok) {
            throw new Error(data?.message || `Error ${res.status}`);
        }
        return data;
    } catch (err) {
        toast(err.message, 'error');
        throw err;
    }
}

// ===== DASHBOARD =====
async function loadDashboard() {
    try {
        const subnets = await api('/api/subnets?size=100');
        const audit = await api('/api/history?size=8');

        const subnetList = subnets.content || [];
        let totalIps = 0, usedIps = 0, availIps = 0;
        subnetList.forEach(s => {
            totalIps += s.totalIps || 0;
            usedIps += s.usedIps || 0;
            availIps += s.availableIps || 0;
        });

        // Stats
        document.getElementById('dashboard-stats').innerHTML = `
            <div class="stat-card">
                <div class="stat-icon blue"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 6h16M4 12h16M4 18h16"/></svg></div>
                <div class="stat-value">${subnetList.length}</div>
                <div class="stat-label">Total Subnets</div>
            </div>
            <div class="stat-card">
                <div class="stat-icon purple"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M12 2v4M12 18v4"/></svg></div>
                <div class="stat-value">${totalIps.toLocaleString()}</div>
                <div class="stat-label">Total IP Capacity</div>
            </div>
            <div class="stat-card">
                <div class="stat-icon blue"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M22 11.08V12a10 10 0 11-5.93-9.14"/><polyline points="22,4 12,14.01 9,11.01"/></svg></div>
                <div class="stat-value">${usedIps}</div>
                <div class="stat-label">Allocated IPs</div>
            </div>
            <div class="stat-card">
                <div class="stat-icon green"><svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="18" height="18" rx="2"/><line x1="12" y1="8" x2="12" y2="16"/><line x1="8" y1="12" x2="16" y2="12"/></svg></div>
                <div class="stat-value">${availIps.toLocaleString()}</div>
                <div class="stat-label">Available IPs</div>
            </div>
        `;

        // Utilization bars
        let utilHtml = '';
        subnetList.forEach(s => {
            const pct = s.utilizationPercentage || 0;
            const isHigh = pct > 75;
            utilHtml += `
                <div class="util-row">
                    <div class="util-label">${s.cidr}</div>
                    <div class="util-bar-wrap">
                        <div class="util-bar ${isHigh ? 'high' : ''}" style="width: ${Math.max(pct, 1)}%"></div>
                    </div>
                    <div class="util-pct">${pct}%</div>
                </div>
            `;
        });
        document.getElementById('utilization-bars').innerHTML = utilHtml || '<p style="color:var(--text-muted)">No subnets yet. Create one to get started!</p>';

        // Recent activity
        const events = audit.content || [];
        let actHtml = '';
        events.forEach(e => {
            const actionClass = 'action-' + (e.actionType || '').toLowerCase();
            const time = formatTime(e.timestamp);
            actHtml += `
                <div class="util-row">
                    <span class="action-badge ${actionClass}">${e.actionType}</span>
                    <span style="min-width:140px;font-family:monospace">${e.ipAddress || '—'}</span>
                    <span style="min-width:160px;font-family:monospace;color:var(--text-muted)">${e.subnetCidr}</span>
                    <span style="flex:1;color:var(--text-muted)">${e.hostname || e.details || ''}</span>
                    <span style="color:var(--text-muted);font-size:0.82rem">${time}</span>
                </div>
            `;
        });
        document.getElementById('recent-activity').innerHTML = actHtml || '<p style="color:var(--text-muted)">No activity yet.</p>';
    } catch (e) { /* toast already shown */ }
}

// ===== SUBNETS =====
async function loadSubnets() {
    try {
        const tag = document.getElementById('subnet-filter-tag')?.value.trim();
        const desc = document.getElementById('subnet-filter-desc')?.value.trim();
        const min = document.getElementById('subnet-filter-min')?.value;
        const max = document.getElementById('subnet-filter-max')?.value;

        const params = new URLSearchParams({ size: '100' });
        if (tag) params.set('tag', tag);
        if (desc) params.set('description', desc);
        if (min) params.set('utilizationMin', min);
        if (max) params.set('utilizationMax', max);

        // If searching by utilization, we need to search networks
        let endpoint = '/api/subnets';
        if (min || max || tag || desc) {
            endpoint = '/api/search/networks';
        }

        const data = await api(`${endpoint}?${params}`);
        const subnets = data.content || [];
        const tbody = document.getElementById('subnets-tbody');
        tbody.innerHTML = '';
        subnets.forEach(s => {
            const pct = s.utilizationPercentage || 0;
            const pctColor = pct > 75 ? 'var(--red)' : pct > 40 ? 'var(--yellow)' : 'var(--green)';
            tbody.innerHTML += `
                <tr>
                    <td style="font-weight:600">${s.cidr}</td>
                    <td>${s.networkAddress}</td>
                    <td style="font-family:monospace;font-size:0.82rem">${s.firstUsableIp} – ${s.lastUsableIp}</td>
                    <td>
                        <div style="display:flex;align-items:center;gap:8px">
                            <div class="util-bar-wrap" style="width:80px;height:6px">
                                <div class="util-bar ${pct > 75 ? 'high' : ''}" style="width:${Math.max(pct, 2)}%"></div>
                            </div>
                            <span style="font-weight:600;color:${pctColor}">${pct}%</span>
                        </div>
                        <span style="font-size:0.75rem;color:var(--text-muted)">${s.usedIps || 0}/${s.totalIps}</span>
                    </td>
                    <td>${s.description || '—'}</td>
                    <td>${renderTags(s.tags)}</td>
                    <td>
                        <button class="btn btn-danger btn-sm" onclick="deleteSubnet(${s.id}, '${s.cidr}')">Delete</button>
                    </td>
                </tr>
            `;
        });
        if (subnets.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:var(--text-muted);padding:40px">No subnets found.</td></tr>';
        }
    } catch (e) { /* toast already shown */ }
}

function clearSubnetFilters() {
    document.getElementById('subnet-filter-tag').value = '';
    document.getElementById('subnet-filter-desc').value = '';
    document.getElementById('subnet-filter-min').value = '';
    document.getElementById('subnet-filter-max').value = '';
    loadSubnets();
}

async function createSubnet() {
    const cidr = document.getElementById('new-cidr').value.trim();
    const desc = document.getElementById('new-desc').value.trim();
    const tags = document.getElementById('new-tags').value.trim();
    if (!cidr) { toast('CIDR is required', 'error'); return; }
    try {
        await api('/api/subnets', {
            method: 'POST',
            body: JSON.stringify({ cidr, description: desc, tags })
        });
        toast(`Subnet ${cidr} created successfully!`);
        closeModal('create-subnet-modal');
        document.getElementById('new-cidr').value = '';
        document.getElementById('new-desc').value = '';
        document.getElementById('new-tags').value = '';
        loadSubnets();
    } catch (e) { /* toast already shown */ }
}

async function deleteSubnet(id, cidr) {
    if (!confirm(`Delete subnet ${cidr}? This cannot be undone.`)) return;
    try {
        await api(`/api/subnets/${id}`, { method: 'DELETE' });
        toast(`Subnet ${cidr} deleted`);
        loadSubnets();
    } catch (e) { /* toast already shown */ }
}

// ===== IP ADDRESSES =====
async function populateSubnetDropdown() {
    try {
        const data = await api('/api/subnets?size=100');
        const subnets = data.content || [];
        const select = document.getElementById('ip-subnet-select');
        // Preserve current selection
        const currentVal = select.value;
        select.innerHTML = '<option value="">Select a subnet...</option>';
        subnets.forEach(s => {
            select.innerHTML += `<option value="${s.id}">${s.cidr} — ${s.description || 'No description'} (${s.usedIps || 0}/${s.totalIps})</option>`;
        });
        if (currentVal) select.value = currentVal;
        // Enable allocate button only when a subnet is selected
        document.getElementById('btn-allocate').disabled = !select.value;
    } catch (e) { /* toast already shown */ }
}

async function loadIps() {
    const subnetId = document.getElementById('ip-subnet-select').value;
    const card = document.getElementById('ip-list-card');
    const empty = document.getElementById('ip-empty');
    const allocBtn = document.getElementById('btn-allocate');

    if (!subnetId) {
        card.style.display = 'none';
        empty.style.display = 'flex';
        allocBtn.disabled = true;
        return;
    }

    allocBtn.disabled = false;
    try {
        const subnet = await api(`/api/subnets/${subnetId}`);
        const data = await api(`/api/subnets/${subnetId}/ips?size=200`);
        const ips = data.content || [];

        document.getElementById('ip-subnet-title').textContent = subnet.cidr;
        const pct = subnet.utilizationPercentage || 0;
        document.getElementById('ip-subnet-info').innerHTML =
            `<span>${subnet.usedIps || 0} allocated</span> · <span>${subnet.availableIps || 0} available</span> · <span style="font-weight:600;color:${pct > 75 ? 'var(--red)' : 'var(--green)'}">${pct}% used</span>`;

        const tbody = document.getElementById('ips-tbody');
        tbody.innerHTML = '';
        ips.forEach(ip => {
            const statusClass = ip.status === 'ALLOCATED' ? 'badge-allocated' : 'badge-available';
            tbody.innerHTML += `
                <tr>
                    <td style="font-family:monospace;font-weight:600">${ip.ipAddress}</td>
                    <td><span class="badge ${statusClass}">${ip.status}</span></td>
                    <td>${ip.hostname || '—'}</td>
                    <td style="font-family:monospace;font-size:0.82rem">${ip.macAddress || '—'}</td>
                    <td>${ip.deviceType || '—'}</td>
                    <td>${ip.owner || '—'}</td>
                    <td>
                        ${ip.status === 'ALLOCATED' ?
                    `<button class="btn btn-danger btn-sm" onclick="releaseIp(${ip.id}, '${ip.ipAddress}')">Release</button>` : ''}
                    </td>
                </tr>
            `;
        });
        if (ips.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:var(--text-muted);padding:40px">No IPs allocated in this subnet yet.</td></tr>';
        }
        card.style.display = 'block';
        empty.style.display = 'none';
    } catch (e) { /* toast already shown */ }
}

let allocMode = 'auto';
function setAllocMode(mode) {
    allocMode = mode;
    document.querySelectorAll('.toggle-group .toggle').forEach(t => t.classList.remove('active'));
    document.getElementById('toggle-' + mode).classList.add('active');
    document.getElementById('specific-ip-group').style.display = mode === 'specific' ? 'block' : 'none';
    document.getElementById('bulk-count-group').style.display = mode === 'bulk' ? 'block' : 'none';
}

async function allocateIp() {
    const subnetId = document.getElementById('ip-subnet-select').value;
    if (!subnetId) { toast('Select a subnet first', 'error'); return; }

    const hostname = document.getElementById('alloc-hostname').value.trim();
    const mac = document.getElementById('alloc-mac').value.trim();
    const device = document.getElementById('alloc-device').value.trim();
    const owner = document.getElementById('alloc-owner').value.trim();

    const body = {
        hostname: hostname || null,
        macAddress: mac || null,
        deviceType: device || null,
        owner: owner || null
    };

    let url;
    if (allocMode === 'specific') {
        const ip = document.getElementById('alloc-ip').value.trim();
        if (!ip) { toast('IP address is required for specific allocation', 'error'); return; }
        body.specificIp = ip;
        url = `/api/subnets/${subnetId}/ips/allocate-specific`;
    } else if (allocMode === 'bulk') {
        const count = parseInt(document.getElementById('alloc-count').value);
        if (!count || count < 1 || count > 256) { toast('Count must be 1-256', 'error'); return; }
        body.count = count;
        url = `/api/subnets/${subnetId}/ips/bulk-allocate`;
    } else {
        url = `/api/subnets/${subnetId}/ips/allocate`;
    }

    try {
        const result = await api(url, { method: 'POST', body: JSON.stringify(body) });
        if (Array.isArray(result)) {
            toast(`${result.length} IPs allocated successfully!`);
        } else {
            toast(`IP ${result.ipAddress} allocated successfully!`);
        }
        closeModal('allocate-ip-modal');
        // Reset form
        document.getElementById('alloc-hostname').value = '';
        document.getElementById('alloc-mac').value = '';
        document.getElementById('alloc-device').value = '';
        document.getElementById('alloc-owner').value = '';
        document.getElementById('alloc-ip').value = '';
        document.getElementById('alloc-count').value = '5';
        loadIps();
        populateSubnetDropdown(); // Refresh utilization counts
    } catch (e) { /* toast already shown */ }
}

async function releaseIp(id, address) {
    if (!confirm(`Release IP ${address}? It will be returned to the pool.`)) return;
    try {
        await api(`/api/ips/${id}/release`, { method: 'DELETE' });
        toast(`IP ${address} released`);
        loadIps();
        populateSubnetDropdown();
    } catch (e) { /* toast already shown */ }
}

// ===== SEARCH =====
async function searchIps() {
    const hostname = document.getElementById('search-hostname').value.trim();
    const mac = document.getElementById('search-mac').value.trim();
    const device = document.getElementById('search-device').value.trim();
    const owner = document.getElementById('search-owner').value.trim();

    if (!hostname && !mac && !device && !owner) {
        toast('Enter at least one search criterion', 'error');
        return;
    }

    const params = new URLSearchParams({ size: '50' });
    if (hostname) params.set('hostname', hostname);
    if (mac) params.set('macAddress', mac);
    if (device) params.set('deviceType', device);
    if (owner) params.set('owner', owner);

    try {
        const data = await api(`/api/search/ips?${params}`);
        const ips = data.content || [];
        const card = document.getElementById('search-results-card');
        document.getElementById('search-count').textContent = `${data.totalElements || 0} results`;

        const tbody = document.getElementById('search-tbody');
        tbody.innerHTML = '';
        ips.forEach(ip => {
            const statusClass = ip.status === 'ALLOCATED' ? 'badge-allocated' : 'badge-available';
            tbody.innerHTML += `
                <tr>
                    <td style="font-family:monospace;font-weight:600">${ip.ipAddress}</td>
                    <td style="font-family:monospace;font-size:0.82rem">${ip.subnet?.cidr || '—'}</td>
                    <td><span class="badge ${statusClass}">${ip.status}</span></td>
                    <td>${ip.hostname || '—'}</td>
                    <td style="font-family:monospace;font-size:0.82rem">${ip.macAddress || '—'}</td>
                    <td>${ip.deviceType || '—'}</td>
                    <td>${ip.owner || '—'}</td>
                </tr>
            `;
        });
        if (ips.length === 0) {
            tbody.innerHTML = '<tr><td colspan="7" style="text-align:center;color:var(--text-muted);padding:40px">No IPs found matching your criteria.</td></tr>';
        }
        card.style.display = 'block';
    } catch (e) { /* toast already shown */ }
}

async function lookupIp() {
    const ip = document.getElementById('lookup-ip').value.trim();
    if (!ip) { toast('Enter an IP address', 'error'); return; }

    try {
        const result = await api(`/api/search/lookup?ip=${encodeURIComponent(ip)}`);
        document.getElementById('lookup-result').innerHTML = `
            <div class="card" style="margin-top:12px;padding:16px">
                <div style="font-size:0.85rem;color:var(--text-muted);margin-bottom:4px">Found in subnet:</div>
                <div style="font-weight:700;font-size:1.1rem">${result.cidr}</div>
                <div style="color:var(--text-muted);margin-top:4px">${result.description || 'No description'}</div>
                <div style="margin-top:8px;font-size:0.85rem">
                    <span>Range: <code>${result.firstUsableIp}</code> – <code>${result.lastUsableIp}</code></span> ·
                    <span>Utilization: <strong>${result.utilizationPercentage || 0}%</strong></span>
                </div>
            </div>
        `;
    } catch (e) { /* toast already shown */ }
}

// ===== AUDIT TRAIL =====
async function loadAudit() {
    try {
        const actionFilter = document.getElementById('audit-action-filter')?.value;
        const params = new URLSearchParams({ size: '100', sort: 'timestamp,desc' });
        if (actionFilter) params.set('actionType', actionFilter);

        const data = await api(`/api/history?${params}`);
        const events = data.content || [];
        const tbody = document.getElementById('audit-tbody');
        tbody.innerHTML = '';
        events.forEach(e => {
            const actionClass = 'action-' + (e.actionType || '').toLowerCase();
            tbody.innerHTML += `
                <tr>
                    <td style="white-space:nowrap;font-size:0.82rem">${formatTime(e.timestamp)}</td>
                    <td><span class="action-badge ${actionClass}">${e.actionType}</span></td>
                    <td style="font-family:monospace">${e.ipAddress || '—'}</td>
                    <td style="font-family:monospace;font-size:0.82rem">${e.subnetCidr || '—'}</td>
                    <td>${e.hostname || '—'}</td>
                    <td style="color:var(--text-muted);font-size:0.85rem;max-width:200px;overflow:hidden;text-overflow:ellipsis">${e.details || '—'}</td>
                </tr>
            `;
        });
        if (events.length === 0) {
            tbody.innerHTML = '<tr><td colspan="6" style="text-align:center;color:var(--text-muted);padding:40px">No audit events found.</td></tr>';
        }
    } catch (e) { /* toast already shown */ }
}

async function exportAudit() {
    try {
        const data = await api('/api/history/export');
        const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
        const a = document.createElement('a');
        a.href = URL.createObjectURL(blob);
        a.download = 'audit_trail.json';
        a.click();
        toast('Audit trail exported');
    } catch (e) { /* toast already shown */ }
}

async function exportAuditCsv() {
    try {
        const res = await fetch(API + '/api/history/export/csv');
        if (!res.ok) throw new Error('Failed to export CSV');
        const blob = await res.blob();
        const a = document.createElement('a');
        a.href = URL.createObjectURL(blob);
        a.download = 'audit_trail.csv';
        a.click();
        toast('Audit CSV exported');
    } catch (e) {
        toast(e.message, 'error');
    }
}

// ===== Helpers =====
function renderTags(tags) {
    if (!tags) return '—';
    return tags.split(',').map(t => `<span class="badge" style="background:rgba(99,102,241,0.1);color:var(--accent);margin:1px">${t.trim()}</span>`).join(' ');
}

function formatTime(ts) {
    if (!ts) return '—';
    const d = new Date(ts);
    const now = new Date();
    const diff = (now - d) / 1000;
    if (diff < 60) return 'just now';
    if (diff < 3600) return `${Math.floor(diff / 60)}m ago`;
    if (diff < 86400) return `${Math.floor(diff / 3600)}h ago`;
    return d.toLocaleDateString('en-US', { month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit' });
}

// ===== AI ASSISTANT =====
let aiHistory = [];
let pendingAction = null;

async function checkAiStatus() {
    try {
        const res = await fetch('/api/ai/status');
        const data = await res.json();
        const navLink = document.getElementById('ai-nav-link');
        const indicator = document.getElementById('ai-status-indicator');
        if (data.available) {
            navLink.style.display = 'flex';
            indicator.innerHTML = `<span class="dot online"></span> Secure · Online`;
            indicator.style.color = 'var(--green)';
        } else {
            navLink.style.display = 'none';
        }
    } catch (e) {
        // AI not available, hide the nav link
    }
}

// Client-side input length enforcement
const AI_MAX_INPUT = 500;
document.addEventListener('DOMContentLoaded', () => {
    const aiInput = document.getElementById('ai-input');
    if (aiInput) {
        aiInput.setAttribute('maxlength', AI_MAX_INPUT);
    }
});

function addAiMessage(text, type = 'bot', extra = '') {
    const messages = document.getElementById('ai-messages');
    const avatar = type === 'user' ? '👤' : '🤖';
    const div = document.createElement('div');
    div.className = `ai-msg ai-${type}`;
    div.innerHTML = `
        <div class="ai-avatar">${avatar}</div>
        <div class="ai-bubble">${text}${extra}</div>
    `;
    messages.appendChild(div);
    messages.scrollTop = messages.scrollHeight;
    return div;
}

function showTypingIndicator() {
    const messages = document.getElementById('ai-messages');
    const div = document.createElement('div');
    div.className = 'ai-msg ai-bot ai-typing';
    div.id = 'ai-typing';
    div.innerHTML = `
        <div class="ai-avatar">🤖</div>
        <div class="ai-bubble">
            <span class="dot-typing"></span>
            <span class="dot-typing"></span>
            <span class="dot-typing"></span>
        </div>
    `;
    messages.appendChild(div);
    messages.scrollTop = messages.scrollHeight;
}

function removeTypingIndicator() {
    const el = document.getElementById('ai-typing');
    if (el) el.remove();
}

async function sendAiMessage() {
    const input = document.getElementById('ai-input');
    const msg = input.value.trim();
    if (!msg) return;

    input.value = '';
    addAiMessage(msg, 'user');
    aiHistory.push({ role: 'user', content: msg });

    showTypingIndicator();
    document.getElementById('ai-send-btn').disabled = true;

    try {
        const res = await fetch('/api/ai/chat', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ message: msg, history: aiHistory.slice(-6) })
        });
        const data = await res.json();
        removeTypingIndicator();
        document.getElementById('ai-send-btn').disabled = false;

        aiHistory.push({ role: 'assistant', content: JSON.stringify(data) });

        if (data.action === 'error') {
            addAiMessage(`<span style="color:var(--red)">❌ ${data.message}</span>`, 'bot');
            return;
        }

        if (data.action === 'info' || data.action === 'help') {
            addAiMessage(data.message, 'bot');
            return;
        }

        // Display the AI's intent
        const actionLabel = `<span class="action-label" style="background:var(--blue-bg);color:var(--blue)">${data.action}</span>`;

        if (data.safe === false) {
            // Need confirmation for unsafe actions
            pendingAction = data;
            const confirmHtml = `
                <div class="action-confirm">⚠️ ${data.confirm_message || 'This will modify your data. Continue?'}</div>
            `;
            addAiMessage(`${actionLabel}<br>${data.message}${confirmHtml}`, 'bot',
                `<div style="margin-top:10px;display:flex;gap:8px">
                    <button class="btn btn-primary btn-sm" onclick="executeAiAction()">✓ Confirm</button>
                    <button class="btn btn-ghost btn-sm" onclick="cancelAiAction()">Cancel</button>
                </div>`
            );
        } else {
            // Safe action — execute immediately
            addAiMessage(`${actionLabel}<br>${data.message}`, 'bot');
            await executeAction(data);
        }
    } catch (e) {
        removeTypingIndicator();
        document.getElementById('ai-send-btn').disabled = false;
        addAiMessage(`<span style="color:var(--red)">❌ Failed to reach AI: ${e.message}</span>`, 'bot');
    }
}

async function executeAiAction() {
    if (!pendingAction) return;
    const action = pendingAction;
    pendingAction = null;
    await executeAction(action);
}

function cancelAiAction() {
    pendingAction = null;
    addAiMessage('Action cancelled.', 'bot');
}

async function executeAction(data) {
    const p = data.params || {};
    try {
        let result, resultMsg;
        switch (data.action) {
            case 'list_subnets': {
                result = await api('/api/subnets?size=100');
                const subnets = result.content || [];
                resultMsg = subnets.length === 0 ? 'No subnets found.' :
                    '<table class="table" style="margin-top:8px"><thead><tr><th>CIDR</th><th>Description</th><th>Utilization</th></tr></thead><tbody>' +
                    subnets.map(s => `<tr><td>${s.cidr}</td><td>${s.description || '—'}</td><td>${s.utilizationPercentage || 0}% (${s.usedIps || 0}/${s.totalIps})</td></tr>`).join('') +
                    '</tbody></table>';
                break;
            }
            case 'get_subnet': {
                result = await api(`/api/subnets/${p.id}`);
                resultMsg = `<strong>${result.cidr}</strong> — ${result.description || 'No description'}<br>` +
                    `Range: ${result.firstUsableIp} – ${result.lastUsableIp}<br>` +
                    `Utilization: ${result.utilizationPercentage || 0}% (${result.usedIps || 0}/${result.totalIps})`;
                break;
            }
            case 'create_subnet': {
                const body = { cidr: p.cidr, description: p.description || null, tags: p.tags || null };
                result = await api('/api/subnets', { method: 'POST', body: JSON.stringify(body) });
                resultMsg = `✅ Subnet <code>${result.cidr}</code> created! (${result.totalIps} IPs available)`;
                break;
            }
            case 'allocate_ip': {
                const body = { hostname: p.hostname || null, deviceType: p.deviceType || null, owner: p.owner || null, macAddress: p.macAddress || null };
                let url;
                if (p.specificIp) {
                    body.specificIp = p.specificIp;
                    url = `/api/subnets/${p.subnetId}/ips/allocate-specific`;
                } else if (p.count && p.count > 1) {
                    body.count = p.count;
                    url = `/api/subnets/${p.subnetId}/ips/bulk-allocate`;
                } else {
                    url = `/api/subnets/${p.subnetId}/ips/allocate`;
                }
                result = await api(url, { method: 'POST', body: JSON.stringify(body) });
                if (Array.isArray(result)) {
                    resultMsg = `✅ ${result.length} IPs allocated: ${result.map(r => `<code>${r.ipAddress}</code>`).join(', ')}`;
                } else {
                    resultMsg = `✅ IP <code>${result.ipAddress}</code> allocated`;
                }
                break;
            }
            case 'release_ip': {
                result = await api(`/api/ips/${p.ipId}/release`, { method: 'DELETE' });
                resultMsg = `✅ IP <code>${result.ipAddress}</code> released`;
                break;
            }
            case 'search_ips': {
                const params = new URLSearchParams();
                if (p.hostname) params.set('hostname', p.hostname);
                if (p.macAddress) params.set('macAddress', p.macAddress);
                if (p.deviceType) params.set('deviceType', p.deviceType);
                if (p.owner) params.set('owner', p.owner);
                result = await api(`/api/search/ips?${params}&size=20`);
                const ips = result.content || [];
                resultMsg = ips.length === 0 ? 'No IPs found matching your criteria.' :
                    `Found ${result.totalElements} IP(s):<table class="table" style="margin-top:8px"><thead><tr><th>IP</th><th>Hostname</th><th>Status</th><th>Owner</th></tr></thead><tbody>` +
                    ips.map(ip => `<tr><td>${ip.ipAddress}</td><td>${ip.hostname || '—'}</td><td><span class="badge badge-${ip.status.toLowerCase()}">${ip.status}</span></td><td>${ip.owner || '—'}</td></tr>`).join('') +
                    '</tbody></table>';
                break;
            }
            case 'lookup_ip': {
                result = await api(`/api/search/lookup?ip=${p.ip}`);
                resultMsg = `IP <code>${p.ip}</code> belongs to subnet <strong>${result.cidr}</strong> (${result.description || 'No description'})`;
                break;
            }
            case 'list_ips': {
                result = await api(`/api/subnets/${p.subnetId}/ips?size=50`);
                const ips = result.content || [];
                resultMsg = ips.length === 0 ? 'No IPs in this subnet.' :
                    `<table class="table" style="margin-top:8px"><thead><tr><th>IP</th><th>Status</th><th>Hostname</th><th>Owner</th></tr></thead><tbody>` +
                    ips.map(ip => `<tr><td>${ip.ipAddress}</td><td><span class="badge badge-${ip.status.toLowerCase()}">${ip.status}</span></td><td>${ip.hostname || '—'}</td><td>${ip.owner || '—'}</td></tr>`).join('') +
                    '</tbody></table>';
                break;
            }
            case 'audit': {
                const params = new URLSearchParams({ size: '15' });
                if (p.actionType) params.set('actionType', p.actionType);
                result = await api(`/api/history?${params}`);
                const events = result.content || [];
                resultMsg = events.length === 0 ? 'No audit events found.' :
                    `<table class="table" style="margin-top:8px"><thead><tr><th>Time</th><th>Action</th><th>IP</th><th>Details</th></tr></thead><tbody>` +
                    events.map(e => `<tr><td style="font-size:0.8rem">${formatTime(e.timestamp)}</td><td><span class="action-badge action-${(e.actionType || '').toLowerCase()}">${e.actionType}</span></td><td>${e.ipAddress || '—'}</td><td style="color:var(--text-muted);font-size:0.82rem">${e.hostname || e.details || '—'}</td></tr>`).join('') +
                    '</tbody></table>';
                break;
            }
            default:
                resultMsg = data.message || 'Action completed.';
        }
        addAiMessage(resultMsg, 'action');
    } catch (e) {
        addAiMessage(`<span style="color:var(--red)">❌ Action failed: ${e.message}</span>`, 'bot');
    }
}

// ===== Initialize =====
document.addEventListener('DOMContentLoaded', () => {
    loadDashboard();
    checkAiStatus();
});

// Close modals on overlay click
document.querySelectorAll('.modal-overlay').forEach(overlay => {
    overlay.addEventListener('click', (e) => {
        if (e.target === overlay) overlay.classList.remove('open');
    });
});

// Keyboard shortcuts
document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
        document.querySelectorAll('.modal-overlay.open').forEach(m => m.classList.remove('open'));
    }
});
