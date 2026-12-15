let jwtToken = localStorage.getItem("vaultdrop_jwt") || "";
let currentUser = localStorage.getItem("vaultdrop_user") || "";
let lanBaseUrl = "";

const authStatus = document.getElementById("auth-status");
const authMsg = document.getElementById("auth-msg");
const shareResult = document.getElementById("share-result");
const linksList = document.getElementById("links-list");
const openMsg = document.getElementById("open-msg");
const snippetPreview = document.getElementById("snippet-preview");

function setMsg(el, text, ok) {
    el.textContent = text;
    el.className = "msg " + (ok === true ? "ok" : ok === false ? "err" : "");
}

function getShareUrls(token) {
    const currentUrl = `${window.location.origin}/?token=${encodeURIComponent(token)}`;
    const lanUrl = lanBaseUrl ? `${lanBaseUrl}/?token=${encodeURIComponent(token)}` : "";
    return { currentUrl, lanUrl };
}

async function renderShareBox(container, token) {
    if (!lanBaseUrl) {
        await fetchNetworkInfo();
    }
    const { currentUrl, lanUrl } = getShareUrls(token);
    const preferredUrl = (window.location.hostname === "localhost" || window.location.hostname === "127.0.0.1") && lanUrl
        ? lanUrl
        : currentUrl;

    container.className = "msg ok";
    container.innerHTML = `
        <div class="share-box">
            <div><strong>Shareable Link (same Wi-Fi / LAN):</strong></div>
            <div class="share-link-row">
                <a href="${preferredUrl}" target="_blank" rel="noopener">${preferredUrl}</a>
                <button type="button" class="btn copy-btn">Copy Link</button>
            </div>
            ${lanUrl && preferredUrl !== currentUrl ? `<div class="link-meta">Local URL: <a href="${currentUrl}">${currentUrl}</a></div>` : ""}
        </div>
    `;
    container.querySelector(".copy-btn").onclick = async (e) => {
        await navigator.clipboard.writeText(preferredUrl).catch(() => {});
        e.target.textContent = "Copied!";
        setTimeout(() => { e.target.textContent = "Copy Link"; }, 1500);
    };
}

async function fetchNetworkInfo() {
    try {
        const res = await fetch("/api/vault/network-info");
        if (res.ok) {
            const data = await res.json();
            lanBaseUrl = data.lanBaseUrl || "";
        }
    } catch (_) {}
}

function renderAuthStatus() {
    if (jwtToken && currentUser) {
        authStatus.innerHTML = `Signed in as <strong>${currentUser}</strong> <button type="button" id="logout-btn" class="btn">Logout</button>`;
        document.getElementById("logout-btn").onclick = () => {
            jwtToken = "";
            currentUser = "";
            localStorage.removeItem("vaultdrop_jwt");
            localStorage.removeItem("vaultdrop_user");
            renderAuthStatus();
            linksList.textContent = "Sign in to view your shared links.";
        };
        loadLinks();
    } else {
        authStatus.textContent = "Not signed in";
    }
}

document.querySelectorAll("[data-tab]").forEach(btn => {
    btn.onclick = () => {
        document.querySelectorAll("[data-tab]").forEach(b => b.classList.remove("active"));
        btn.classList.add("active");
        const isLogin = btn.dataset.tab === "login";
        document.getElementById("login-form").classList.toggle("hidden", !isLogin);
        document.getElementById("register-form").classList.toggle("hidden", isLogin);
    };
});

document.querySelectorAll("[data-share]").forEach(btn => {
    btn.onclick = () => {
        document.querySelectorAll("[data-share]").forEach(b => b.classList.remove("active"));
        btn.classList.add("active");
        const isFile = btn.dataset.share === "file";
        document.getElementById("file-form").classList.toggle("hidden", !isFile);
        document.getElementById("snippet-form").classList.toggle("hidden", isFile);
    };
});

document.getElementById("login-form").onsubmit = async (e) => {
    e.preventDefault();
    const res = await fetch("/api/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
            username: document.getElementById("login-username").value,
            password: document.getElementById("login-password").value
        })
    });
    const data = await res.json();
    if (!res.ok) return setMsg(authMsg, data.message || "Login failed", false);
    jwtToken = data.token;
    currentUser = data.username;
    localStorage.setItem("vaultdrop_jwt", jwtToken);
    localStorage.setItem("vaultdrop_user", currentUser);
    setMsg(authMsg, "Signed in successfully.", true);
    renderAuthStatus();
};

