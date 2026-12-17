// app.js – Real‑functionality Mini Play Store implementation using IndexedDB
// Stores: {id, name, icon (Blob|null), apk (Blob), description, uploadedAt}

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

// ---------- UI Elements ----------
const sections = document.querySelectorAll('.section');
const navLinks = document.querySelectorAll('.nav-link');
const uploadForm = document.getElementById('uploadForm');
const appNameInput = document.getElementById('appName');
const appIconInput = document.getElementById('appIcon');
const appFileInput = document.getElementById('appFile');
const appDescInput = document.getElementById('appDesc');
const uploadError = document.getElementById('uploadError');
const uploadSuccess = document.getElementById('uploadSuccess');

const homeAppsContainer = document.getElementById('homeAppsContainer');
const homeNoAppsMsg = document.getElementById('homeNoAppsMsg');
const myAppsContainer = document.getElementById('myAppsContainer');
const myNoAppsMsg = document.getElementById('myNoAppsMsg');

// ---------- Navigation ----------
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

// ---------- Upload Handling ----------
uploadForm.addEventListener('submit', async e => {
    e.preventDefault();
    // Reset messages
    uploadError.hidden = true;
    uploadSuccess.hidden = true;

    // Validate required fields
    const name = appNameInput.value.trim();
    if (!name) {
        uploadError.textContent = 'App name is required.';
        uploadError.hidden = false;
        return;
    }
    const apkFile = appFileInput.files[0];
    if (!apkFile) {
        uploadError.textContent = 'Please select an APK file.';
        uploadError.hidden = false;
        return;
    }
    if (apkFile.size > 10 * 1024 * 1024) {
        uploadError.textContent = 'APK exceeds 10 MB size limit.';
        uploadError.hidden = false;
        return;
    }
    const description = appDescInput.value.trim();
    const iconFile = appIconInput.files[0] || null;

    const appRecord = {
        name,
        icon: iconFile,
        apk: apkFile,
        description: description || 'No description provided.',
        uploadedAt: new Date().toISOString()
    };

    try {
        await addApp(appRecord);
        uploadSuccess.hidden = false;
        uploadForm.reset();
        await renderAllAppLists();
    } catch (err) {
        console.error(err);
        uploadError.textContent = 'Failed to store the app.';
        uploadError.hidden = false;
    }
});

// ---------- Rendering ----------
async function renderAppGrid(apps, container, emptyMsgElem) {
    container.innerHTML = '';
    if (apps.length === 0) {
        emptyMsgElem.hidden = false;
        return;
    }
    emptyMsgElem.hidden = true;
    apps.forEach(app => {
        const card = document.createElement('div');
        card.className = 'app-card';
        // Icon (if any)
        if (app.icon) {
            const img = document.createElement('img');
            img.src = URL.createObjectURL(app.icon);
            img.alt = `${app.name} icon`;
            // Revoke when image loads to free memory
            img.onload = () => URL.revokeObjectURL(img.src);
            card.appendChild(img);
        }
        const title = document.createElement('h3');
        title.textContent = app.name;
        const desc = document.createElement('p');
        desc.textContent = app.description;
        const actions = document.createElement('div');
        actions.className = 'actions';
        const dlBtn = document.createElement('button');
        dlBtn.textContent = 'Download APK';
        dlBtn.addEventListener('click', () => downloadBlob(app.apk, `${app.name}.apk`));
        const delBtn = document.createElement('button');
        delBtn.textContent = 'Delete';
        delBtn.style.background = '#d32f2f';
        delBtn.addEventListener('click', async () => {
            if (confirm(`Delete "${app.name}"?`)) {
                await deleteApp(app.id);
                await renderAllAppLists();
            }
        });
        actions.append(dlBtn, delBtn);
        card.append(title, desc, actions);
        container.appendChild(card);
    });
}

async function renderAllAppLists() {
    const apps = await getAllApps();
    // Both Home and My Apps show the same collection (you can later filter if needed)
    await renderAppGrid(apps, homeAppsContainer, homeNoAppsMsg);
    await renderAppGrid(apps, myAppsContainer, myNoAppsMsg);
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

// Initial load
document.addEventListener('DOMContentLoaded', async () => {
    await renderAllAppLists();
    showSection('home'); // ensure home is visible on first load
});
