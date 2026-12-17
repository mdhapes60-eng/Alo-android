// Simple in‑memory data store
let users = [
  { email: 'alice@example.com', role: 'admin' },
  { email: 'bob@example.com', role: 'editor' }
];
let apps = [
  { name: 'WeatherNow', packageId: 'com.example.weathernow' },
  { name: 'TaskMaster', packageId: 'com.example.taskmaster' }
];

// ------- Navigation -------
const navButtons = document.querySelectorAll('.nav-btn');
navButtons.forEach(btn => {
  btn.addEventListener('click', () => {
    // Update active button styling
    navButtons.forEach(b => b.classList.remove('active'));
    btn.classList.add('active');
    // Show corresponding section
    const targetId = btn.getAttribute('aria-controls');
    document.querySelectorAll('.section').forEach(sec => {
      sec.classList.toggle('active', sec.id === targetId);
    });
  });
});

// ------- Rendering helpers -------
function renderUsers() {
  const tbody = document.querySelector('#users-table tbody');
  tbody.innerHTML = '';
  users.forEach((user, idx) => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td>${user.email}</td>
      <td>${user.role}</td>
      <td><button class="action-btn" data-index="${idx}">Delete</button></td>
    `;
    tbody.appendChild(tr);
  });
  document.getElementById('total-users').textContent = users.length;
}

function renderApps() {
  const tbody = document.querySelector('#apps-table tbody');
  tbody.innerHTML = '';
  apps.forEach((app, idx) => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td>${app.name}</td>
      <td>${app.packageId}</td>
      <td><button class="action-btn" data-index="${idx}">Delete</button></td>
    `;
    tbody.appendChild(tr);
  });
  document.getElementById('total-apps').textContent = apps.length;
}

// Initial render
renderUsers();
renderApps();

// ------- Delete handlers (event delegation) -------
document.getElementById('users-table').addEventListener('click', e => {
  if (e.target.matches('.action-btn')) {
    const idx = parseInt(e.target.dataset.index, 10);
    if (!isNaN(idx)) {
      users.splice(idx, 1);
      renderUsers();
    }
  }
});

document.getElementById('apps-table').addEventListener('click', e => {
  if (e.target.matches('.action-btn')) {
    const idx = parseInt(e.target.dataset.index, 10);
    if (!isNaN(idx)) {
      apps.splice(idx, 1);
      renderApps();
    }
  }
});

// ------- Form validation & submission -------
// Add User
const addUserForm = document.getElementById('add-user-form');
addUserForm.addEventListener('submit', e => {
  e.preventDefault();
  const emailInput = document.getElementById('user-email');
  const roleSelect = document.getElementById('user-role');
  const email = emailInput.value.trim();
  const role = roleSelect.value;
  // Basic validation
  if (!email || !role) {
    alert('Please fill out both fields.');
    return;
  }
  // Check for duplicate email
  if (users.some(u => u.email.toLowerCase() === email.toLowerCase())) {
    alert('User with this email already exists.');
    return;
  }
  users.push({ email, role });
  renderUsers();
  addUserForm.reset();
});

// Add App
const addAppForm = document.getElementById('add-app-form');
addAppForm.addEventListener('submit', e => {
  e.preventDefault();
  const nameInput = document.getElementById('app-name');
  const pkgInput = document.getElementById('app-package');
  const name = nameInput.value.trim();
  const packageId = pkgInput.value.trim();
  if (!name || !packageId) {
    alert('Both name and package ID are required.');
    return;
  }
  // Simple package format validation
  const pkgPattern = /^[a-zA-Z0-9_.]+$/;
  if (!pkgPattern.test(packageId)) {
    alert('Package ID can only contain letters, numbers, underscores and dots.');
    return;
  }
  if (apps.some(a => a.packageId.toLowerCase() === packageId.toLowerCase())) {
    alert('An app with this package ID already exists.');
    return;
  }
  apps.push({ name, packageId });
  renderApps();
  addAppForm.reset();
});