document.getElementById("register-form").onsubmit = async (e) => {
    e.preventDefault();
    const res = await fetch("/api/auth/register", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
            username: document.getElementById("reg-username").value,
            email: document.getElementById("reg-email").value,
            password: document.getElementById("reg-password").value
        })
    });
    const data = await res.json();
    if (!res.ok) return setMsg(authMsg, data.message || "Registration failed", false);
    jwtToken = data.token;
    currentUser = data.username;
    localStorage.setItem("vaultdrop_jwt", jwtToken);
    localStorage.setItem("vaultdrop_user", currentUser);
    setMsg(authMsg, "Account created and signed in.", true);
    renderAuthStatus();
};

document.getElementById("file-form").onsubmit = async (e) => {
    e.preventDefault();
    if (!jwtToken) return setMsg(shareResult, "Please sign in first.", false);
    const fd = new FormData();
    fd.append("file", document.getElementById("share-file").files[0]);
    fd.append("expiryMinutes", document.getElementById("file-expiry").value);
    fd.append("maxDownloads", document.getElementById("file-max").value);
    const pass = document.getElementById("file-pass").value;
    if (pass) fd.append("accessPassword", pass);

    const res = await fetch("/api/vault/upload", {
        method: "POST",
        headers: { "Authorization": "Bearer " + jwtToken },
        body: fd
    });
    const data = await res.json();
    if (!res.ok) return setMsg(shareResult, data.message || "Upload failed", false);
    renderShareBox(shareResult, data.shareToken);
    loadLinks();
};

document.getElementById("snippet-form").onsubmit = async (e) => {
    e.preventDefault();
    if (!jwtToken) return setMsg(shareResult, "Please sign in first.", false);
    const res = await fetch("/api/vault/snippet", {
        method: "POST",
        headers: {
            "Content-Type": "application/json",
            "Authorization": "Bearer " + jwtToken
        },
        body: JSON.stringify({
            title: document.getElementById("snip-title").value,
            content: document.getElementById("snip-content").value,
            expiryMinutes: Number(document.getElementById("snip-expiry").value),
            maxDownloads: Number(document.getElementById("snip-max").value),
            accessPassword: document.getElementById("snip-pass").value || null
        })
    });
    const data = await res.json();
    if (!res.ok) return setMsg(shareResult, data.message || "Creation failed", false);
    renderShareBox(shareResult, data.shareToken);
    loadLinks();
};

async function loadLinks() {
    if (!jwtToken) return;
    const res = await fetch("/api/vault/my-links", {
        headers: { "Authorization": "Bearer " + jwtToken }
    });
    if (!res.ok) {
        linksList.textContent = "Unable to load links. Sign in again if your session expired.";
        return;
    }
    const items = await res.json();
    if (!items.length) {
        linksList.textContent = "No shared items yet.";
        return;
    }
    linksList.innerHTML = "";
    items.forEach(item => {
        const { currentUrl, lanUrl } = getShareUrls(item.shareToken);
        const shareUrl = (window.location.hostname === "localhost" || window.location.hostname === "127.0.0.1") && lanUrl
            ? lanUrl
            : currentUrl;
        const div = document.createElement("div");
        div.className = "link-item";
        div.innerHTML = `
            <div>
                <div><strong>${item.originalName}</strong> (${item.itemType}) — <a href="${shareUrl}" target="_blank" rel="noopener">Open Link</a></div>
                <div class="link-meta">Downloads: ${item.downloadCount}/${item.maxDownloads} | Expires: ${new Date(item.expiresAt).toLocaleString()} | ${item.expired ? "EXPIRED" : "ACTIVE"}</div>
            </div>
            <div class="link-actions">
                <button type="button" class="btn copy-link-btn">Copy Link</button>
                <button type="button" class="btn danger revoke-btn">Revoke</button>
            </div>
        `;
        div.querySelector(".copy-link-btn").onclick = async (e) => {
            await navigator.clipboard.writeText(shareUrl).catch(() => {});
            e.target.textContent = "Copied!";
            setTimeout(() => { e.target.textContent = "Copy Link"; }, 1500);
        };
        div.querySelector(".revoke-btn").onclick = async () => {
            await fetch(`/api/vault/${item.shareToken}`, {
                method: "DELETE",
                headers: { "Authorization": "Bearer " + jwtToken }
            });
            loadLinks();
        };
        linksList.appendChild(div);
    });
}

