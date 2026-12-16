// ---------------------------------------------------------------
//  StyleHub – Interaction script
// ---------------------------------------------------------------

document.addEventListener('DOMContentLoaded', () => {
  // ---------- Smooth scrolling for nav links ----------
  const navLinks = document.querySelectorAll('.nav-link');
  navLinks.forEach(link => {
    link.addEventListener('click', e => {
      e.preventDefault();
      const targetId = link.getAttribute('href').slice(1);
      const targetEl = document.getElementById(targetId);
      if (targetEl) {
        targetEl.scrollIntoView({ behavior: 'smooth' });
      }
    });
  });

  // ---------- Dark / Light theme toggle ----------
  const themeToggle = document.querySelector('.theme-toggle');
  const root = document.documentElement;

  const currentTheme = localStorage.getItem('theme') || 'light';
  if (currentTheme === 'dark') {
    root.setAttribute('data-theme', 'dark');
    themeToggle.textContent = '☀️';
  }

  themeToggle.addEventListener('click', () => {
    const isDark = root.getAttribute('data-theme') === 'dark';
    if (isDark) {
      root.removeAttribute('data-theme');
      themeToggle.textContent = '🌙';
      localStorage.setItem('theme', 'light');
    } else {
      root.setAttribute('data-theme', 'dark');
      themeToggle.textContent = '☀️';
      localStorage.setItem('theme', 'dark');
    }
  });

  // ---------- Contact form validation ----------
  const form = document.getElementById('contactForm');
  const statusEl = document.getElementById('formStatus');

  const validators = {
    name: value => value.trim().length >= 2 || 'Please enter at least 2 characters.',
    email: value => /[^@\s]+@[^@\s]+\.[^@\s]+/.test(value) || 'Enter a valid email address.',
    message: value => value.trim().length >= 10 || 'Message should be at least 10 characters.'
  };

  const showError = (input, message) => {
    const errorEl = input.parentElement.querySelector('.error');
    errorEl.textContent = message;
    input.setAttribute('aria-invalid', 'true');
  };

  const clearError = input => {
    const errorEl = input.parentElement.querySelector('.error');
    errorEl.textContent = '';
    input.removeAttribute('aria-invalid');
  };

  // Real‑time validation
  ['name', 'email', 'message'].forEach(id => {
    const field = document.getElementById(id);
    field.addEventListener('input', () => {
      const result = validators[id](field.value);
      if (result === true) {
        clearError(field);
      } else {
        showError(field, result);
      }
    });
  });

  form.addEventListener('submit', e => {
    e.preventDefault();
    let hasError = false;
    // Validate all fields
    Object.keys(validators).forEach(id => {
      const field = document.getElementById(id);
      const result = validators[id](field.value);
      if (result === true) {
        clearError(field);
      } else {
        showError(field, result);
        hasError = true;
      }
    });

    if (hasError) {
      statusEl.textContent = 'Please fix the errors above.';
      statusEl.style.color = '#d93025';
      return;
    }

    // Simulate async send (offline‑first: just show success)
    statusEl.textContent = 'Sending…';
    statusEl.style.color = '#0066ff';
    setTimeout(() => {
      statusEl.textContent = '✅ Message sent! We will reply shortly.';
      statusEl.style.color = 'green';
      form.reset();
    }, 1200);
  });
});