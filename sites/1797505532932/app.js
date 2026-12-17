// app.js – Offline‑first Mini Play Store implementation
// Uses IndexedDB (via idb library shim) to store APK blobs locally.
// No external CDN – a tiny wrapper around IndexedDB is written inline.

// ---------- IndexedDB Helper ----------
const DB_NAME = 'mini-play-store';
const STORE_NAME = 'apps';

function openDb() {
    return new Promise((resolve, reject) => {
        const request = indexedDB.open(DB_NAME, 1);
        request.onupgradeneeded = () => {
            const db = request.result;
            if (!db.objectStoreNames.contains(STORE_NAME)) {
                const store = db.createObjectStore(STORE_NAME, { keyPath: 'id', autoIncrement: true });
                store.createIndex('name', 'name', { unique: false });
            }
        };
        request.onsuccess = () => resolve(request.result);
        request.onerror = () => reject(request.error);
    });
}

async function addApp(app) {
    const db = await openDb();
    return new Promise((resolve, reject) => {
        const tx = db.transaction(STORE_NAME, 'readwrite');
        tx.objectStore(STORE_NAME).add(app);
        tx.oncomplete = () => resolve();
        tx.onerror = () => reject(tx.error);
    });
}

async function getAllApps() {
    const db = await openDb();
    return new Promise((resolve, reject) => {
        const tx = db.transaction(STORE_NAME, 'readonly');
        const store = tx.objectStore(STORE_NAME);
        const request = store.getAll();
        request.onsuccess = () => resolve(request.result);
        request.onerror = () => reject(request.error);
    });
}

async function deleteApp(id) {
    const db = await openDb();
    return new Promise((resolve, reject) => {
        const tx = db.transaction(STORE_NAME, 'readwrite');
        tx.objectStore(STORE_NAME).delete(id);
        tx.oncomplete = () => resolve();
        tx.onerror = () => reject(tx.error);
    });
}

// ---------- UI Logic ----------
const sections = document.querySelectorAll('.section');
const navLinks = document.querySelectorAll('.nav-link');
const uploadForm = document.getElementById('uploadForm');
const appFileInput = document.getElementById('appFile');
const appDescInput = document.getElementById('appDesc');
const uploadError = document.getElementById('uploadError');
const uploadSuccess = document.getElementById('uploadSuccess');
const appsContainer = document.getElementById('appsContainer');
const noAppsMsg = document.getElementById('noAppsMsg');

// Navigation handling
function showSection(id) {
    sections.forEach(s => s.classList.toggle('active', s.id === id));
    navLinks.forEach(l => l.classList.toggle('active', l.getAttribute('href') === `#${id}`));
}
navLinks.forEach(link => {
    link.addEventListener('click', e => {
        e.preventDefault();
        const target = link.getAttribute('href').substring(1);
        showSection(target);
    });
});
// CTA button from hero
document.querySelector('.cta')?.addEventListener('click', () => showSection('upload'));

// Upload form handling
uploadForm.addEventListener('submit', async e => {
    e.preventDefault();
    uploadError.hidden = true;
    uploadSuccess.hidden = true;
    const file = appFileInput.files[0];
    if (!file) {
        uploadError.textContent = 'Please select an APK file.';
        uploadError.hidden = false;
        return;
    }
    if (file.size > 10 * 1024 * 1024) { // 10 MB limit for demo
        uploadError.textContent = 'File size exceeds 10 MB limit.';
        uploadError.hidden = false;
        return;
    }
    const description = appDescInput.value.trim();
    const appRecord = {
        name: file.name,
        description: description || 'No description provided.',
        blob: file,
        uploadedAt: new Date().toISOString()
    };
    try {
        await addApp(appRecord);
        uploadSuccess.hidden = false;
        uploadForm.reset();
        renderAppList();
    } catch (err) {
        console.error(err);
        uploadError.textContent = 'Failed to store the app.';
        uploadError.hidden = false;
    }
});

// Render stored apps
async function renderAppList() {
    const apps = await getAllApps();
    appsContainer.innerHTML = '';
    if (apps.length === 0) {
        noAppsMsg.hidden = false;
        return;
    }
    noAppsMsg.hidden = true;
    apps.forEach(app => {
        const card = document.createElement('div');
        card.className = 'app-card';
        const title = document.createElement('h3');
        title.textContent = app.name;
        const desc = document.createElement('p');
        desc.textContent = app.description;
        const actions = document.createElement('div');
        actions.className = 'actions';
        const dlBtn = document.createElement('button');
        dlBtn.textContent = 'Download';
        dlBtn.addEventListener('click', () => downloadBlob(app.blob, app.name));
        const delBtn = document.createElement('button');
        delBtn.textContent = 'Delete';
        delBtn.style.background = '#d32f2f';
        delBtn.addEventListener('click', async () => {
            if (confirm(`Delete "${app.name}"?`)) {
                await deleteApp(app.id);
                renderAppList();
            }
        });
        actions.append(dlBtn, delBtn);
        card.append(title, desc, actions);
        appsContainer.appendChild(card);
    });
}

function downloadBlob(blob, filename) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    document.body.appendChild(a);
    a.click();
    a.remove();
    URL.revokeObjectURL(url);
}

// Initial render on page load
document.addEventListener('DOMContentLoaded', () => {
    renderAppList();
    // Show home section by default
    showSection('home');
});