document.getElementById("refresh-links").onclick = loadLinks;

async function performDownload(token, password, msgEl, previewEl) {
    previewEl.classList.add("hidden");
    const res = await fetch(`/api/vault/download/${encodeURIComponent(token)}`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ accessPassword: password || null })
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: "Download failed" }));
        setMsg(msgEl, err.message || "Download failed", false);
        return false;
    }
    const ct = res.headers.get("Content-Type") || "";
    if (ct.includes("application/json")) {
        const data = await res.json();
        previewEl.textContent = `${data.title}\n---\n${data.content}`;
        previewEl.classList.remove("hidden");
        setMsg(msgEl, "Snippet loaded.", true);
    } else {
        const blob = await res.blob();
        const disp = res.headers.get("Content-Disposition") || "";
        const match = disp.match(/filename="([^"]+)"/);
        const filename = match ? match[1] : "download";
        const url = URL.createObjectURL(blob);
        const a = document.createElement("a");
        a.href = url;
        a.download = filename;
        a.click();
        URL.revokeObjectURL(url);
        setMsg(msgEl, `Downloaded ${filename}.`, true);
    }
    loadLinks();
    return true;
}

function extractToken(input) {
    const raw = input.trim();
    try {
        if (raw.startsWith("http://") || raw.startsWith("https://")) {
            const u = new URL(raw);
            return u.searchParams.get("token") || raw;
        }
    } catch (_) {}
    return raw;
}

document.getElementById("open-form").onsubmit = async (e) => {
    e.preventDefault();
    const token = extractToken(document.getElementById("open-token").value);
    const pass = document.getElementById("open-pass").value;
    await performDownload(token, pass, openMsg, snippetPreview);
};

async function initSharedTokenView() {
    const params = new URLSearchParams(window.location.search);
    const token = params.get("token");
    if (!token) return;

    const card = document.getElementById("shared-view-card");
    const meta = document.getElementById("shared-meta");
    const form = document.getElementById("shared-download-form");
    const passInput = document.getElementById("shared-pass");
    const btn = document.getElementById("shared-download-btn");
    const msg = document.getElementById("shared-msg");
    const preview = document.getElementById("shared-snippet-preview");

    card.classList.remove("hidden");

    const res = await fetch(`/api/vault/info/${encodeURIComponent(token)}`);
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: "Share link not found." }));
        meta.textContent = "";
        setMsg(msg, err.message || "Share link not found.", false);
        return;
    }
    const info = await res.json();
    const remaining = Math.max(0, info.maxDownloads - info.downloadCount);
    meta.innerHTML = `
        <div><strong>${info.originalName}</strong> (${info.itemType})</div>
        <div class="link-meta">Size: ${info.fileSize} bytes | Remaining downloads: ${remaining}/${info.maxDownloads} | Expires: ${new Date(info.expiresAt).toLocaleString()}</div>
    `;

    if (info.expired) {
        setMsg(msg, "This share link has expired or reached its download limit.", false);
        return;
    }

    form.classList.remove("hidden");
    btn.textContent = info.itemType === "SNIPPET" ? "View Snippet" : "Download File";
    if (info.passwordProtected) {
        passInput.classList.remove("hidden");
        passInput.required = true;
    }

    form.onsubmit = async (e) => {
        e.preventDefault();
        const ok = await performDownload(token, passInput.value, msg, preview);
        if (ok) {
            const refreshed = await fetch(`/api/vault/info/${encodeURIComponent(token)}`);
            if (refreshed.ok) {
                const updated = await refreshed.json();
                const rem = Math.max(0, updated.maxDownloads - updated.downloadCount);
                meta.innerHTML = `
                    <div><strong>${updated.originalName}</strong> (${updated.itemType})</div>
                    <div class="link-meta">Size: ${updated.fileSize} bytes | Remaining downloads: ${rem}/${updated.maxDownloads} | Expires: ${new Date(updated.expiresAt).toLocaleString()}</div>
                `;
            }
        }
    };
}

fetchNetworkInfo().then(() => {
    renderAuthStatus();
    initSharedTokenView();
});
