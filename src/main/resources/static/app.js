const shareCard = document.getElementById("share-card");
const shareResult = document.getElementById("share-result");

function setMsg(el, text, ok) {
    el.textContent = text;
    el.className = "msg " + (ok === true ? "ok" : ok === false ? "err" : "");
}

function formatBytes(bytes) {
    if (bytes < 1024) return bytes + " B";
    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + " KB";
    return (bytes / (1024 * 1024)).toFixed(1) + " MB";
}

function renderShareBox(container, token) {
    const shareUrl = `${window.location.origin}/?token=${encodeURIComponent(token)}`;
    container.className = "msg ok";
    container.innerHTML = `
        <div class="share-box">
            <div><strong>Your link is ready — send it to anyone:</strong></div>
            <div class="share-link-row">
                <a href="${shareUrl}" target="_blank" rel="noopener">${shareUrl}</a>
                <button type="button" class="btn copy-btn">Copy Link</button>
            </div>
        </div>
    `;
    container.querySelector(".copy-btn").onclick = async (e) => {
        await navigator.clipboard.writeText(shareUrl).catch(() => {});
        e.target.textContent = "Copied!";
        setTimeout(() => { e.target.textContent = "Copy Link"; }, 1500);
    };
}

document.querySelectorAll("[data-share]").forEach(btn => {
    btn.onclick = () => {
        document.querySelectorAll("[data-share]").forEach(b => b.classList.remove("active"));
        btn.classList.add("active");
        const isFile = btn.dataset.share === "file";
        document.getElementById("file-form").classList.toggle("hidden", !isFile);
        document.getElementById("snippet-form").classList.toggle("hidden", isFile);
    };
});

document.getElementById("file-form").onsubmit = async (e) => {
    e.preventDefault();
    const fileInput = document.getElementById("share-file");
    if (!fileInput.files || !fileInput.files[0]) {
        return setMsg(shareResult, "Please choose a file first.", false);
    }
    if (fileInput.files[0].size > 100 * 1024 * 1024) {
        return setMsg(shareResult, "File is larger than the 100 MB limit.", false);
    }
    const btn = e.target.querySelector("button[type='submit']");
    btn.disabled = true;
    setMsg(shareResult, "Uploading and creating link (first request on free hosting may take ~30s to wake up)...", null);

    try {
        const fd = new FormData();
        fd.append("file", fileInput.files[0]);
        fd.append("expiryMinutes", document.getElementById("file-expiry").value);
        fd.append("maxDownloads", document.getElementById("file-max").value);
        const pass = document.getElementById("file-pass").value;
        if (pass) fd.append("accessPassword", pass);

        const res = await fetch("/api/vault/upload", { method: "POST", body: fd });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) return setMsg(shareResult, data.message || `Upload failed (${res.status})`, false);
        renderShareBox(shareResult, data.shareToken);
    } catch (err) {
        setMsg(shareResult, "Network error while uploading. Please try again.", false);
    } finally {
        btn.disabled = false;
    }
};

document.getElementById("snippet-form").onsubmit = async (e) => {
    e.preventDefault();
    const btn = e.target.querySelector("button[type='submit']");
    btn.disabled = true;
    setMsg(shareResult, "Creating share link...", null);

    try {
        const res = await fetch("/api/vault/snippet", {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({
                title: document.getElementById("snip-title").value,
                content: document.getElementById("snip-content").value,
                expiryMinutes: Number(document.getElementById("snip-expiry").value),
                maxDownloads: Number(document.getElementById("snip-max").value),
                accessPassword: document.getElementById("snip-pass").value || null
            })
        });
        const data = await res.json().catch(() => ({}));
        if (!res.ok) return setMsg(shareResult, data.message || `Creation failed (${res.status})`, false);
        renderShareBox(shareResult, data.shareToken);
    } catch (err) {
        setMsg(shareResult, "Network error while creating link. Please try again.", false);
    } finally {
        btn.disabled = false;
    }
};

async function performDownload(token, password, msgEl, previewEl) {
    previewEl.classList.add("hidden");
    const res = await fetch(`/api/vault/download/${encodeURIComponent(token)}`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ accessPassword: password || null })
    });
    if (!res.ok) {
        const err = await res.json().catch(() => ({ message: "Unable to open this link." }));
        setMsg(msgEl, err.message || "Unable to open this link.", false);
        return false;
    }
    const ct = res.headers.get("Content-Type") || "";
    if (ct.includes("application/json")) {
        const data = await res.json();
        previewEl.textContent = data.content;
        previewEl.classList.remove("hidden");
        setMsg(msgEl, "Note opened.", true);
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
    return true;
}

function renderSharedMeta(info, metaEl, headingEl) {
    const isSnippet = info.itemType === "SNIPPET";
    headingEl.textContent = isSnippet ? "Someone shared a note with you" : "Someone shared a file with you";
    const remaining = Math.max(0, info.maxDownloads - info.downloadCount);
    metaEl.innerHTML = `
        <div><strong>${info.originalName}</strong> (${formatBytes(info.fileSize)})</div>
        <div class="link-meta">${remaining} of ${info.maxDownloads} ${isSnippet ? "views" : "downloads"} remaining</div>
    `;
}

async function initSharedTokenView() {
    const params = new URLSearchParams(window.location.search);
    const token = params.get("token");
    if (!token) return;

    // Receiver-first experience: hide the upload card until they click "Share Your Own"
    shareCard.classList.add("hidden");

    const card = document.getElementById("shared-view-card");
    const heading = document.getElementById("shared-heading");
    const meta = document.getElementById("shared-meta");
    const form = document.getElementById("shared-download-form");
    const passInput = document.getElementById("shared-pass");
    const btn = document.getElementById("shared-download-btn");
    const msg = document.getElementById("shared-msg");
    const preview = document.getElementById("shared-snippet-preview");
    const showUploadBtn = document.getElementById("show-upload-btn");

    showUploadBtn.onclick = () => {
        shareCard.classList.toggle("hidden");
        if (!shareCard.classList.contains("hidden")) {
            shareCard.scrollIntoView({ behavior: "smooth" });
        }
    };

    card.classList.remove("hidden");

    const res = await fetch(`/api/vault/info/${encodeURIComponent(token)}`);
    if (!res.ok) {
        meta.textContent = "";
        setMsg(msg, "This link is invalid or has expired.", false);
        return;
    }
    const info = await res.json();
    renderSharedMeta(info, meta, heading);

    if (info.expired) {
        setMsg(msg, "This link has expired or reached its download limit.", false);
        return;
    }

    form.classList.remove("hidden");
    btn.textContent = info.itemType === "SNIPPET" ? "Open Note" : "Download File";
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
                renderSharedMeta(updated, meta, heading);
                if (updated.expired) {
                    form.classList.add("hidden");
                }
            }
        }
    };
}

initSharedTokenView();
